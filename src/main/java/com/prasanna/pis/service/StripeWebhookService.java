
package com.prasanna.pis.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.prasanna.pis.model.PaymentTransaction;
import com.prasanna.pis.model.ProcessedWebhookEvent;
import com.prasanna.pis.repository.PaymentTransactionRepository;
import com.prasanna.pis.repository.ProcessedWebhookEventRepository;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;

@Service
public class StripeWebhookService {

    private final PaymentTransactionRepository paymentRepository;

    private final ProcessedWebhookEventRepository eventRepository;

    private final String webhookSecret;

    public StripeWebhookService(
            PaymentTransactionRepository paymentRepository,
            ProcessedWebhookEventRepository eventRepository,
            @Value("${stripe.webhook-secret}") String webhookSecret) {

        this.paymentRepository = paymentRepository;
        this.eventRepository = eventRepository;
        this.webhookSecret = webhookSecret;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }

    @Transactional
    public void processEvent(Event event) {

        String eventType = event.getType();
        String eventId = event.getId();

        // Process only the payment events we support.
        boolean supportedEvent =
                "payment_intent.succeeded".equals(eventType)
                        || "payment_intent.payment_failed".equals(eventType);

        if (!supportedEvent) {
            return;
        }

        // Check whether this event was already processed.
        if (eventRepository.existsById(eventId)) {
            return;
        }

        // Extract the PaymentIntent from the Stripe event.
        PaymentIntent paymentIntent =
                (PaymentIntent) event.getDataObjectDeserializer()
                        .getObject()
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Unable to deserialize PaymentIntent"));

        // Find our transaction using the Stripe PaymentIntent ID.
        PaymentTransaction transaction =
                paymentRepository.findByProviderPaymentId(
                                paymentIntent.getId())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Payment transaction not found"));

        // Never allow a failure event to overwrite a successful payment.
        if ("SUCCEEDED".equals(transaction.getStatus())) {

            eventRepository.save(
                    new ProcessedWebhookEvent(eventId, eventType));

            return;
        }

        // Update the payment status.
        if ("payment_intent.succeeded".equals(eventType)) {

            transaction.setStatus("SUCCEEDED");

        } else {

            transaction.setStatus("FAILED");
        }

        paymentRepository.save(transaction);

        // Record the event in the same database transaction.
        eventRepository.save(
                new ProcessedWebhookEvent(eventId, eventType));
    }
}
