
package com.prasanna.pis.controller;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.prasanna.pis.dto.PaymentRequest;
import com.prasanna.pis.dto.PaymentResponse;
import com.prasanna.pis.model.PaymentTransaction;
import com.prasanna.pis.service.PaymentService;
import com.prasanna.pis.service.PaymentService.PaymentCreationResult;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // Create a payment
    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody PaymentRequest request)
            throws Exception {

        PaymentCreationResult result =
                paymentService.createPayment(request);

        PaymentTransaction transaction = result.transaction();

        PaymentResponse response = new PaymentResponse(
                transaction.getId(),
                transaction.getCustomerId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus(),
                "Stripe PaymentIntent created successfully"
        );

        response.setStripePaymentIntentId(
                transaction.getProviderPaymentId());

        response.setClientSecret(result.clientSecret());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Get payment details using transaction ID
    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPayment(
            @PathVariable Long id) {

        Optional<PaymentTransaction> optionalTransaction =
                paymentService.getPaymentById(id);

        if (optionalTransaction.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        PaymentTransaction transaction = optionalTransaction.get();

        PaymentResponse response = new PaymentResponse(
                transaction.getId(),
                transaction.getCustomerId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus(),
                "Payment details retrieved successfully"
        );

        response.setStripePaymentIntentId(
                transaction.getProviderPaymentId());

        // Do not expose the client secret through the general GET endpoint.
        return ResponseEntity.ok(response);
    }
}
