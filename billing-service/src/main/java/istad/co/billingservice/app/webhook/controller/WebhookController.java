package istad.co.billingservice.app.webhook.controller;

import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.net.Webhook;
import istad.co.billingservice.app.billing.service.BillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {

    private final BillingService billingService;

    @Value("${stripe.webhook-secret}")
    private String webhookSecret;

    @PostMapping("/stripe")
    public ResponseEntity<String> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {

        try {
            Event event = Webhook.constructEvent(payload, sigHeader, webhookSecret);

            log.info("Received Stripe webhook: {}", event.getType());

            switch (event.getType()) {
                case "payment_intent.succeeded":
                    PaymentIntent paymentIntent = (PaymentIntent) event.getDataObjectDeserializer()
                            .getObject().orElse(null);
                    if (paymentIntent != null) {
                        handlePaymentSucceeded(paymentIntent);
                    }
                    break;

                case "payment_intent.payment_failed":
                    PaymentIntent failedIntent = (PaymentIntent) event.getDataObjectDeserializer()
                            .getObject().orElse(null);
                    if (failedIntent != null) {
                        handlePaymentFailed(failedIntent);
                    }
                    break;

                default:
                    log.info("Unhandled event type: {}", event.getType());
            }

            return ResponseEntity.ok("Success");

        } catch (SignatureVerificationException e) {
            log.error("Invalid Stripe signature", e);
            return ResponseEntity.badRequest().body("Invalid signature");
        } catch (Exception e) {
            log.error("Error processing Stripe webhook", e);
            return ResponseEntity.status(500).body("Webhook processing failed");
        }
    }

    private void handlePaymentSucceeded(PaymentIntent paymentIntent) {
        log.info("Payment succeeded: {}", paymentIntent.getId());
        // Extract invoice ID from metadata and process payment
        String invoiceIdStr = paymentIntent.getMetadata().get("invoiceId");
        if (invoiceIdStr != null) {
            try {
                Long invoiceId = Long.parseLong(invoiceIdStr);
                billingService.processPayment(invoiceId, paymentIntent.getId());
            } catch (Exception e) {
                log.error("Error processing successful payment", e);
            }
        }
    }

    private void handlePaymentFailed(PaymentIntent paymentIntent) {
        log.warn("Payment failed: {}", paymentIntent.getId());
        // Handle payment failure
    }
}
