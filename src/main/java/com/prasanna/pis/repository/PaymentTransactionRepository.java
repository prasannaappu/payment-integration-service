
package com.prasanna.pis.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.prasanna.pis.model.PaymentTransaction;

@Repository
public interface PaymentTransactionRepository
        extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByIdempotencyKey(
            String idempotencyKey);

    Optional<PaymentTransaction> findByProviderPaymentId(
            String providerPaymentId);
}
