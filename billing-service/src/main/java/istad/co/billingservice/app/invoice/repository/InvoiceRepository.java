package istad.co.billingservice.app.invoice.repository;

import istad.co.billingservice.domain.Invoice;
import istad.co.billingservice.domain.status.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    Page<Invoice> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<Invoice> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);

    List<Invoice> findByStatusAndDueDateBefore(InvoiceStatus status, LocalDateTime dueDate);

    @Query("SELECT i FROM Invoice i WHERE i.status = :status AND i.issuedDate BETWEEN :start AND :end")
    List<Invoice> findByStatusAndIssuedDateBetween(
            @Param("status") InvoiceStatus status,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("SELECT SUM(i.amountPaid) FROM Invoice i WHERE i.userId = :userId AND i.status = 'PAID'")
    BigDecimal getTotalPaidAmountByUser(@Param("userId") Long userId);
}
