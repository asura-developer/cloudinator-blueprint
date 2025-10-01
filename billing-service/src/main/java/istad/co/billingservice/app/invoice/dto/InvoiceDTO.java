package istad.co.billingservice.app.invoice.dto;

import istad.co.billingservice.app.payment.dto.PaymentDTO;
import istad.co.billingservice.domain.status.InvoiceStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDTO {
    private Long id;
    private String invoiceNumber;
    private Long subscriptionId;
    private Long userId;
    private BigDecimal amountDue;
    private BigDecimal amountPaid;
    private BigDecimal taxAmount;
    private BigDecimal subtotal;
    private String currency;
    private InvoiceStatus status;
    private LocalDateTime issuedDate;
    private LocalDateTime dueDate;
    private LocalDateTime paidDate;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String pdfUrl;
    private List<InvoiceLineItemDTO> lineItems;
    private List<PaymentDTO> payments;
    private LocalDateTime createdAt;
}

