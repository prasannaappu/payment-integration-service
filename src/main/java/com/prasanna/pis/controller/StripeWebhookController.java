
package com.prasanna.pis.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.prasanna.pis.service.StripeWebhookService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;

@RestController
@RequestMapping("/api/v1/webhooks")
public class StripeWebhookController {

    private final StripeWebhookService stripeWebhookService;

    public StripeWebhookController(
            StripeWebhookService stripeWebhookService) {
        this.stripeWebhookService = stripeWebhookService;
    }

    @PostMapping("/stripe")
    public ResponseEntity<String> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String signature) {

        try {
            Event event = Webhook.constructEvent(
                    payload,
                    signature,
                    stripeWebhookService.getWebhookSecret()
            );

            stripeWebhookService.processEvent(event);

            return ResponseEntity.ok("Webhook processed successfully");

        } catch (SignatureVerificationException exception) {
            return ResponseEntity.badRequest()
                    .body("Invalid Stripe webhook signature");
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body("Invalid webhook payload");
        }
    }
}
