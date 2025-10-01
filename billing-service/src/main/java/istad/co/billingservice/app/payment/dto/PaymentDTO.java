package istad.co.billingservice.app.payment.dto;

import istad.co.billingservice.domain.status.PaymentMethod;
import istad.co.billingservice.domain.status.PaymentStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentDTO {
    private Long id;
    private String paymentReference;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
    private PaymentMethod method;
    private LocalDateTime paymentDate;
    private String cardLastFour;
    private String cardBrand;
}

