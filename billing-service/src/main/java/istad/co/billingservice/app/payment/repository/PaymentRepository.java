package istad.co.billingservice.app.payment.repository;

import istad.co.billingservice.domain.Payment;
import istad.co.billingservice.domain.status.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPaymentReference(String paymentReference);

    Optional<Payment> findByStripePaymentIntentId(String stripePaymentIntentId);

    List<Payment> findByInvoiceIdOrderByCreatedAtDesc(Long invoiceId);

    List<Payment> findByStatus(PaymentStatus status);
}

