package istad.co.billingservice.app.payment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePaymentRequest {
    @NotNull(message = "Invoice ID is required")
    private Long invoiceId;

    @NotNull(message = "Payment method token is required")
    private String paymentMethodToken;  // Stripe token

    private String customerEmail;
}

