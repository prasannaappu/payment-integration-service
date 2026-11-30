
package com.prasanna.pis;

import com.prasanna.pis.model.PaymentTransaction;
import com.prasanna.pis.model.ProcessedWebhookEvent;
import com.prasanna.pis.repository.PaymentTransactionRepository;
import com.prasanna.pis.repository.ProcessedWebhookEventRepository;
import com.prasanna.pis.service.StripeWebhookService;

import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StripeWebhookServiceTest {

    @Mock
    private PaymentTransactionRepository paymentRepository;

    @Mock
    private ProcessedWebhookEventRepository eventRepository;

    @Mock
    private Event event;

    @Mock
    private EventDataObjectDeserializer deserializer;

    @Mock
    private PaymentIntent paymentIntent;

    private StripeWebhookService stripeWebhookService;

    private PaymentTransaction transaction;

    @BeforeEach
    void setUp() {

        stripeWebhookService = new StripeWebhookService(
                paymentRepository,
                eventRepository,
                "whsec_test_secret"
        );

        transaction = new PaymentTransaction();

        transaction.setCustomerId("CUST_TEST_001");
        transaction.setAmount(new BigDecimal("1500.00"));
        transaction.setCurrency("INR");
        transaction.setPaymentMethod("CARD");
        transaction.setIdempotencyKey("TEST_KEY_001");
        transaction.setStatus("PENDING");
        transaction.setProviderPaymentId("pi_test_123");
    }

    @Test
    void successfulPaymentShouldUpdateTransaction() {

        when(event.getType())
                .thenReturn("payment_intent.succeeded");

        when(event.getId())
                .thenReturn("evt_success_001");

        when(eventRepository.existsById("evt_success_001"))
                .thenReturn(false);

        when(event.getDataObjectDeserializer())
                .thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.of(paymentIntent));

        when(paymentIntent.getId())
                .thenReturn("pi_test_123");

        when(paymentRepository.findByProviderPaymentId("pi_test_123"))
                .thenReturn(Optional.of(transaction));

        stripeWebhookService.processEvent(event);

        assertEquals("SUCCEEDED", transaction.getStatus());

        verify(paymentRepository).save(transaction);
        verify(eventRepository).save(any(ProcessedWebhookEvent.class));
    }

    @Test
    void failedPaymentShouldUpdateTransaction() {

        when(event.getType())
                .thenReturn("payment_intent.payment_failed");

        when(event.getId())
                .thenReturn("evt_failed_001");

        when(eventRepository.existsById("evt_failed_001"))
                .thenReturn(false);

        when(event.getDataObjectDeserializer())
                .thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.of(paymentIntent));

        when(paymentIntent.getId())
                .thenReturn("pi_test_123");

        when(paymentRepository.findByProviderPaymentId("pi_test_123"))
                .thenReturn(Optional.of(transaction));

        stripeWebhookService.processEvent(event);

        assertEquals("FAILED", transaction.getStatus());

        verify(paymentRepository).save(transaction);
        verify(eventRepository).save(any(ProcessedWebhookEvent.class));
    }

    @Test
    void duplicateEventShouldNotBeProcessedAgain() {

        when(event.getType())
                .thenReturn("payment_intent.succeeded");

        when(event.getId())
                .thenReturn("evt_duplicate_001");

        when(eventRepository.existsById("evt_duplicate_001"))
                .thenReturn(true);

        stripeWebhookService.processEvent(event);

        assertEquals("PENDING", transaction.getStatus());

        verify(paymentRepository, never()).save(any());
        verify(eventRepository, never()).save(any());
    }

    @Test
    void unsupportedEventShouldBeIgnored() {

        when(event.getType())
                .thenReturn("customer.created");

        when(event.getId())
                .thenReturn("evt_unsupported_001");

        stripeWebhookService.processEvent(event);

        verify(paymentRepository, never()).save(any());
        verify(eventRepository, never()).save(any());
    }

    @Test
    void successfulPaymentShouldNotBeOverwrittenByFailureEvent() {

        transaction.setStatus("SUCCEEDED");

        when(event.getType())
                .thenReturn("payment_intent.payment_failed");

        when(event.getId())
                .thenReturn("evt_late_failure_001");

        when(eventRepository.existsById("evt_late_failure_001"))
                .thenReturn(false);

        when(event.getDataObjectDeserializer())
                .thenReturn(deserializer);

        when(deserializer.getObject())
                .thenReturn(Optional.of(paymentIntent));

        when(paymentIntent.getId())
                .thenReturn("pi_test_123");

        when(paymentRepository.findByProviderPaymentId("pi_test_123"))
                .thenReturn(Optional.of(transaction));

        stripeWebhookService.processEvent(event);

        assertEquals("SUCCEEDED", transaction.getStatus());

        verify(paymentRepository, never()).save(any());
        verify(eventRepository).save(any(ProcessedWebhookEvent.class));
    }
}
