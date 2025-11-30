package com.LotusCapital.payment_service.repository;

import com.LotusCapital.payment_service.entities.PaymentStatus;
import com.LotusCapital.payment_service.entities.PaymentTransaction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// 👇👇👇 C'EST ICI LA CORRECTION MAJEURE 👇👇👇
// On utilise 'Assertions', PAS 'AssertionsForClassTypes'
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
public class PaymentTransactionRepositoryTest {

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    void findByStripeSessionId_ShouldReturnTransaction_WhenExists() {
        // --- 1. ARRANGE ---
        UUID userId = UUID.randomUUID();
        String targetSessionId = "cs_test_unique_123";

        PaymentTransaction transaction = PaymentTransaction.builder()
                .transactionId(UUID.randomUUID())
                .userId(userId)
                .planId("PRO_MONTHLY")
                .amount(new BigDecimal("99.00"))
                .currency("USD")
                .status(PaymentStatus.PENDING)
                .stripeSessionId(targetSessionId)
                .build();

        testEntityManager.persistAndFlush(transaction);

        // --- 2. ACT ---
        Optional<PaymentTransaction> found = paymentTransactionRepository.findByStripeSessionId(targetSessionId);

        // --- 3. ASSERT ---
        assertThat(found).isPresent();
        assertThat(found.get().getStripeSessionId()).isEqualTo(targetSessionId);
        // isEqualByComparingTo est important pour les BigDecimal (99.00 == 99)
        assertThat(found.get().getAmount()).isEqualByComparingTo(new BigDecimal("99.00"));
    }

    @Test
    void findByStripeSessionId_ShouldReturnEmpty_WhenNotExists() {
        // --- ARRANGE ---
        // Rien en base

        // --- ACT ---
        Optional<PaymentTransaction> found = paymentTransactionRepository.findByStripeSessionId("cs_test_fantome");

        // --- ASSERT ---
        assertThat(found).isEmpty();
    }

    @Test
    void findAllByUserId_ShouldReturnList() {
        // --- ARRANGE ---
        UUID myUser = UUID.randomUUID();

        PaymentTransaction t1 = PaymentTransaction.builder()
                .transactionId(UUID.randomUUID()).userId(myUser).planId("A")
                .amount(BigDecimal.TEN).currency("USD").stripeSessionId("sess_fake_1").status(PaymentStatus.PENDING).build();

        PaymentTransaction t2 = PaymentTransaction.builder()
                .transactionId(UUID.randomUUID()).userId(myUser).planId("B")
                .amount(BigDecimal.TEN).currency("USD").stripeSessionId("sess_fake_2").status(PaymentStatus.PENDING).build();

        testEntityManager.persist(t1);
        testEntityManager.persist(t2);
        testEntityManager.flush();

        // --- ACT ---
        List<PaymentTransaction> results = paymentTransactionRepository.findAllByUserId(myUser);

        // --- ASSERT ---

        // 1. Correction : On utilise hasSize(2) pour vérifier la taille de la liste
        assertThat(results).hasSize(2);

        // 2. Correction : Maintenant extracting marche car l'import est bon
        assertThat(results)
                .extracting(PaymentTransaction::getPlanId)
                .containsExactlyInAnyOrder("A", "B");
    }
}