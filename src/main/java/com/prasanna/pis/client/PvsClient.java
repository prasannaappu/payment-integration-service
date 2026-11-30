
package com.prasanna.pis.client;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PvsClient {

    private final RestClient restClient;

    public PvsClient() {
        this.restClient = RestClient.builder()
                .baseUrl("http://localhost:8081")
                .build();
    }

    public PvsValidationResponse validatePayment(
            PvsValidationRequest request) {

        return restClient.post()
                .uri("/api/v1/validations")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(PvsValidationResponse.class);
    }

    // Request sent from PIS to PVS
    public record PvsValidationRequest(
            String customerId,
            BigDecimal amount,
            String currency,
            String paymentMethod,
            String idempotencyKey) {
    }

    // Response received from PVS
    public record PvsValidationResponse(
            boolean valid,
            String message,
            List<String> errors) {
    }
}
