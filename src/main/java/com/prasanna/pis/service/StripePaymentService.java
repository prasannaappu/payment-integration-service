
package com.prasanna.pis.service;

import java.util.Locale;

import org.springframework.stereotype.Service;

import com.prasanna.pis.model.PaymentTransaction;
import com.stripe.StripeClient;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.PaymentIntentCreateParams.AllowedPaymentMethodType;

@Service
public class StripePaymentService {

    private final StripeClient stripeClient;

    public StripePaymentService(StripeClient stripeClient) {
        this.stripeClient = stripeClient;
    }

    public PaymentIntent createPaymentIntent(
            PaymentTransaction transaction) throws Exception {

        // Convert rupees into the smallest currency unit (paise)
        long amountInSmallestUnit = transaction.getAmount()
                .movePointRight(2)
                .longValueExact();

        // Prepare Stripe PaymentIntent parameters
        PaymentIntentCreateParams params =
                PaymentIntentCreateParams.builder()
                        .setAmount(amountInSmallestUnit)
                        .setCurrency(
                                transaction.getCurrency()
                                        .toLowerCase(Locale.ROOT))
                        .addAllowedPaymentMethodType(
                                AllowedPaymentMethodType.CARD)
                        .putMetadata(
                                "transactionId",
                                transaction.getId().toString())
                        .putMetadata(
                                "customerId",
                                transaction.getCustomerId())
                        .build();

        // Use the same idempotency key in Stripe
        RequestOptions requestOptions =
                RequestOptions.builder()
                        .setIdempotencyKey(
                                transaction.getIdempotencyKey())
                        .build();

        // Create PaymentIntent in Stripe
        return stripeClient.v1()
                .paymentIntents()
                .create(params, requestOptions);
    }

    // Retrieve an existing PaymentIntent
    public PaymentIntent retrievePaymentIntent(
            String paymentIntentId) throws Exception {

        return stripeClient.v1()
                .paymentIntents()
                .retrieve(paymentIntentId);
    }
}
