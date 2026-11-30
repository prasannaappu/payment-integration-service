
package com.prasanna.pis.service;

import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientResponseException;

import com.prasanna.pis.client.PvsClient;
import com.prasanna.pis.client.PvsClient.PvsValidationRequest;
import com.prasanna.pis.client.PvsClient.PvsValidationResponse;
import com.prasanna.pis.dto.PaymentRequest;
import com.prasanna.pis.model.PaymentTransaction;
import com.prasanna.pis.repository.PaymentTransactionRepository;
import com.stripe.model.PaymentIntent;

@Service
public class PaymentService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PvsClient pvsClient;
    private final StripePaymentService stripePaymentService;

    public PaymentService(
            PaymentTransactionRepository paymentTransactionRepository,
            PvsClient pvsClient,
            StripePaymentService stripePaymentService) {

        this.paymentTransactionRepository = paymentTransactionRepository;
        this.pvsClient = pvsClient;
        this.stripePaymentService = stripePaymentService;
    }

    // Create a payment
    @Transactional
    public PaymentCreationResult createPayment(PaymentRequest request)
            throws Exception {

        // 1. Check idempotency
        Optional<PaymentTransaction> existingTransaction =
                paymentTransactionRepository.findByIdempotencyKey(
                        request.getIdempotencyKey());

        if (existingTransaction.isPresent()) {

            PaymentTransaction existing = existingTransaction.get();

            boolean sameRequest =
                    existing.getCustomerId().equals(request.getCustomerId())
                            && existing.getAmount().compareTo(request.getAmount()) == 0
                            && existing.getCurrency().equalsIgnoreCase(
                            request.getCurrency())
                            && existing.getPaymentMethod().equalsIgnoreCase(
                            request.getPaymentMethod());

            if (!sameRequest) {
                throw new IllegalStateException(
                        "Idempotency key already used for a different payment request");
            }

            // Retrieve the original Stripe PaymentIntent
            if (existing.getProviderPaymentId() == null) {
                throw new IllegalStateException(
                        "Stripe PaymentIntent is not available for this transaction");
            }

            PaymentIntent existingIntent =
                    stripePaymentService.retrievePaymentIntent(
                            existing.getProviderPaymentId());

            return new PaymentCreationResult(
                    existing,
                    existingIntent.getClientSecret());
        }

        // 2. Normalize payment details
        String currency = request.getCurrency().toUpperCase(Locale.ROOT);
        String paymentMethod =
                request.getPaymentMethod().toUpperCase(Locale.ROOT);

        // 3. Validate payment through PVS
        PvsValidationRequest validationRequest =
                new PvsValidationRequest(
                        request.getCustomerId(),
                        request.getAmount(),
                        currency,
                        paymentMethod,
                        request.getIdempotencyKey());

        PvsValidationResponse validationResponse;

        try {
            validationResponse =
                    pvsClient.validatePayment(validationRequest);
        } catch (RestClientResponseException exception) {
            throw new IllegalArgumentException(
                    "Payment validation failed in PVS: "
                            + exception.getStatusCode());
        }

        if (validationResponse == null || !validationResponse.valid()) {
            throw new IllegalArgumentException(
                    "Payment rejected by PVS");
        }

        // 4. Stripe integration currently supports CARD only
        if (!paymentMethod.equals("CARD")) {
            throw new IllegalArgumentException(
                    "Stripe integration currently supports CARD payments only");
        }

        // 5. Create PIS transaction
        PaymentTransaction transaction = new PaymentTransaction();

        transaction.setCustomerId(request.getCustomerId());
        transaction.setAmount(request.getAmount());
        transaction.setCurrency(currency);
        transaction.setPaymentMethod(paymentMethod);
        transaction.setIdempotencyKey(request.getIdempotencyKey());
        transaction.setStatus("PENDING");

        PaymentTransaction savedTransaction =
                paymentTransactionRepository.saveAndFlush(transaction);

        // 6. Create Stripe PaymentIntent
        PaymentIntent paymentIntent =
                stripePaymentService.createPaymentIntent(savedTransaction);

        // 7. Save Stripe PaymentIntent ID
        savedTransaction.setProviderPaymentId(paymentIntent.getId());

        PaymentTransaction finalTransaction =
                paymentTransactionRepository.save(savedTransaction);

        // 8. Return transaction and client secret
        return new PaymentCreationResult(
                finalTransaction,
                paymentIntent.getClientSecret());
    }

    // Retrieve payment using transaction ID
    @Transactional(readOnly = true)
    public Optional<PaymentTransaction> getPaymentById(Long id) {
        return paymentTransactionRepository.findById(id);
    }

    // Result returned after creating or retrieving a payment
    public record PaymentCreationResult(
            PaymentTransaction transaction,
            String clientSecret) {
    }
}
