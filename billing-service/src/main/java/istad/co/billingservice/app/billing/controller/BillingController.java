package istad.co.billingservice.app.billing.controller;

import istad.co.billingservice.app.billing.service.BillingService;
import istad.co.billingservice.app.invoice.dto.InvoiceDTO;
import istad.co.billingservice.app.payment.dto.CreatePaymentRequest;
import istad.co.billingservice.app.payment.dto.PaymentDTO;
import istad.co.billingservice.app.payment.dto.PaymentIntentResponse;
import istad.co.billingservice.exception.PaymentException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;

    @GetMapping("/invoices/{id}")
    public ResponseEntity<InvoiceDTO> getInvoice(@PathVariable Long id) {
        InvoiceDTO invoice = billingService.getInvoice(id);
        return ResponseEntity.ok(invoice);
    }

    @GetMapping("/invoices/user/{userId}")
    public ResponseEntity<Page<InvoiceDTO>> getUserInvoices(
            @PathVariable Long userId,
            Pageable pageable) {
        Page<InvoiceDTO> invoices = billingService.getUserInvoices(userId, pageable);
        return ResponseEntity.ok(invoices);
    }

    @PostMapping("/payments/create-intent")
    public ResponseEntity<PaymentIntentResponse> createPaymentIntent(
            @Valid @RequestBody CreatePaymentRequest request) throws PaymentException {
        PaymentIntentResponse response = billingService.createPaymentIntent(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/payments/process")
    public ResponseEntity<PaymentDTO> processPayment(
            @RequestParam Long invoiceId,
            @RequestParam String paymentIntentId) throws PaymentException {
        PaymentDTO payment = billingService.processPayment(invoiceId, paymentIntentId);
        return ResponseEntity.ok(payment);
    }

    @PutMapping("/invoices/{id}/void")
    public ResponseEntity<Void> voidInvoice(@PathVariable Long id) {
        billingService.voidInvoice(id);
        return ResponseEntity.noContent().build();
    }
}
