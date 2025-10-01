package istad.co.billingservice.app.billing.service;

import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.PaymentIntent;
import istad.co.billingservice.app.invoice.dto.InvoiceDTO;
import istad.co.billingservice.app.invoice.dto.InvoiceLineItemDTO;
import istad.co.billingservice.app.invoice.repository.InvoiceLineItemRepository;
import istad.co.billingservice.app.invoice.repository.InvoiceRepository;
import istad.co.billingservice.app.payment.dto.CreatePaymentRequest;
import istad.co.billingservice.app.payment.dto.PaymentDTO;
import istad.co.billingservice.app.payment.dto.PaymentIntentResponse;
import istad.co.billingservice.app.payment.repository.PaymentRepository;
import istad.co.billingservice.app.pdf.service.PdfGeneratorService;
import istad.co.billingservice.app.stripe.service.StripeService;
import istad.co.billingservice.domain.Invoice;
import istad.co.billingservice.domain.InvoiceLineItem;
import istad.co.billingservice.domain.Payment;
import istad.co.billingservice.domain.status.InvoiceStatus;
import istad.co.billingservice.domain.status.PaymentMethod;
import istad.co.billingservice.domain.status.PaymentStatus;
import istad.co.billingservice.event.BillingEvent;
import istad.co.billingservice.exception.PaymentException;
import istad.co.billingservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceLineItemRepository lineItemRepository;
    private final StripeService stripeService;
    private final PdfGeneratorService pdfGeneratorService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${invoice.tax-rate}")
    private BigDecimal taxRate;

    @Value("${invoice.payment-due-days}")
    private int paymentDueDays;

    private static final String BILLING_EVENTS_TOPIC = "billing-events";

    @Transactional
    public InvoiceDTO generateInvoice(Long subscriptionId, Long userId,
                                      LocalDateTime periodStart, LocalDateTime periodEnd,
                                      List<InvoiceLineItemDTO> lineItemsDTO) {

        log.info("Generating invoice for subscription: {}, user: {}", subscriptionId, userId);

        // Create invoice
        Invoice invoice = Invoice.builder()
                .subscriptionId(subscriptionId)
                .userId(userId)
                .status(InvoiceStatus.DRAFT)
                .issuedDate(LocalDateTime.now())
                .dueDate(LocalDateTime.now().plusDays(paymentDueDays))
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .currency("USD")
                .build();

        invoice = invoiceRepository.save(invoice);

        // Add line items
        BigDecimal subtotal = BigDecimal.ZERO;
        for (InvoiceLineItemDTO itemDTO : lineItemsDTO) {
            InvoiceLineItem lineItem = InvoiceLineItem.builder()
                    .invoice(invoice)
                    .description(itemDTO.getDescription())
                    .quantity(itemDTO.getQuantity())
                    .unitPrice(itemDTO.getUnitPrice())
                    .amount(itemDTO.getAmount())
                    .taxRate(taxRate)
                    .type(itemDTO.getType())
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .build();

            // Calculate tax
            BigDecimal taxAmount = itemDTO.getAmount().multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
            lineItem.setTaxAmount(taxAmount);

            lineItemRepository.save(lineItem);
            subtotal = subtotal.add(itemDTO.getAmount());
        }

        // Calculate totals
        BigDecimal totalTax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(totalTax);

        invoice.setSubtotal(subtotal);
        invoice.setTaxAmount(totalTax);
        invoice.setAmountDue(total);
        invoice.setStatus(InvoiceStatus.OPEN);

        invoice = invoiceRepository.save(invoice);

        // Generate PDF
        try {
            String pdfUrl = pdfGeneratorService.generateInvoicePdf(invoice);
            invoice.setPdfUrl(pdfUrl);
            invoiceRepository.save(invoice);
        } catch (Exception e) {
            log.error("Failed to generate invoice PDF", e);
        }

        // Publish event
        publishBillingEvent("invoice.generated", invoice);

        log.info("Invoice generated successfully: {}", invoice.getInvoiceNumber());
        return mapToDTO(invoice);
    }

    @Transactional(readOnly = true)
    public InvoiceDTO getInvoice(Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        return mapToDTO(invoice);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceDTO> getUserInvoices(Long userId, Pageable pageable) {
        return invoiceRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::mapToDTO);
    }

    @Transactional
    public PaymentIntentResponse createPaymentIntent(CreatePaymentRequest request) throws PaymentException {
        log.info("Creating payment intent for invoice: {}", request.getInvoiceId());

        Invoice invoice = invoiceRepository.findById(request.getInvoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new PaymentException("Invoice is already paid");
        }

        try {
            // Create or retrieve Stripe customer
            Customer customer = stripeService.createOrRetrieveCustomer(
                    request.getCustomerEmail(),
                    invoice.getUserId()
            );

            // Create payment intent
            Map<String, String> metadata = new HashMap<>();
            metadata.put("invoiceId", invoice.getId().toString());
            metadata.put("invoiceNumber", invoice.getInvoiceNumber());

            PaymentIntent paymentIntent = stripeService.createPaymentIntent(
                    invoice.getAmountDue(),
                    invoice.getCurrency(),
                    customer.getId(),
                    metadata
            );

            // Store Stripe payment intent ID
            invoice.setStripeInvoiceId(paymentIntent.getId());
            invoiceRepository.save(invoice);

            return PaymentIntentResponse.builder()
                    .clientSecret(paymentIntent.getClientSecret())
                    .paymentIntentId(paymentIntent.getId())
                    .amount(invoice.getAmountDue())
                    .currency(invoice.getCurrency())
                    .status(paymentIntent.getStatus())
                    .build();

        } catch (StripeException e) {
            log.error("Stripe error creating payment intent", e);
            throw new PaymentException("Failed to create payment intent: " + e.getMessage());
        }
    }

    @Transactional
    public PaymentDTO processPayment(Long invoiceId, String paymentIntentId) throws PaymentException {
        log.info("Processing payment for invoice: {}, payment intent: {}", invoiceId, paymentIntentId);

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        try {
            // Retrieve payment intent from Stripe
            PaymentIntent paymentIntent = stripeService.retrievePaymentIntent(paymentIntentId);

            // Create payment record
            Payment payment = Payment.builder()
                    .invoice(invoice)
                    .amount(invoice.getAmountDue())
                    .currency(invoice.getCurrency())
                    .status(mapStripeStatus(paymentIntent.getStatus()))
                    .method(PaymentMethod.STRIPE)
                    .stripePaymentIntentId(paymentIntent.getId())
                    .stripeChargeId(paymentIntent.getLatestCharge())
                    .customerEmail(paymentIntent.getReceiptEmail())
                    .paymentDate(LocalDateTime.now())
                    .build();

            // Extract card details if available
            if (paymentIntent.getPaymentMethod() != null) {
                try {
                    com.stripe.model.PaymentMethod pm = com.stripe.model.PaymentMethod.retrieve(paymentIntent.getPaymentMethod());
                    if (pm.getCard() != null) {
                        payment.setCardLastFour(pm.getCard().getLast4());
                        payment.setCardBrand(pm.getCard().getBrand());
                    }
                } catch (StripeException e) {
                    log.warn("Could not retrieve payment method details", e);
                }
            }

            payment = paymentRepository.save(payment);

            // Update invoice if payment succeeded
            if (payment.getStatus() == PaymentStatus.COMPLETED) {
                invoice.setAmountPaid(invoice.getAmountPaid().add(payment.getAmount()));
                invoice.setStatus(InvoiceStatus.PAID);
                invoice.setPaidDate(LocalDateTime.now());
                invoiceRepository.save(invoice);

                publishBillingEvent("payment.successful", invoice);
            } else if (payment.getStatus() == PaymentStatus.FAILED) {
                publishBillingEvent("payment.failed", invoice);
            }

            log.info("Payment processed successfully: {}", payment.getPaymentReference());
            return mapPaymentToDTO(payment);

        } catch (StripeException e) {
            log.error("Stripe error processing payment", e);
            throw new PaymentException("Failed to process payment: " + e.getMessage());
        }
    }

    @Transactional
    public void markInvoiceOverdue() {
        LocalDateTime now = LocalDateTime.now();
        List<Invoice> overdueInvoices = invoiceRepository.findByStatusAndDueDateBefore(
                InvoiceStatus.OPEN, now
        );

        for (Invoice invoice : overdueInvoices) {
            invoice.setStatus(InvoiceStatus.OVERDUE);
            invoiceRepository.save(invoice);
            publishBillingEvent("invoice.overdue", invoice);
            log.info("Invoice marked as overdue: {}", invoice.getInvoiceNumber());
        }
    }

    @Transactional
    public void voidInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new IllegalStateException("Cannot void a paid invoice");
        }

        invoice.setStatus(InvoiceStatus.VOID);
        invoiceRepository.save(invoice);

        publishBillingEvent("invoice.voided", invoice);
        log.info("Invoice voided: {}", invoice.getInvoiceNumber());
    }

    private PaymentStatus mapStripeStatus(String stripeStatus) {
        return switch (stripeStatus) {
            case "succeeded" -> PaymentStatus.COMPLETED;
            case "processing" -> PaymentStatus.PROCESSING;
            case "requires_payment_method", "requires_confirmation", "requires_action" -> PaymentStatus.PENDING;
            case "canceled" -> PaymentStatus.CANCELLED;
            default -> PaymentStatus.FAILED;
        };
    }

    private void publishBillingEvent(String eventType, Invoice invoice) {
        BillingEvent event = BillingEvent.builder()
                .eventType(eventType)
                .invoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .userId(invoice.getUserId())
                .amount(invoice.getAmountDue())
                .status(invoice.getStatus().toString())
                .timestamp(LocalDateTime.now())
                .build();

        kafkaTemplate.send(BILLING_EVENTS_TOPIC, event);
        log.info("Published billing event: {} for invoice: {}", eventType, invoice.getInvoiceNumber());
    }

    private InvoiceDTO mapToDTO(Invoice invoice) {
        List<InvoiceLineItem> lineItems = lineItemRepository.findByInvoiceId(invoice.getId());
        List<Payment> payments = paymentRepository.findByInvoiceIdOrderByCreatedAtDesc(invoice.getId());

        return InvoiceDTO.builder()
                .id(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .subscriptionId(invoice.getSubscriptionId())
                .userId(invoice.getUserId())
                .amountDue(invoice.getAmountDue())
                .amountPaid(invoice.getAmountPaid())
                .taxAmount(invoice.getTaxAmount())
                .subtotal(invoice.getSubtotal())
                .currency(invoice.getCurrency())
                .status(invoice.getStatus())
                .issuedDate(invoice.getIssuedDate())
                .dueDate(invoice.getDueDate())
                .paidDate(invoice.getPaidDate())
                .periodStart(invoice.getPeriodStart())
                .periodEnd(invoice.getPeriodEnd())
                .pdfUrl(invoice.getPdfUrl())
                .lineItems(lineItems.stream().map(this::mapLineItemToDTO).collect(Collectors.toList()))
                .payments(payments.stream().map(this::mapPaymentToDTO).collect(Collectors.toList()))
                .createdAt(invoice.getCreatedAt())
                .build();
    }

    private InvoiceLineItemDTO mapLineItemToDTO(InvoiceLineItem item) {
        return InvoiceLineItemDTO.builder()
                .id(item.getId())
                .description(item.getDescription())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .amount(item.getAmount())
                .taxRate(item.getTaxRate())
                .taxAmount(item.getTaxAmount())
                .type(item.getType())
                .build();
    }

    private PaymentDTO mapPaymentToDTO(Payment payment) {
        return PaymentDTO.builder()
                .id(payment.getId())
                .paymentReference(payment.getPaymentReference())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .status(payment.getStatus())
                .method(payment.getMethod())
                .paymentDate(payment.getPaymentDate())
                .cardLastFour(payment.getCardLastFour())
                .cardBrand(payment.getCardBrand())
                .build();
    }
}
