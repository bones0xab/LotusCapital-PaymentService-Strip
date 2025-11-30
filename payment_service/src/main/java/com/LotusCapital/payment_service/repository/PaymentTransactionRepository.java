package com.LotusCapital.payment_service.repository;

import com.LotusCapital.payment_service.entities.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
    Optional<PaymentTransaction> findByStripeSessionId(String stripeSessionId);

    Optional<PaymentTransaction> findByTransactionId(UUID transactionId);

    Optional<PaymentTransaction> findByUserId(UUID userId);

    List<PaymentTransaction> findAllByUserId(UUID userId);
}
