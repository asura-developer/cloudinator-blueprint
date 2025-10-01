package istad.co.billingservice.app.stripe.service;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.*;
import com.stripe.param.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class StripeService {

    @Value("${stripe.api-key}")
    private String apiKey;

    @PostConstruct
    public void init() {
        Stripe.apiKey = apiKey;
        log.info("Stripe initialized with API key");
    }

    /**
     * Create a payment intent for an invoice
     */
    public PaymentIntent createPaymentIntent(BigDecimal amount, String currency,
                                             String customerId, Map<String, String> metadata) throws StripeException {

        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amount.multiply(BigDecimal.valueOf(100)).longValue()) // Convert to cents
                .setCurrency(currency.toLowerCase())
                .setCustomer(customerId)
                .putAllMetadata(metadata)
                .setAutomaticPaymentMethods(
                        PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                .setEnabled(true)
                                .build()
                )
                .build();

        return PaymentIntent.create(params);
    }

    /**
     * Retrieve payment intent
     */
    public PaymentIntent retrievePaymentIntent(String paymentIntentId) throws StripeException {
        return PaymentIntent.retrieve(paymentIntentId);
    }

    /**
     * Create or retrieve customer
     */
    public Customer createOrRetrieveCustomer(String email, Long userId) throws StripeException {
        // Search for existing customer
        CustomerSearchParams searchParams = CustomerSearchParams.builder()
                .setQuery("email:'" + email + "'")
                .build();

        CustomerSearchResult result = Customer.search(searchParams);

        if (result.getData().size() > 0) {
            return result.getData().get(0);
        }

        // Create new customer
        Map<String, String> metadata = new HashMap<>();
        metadata.put("userId", userId.toString());

        CustomerCreateParams params = CustomerCreateParams.builder()
                .setEmail(email)
                .putAllMetadata(metadata)
                .build();

        return Customer.create(params);
    }

    /**
     * Attach payment method to customer
     */
    public PaymentMethod attachPaymentMethod(String paymentMethodId, String customerId) throws StripeException {
        PaymentMethod paymentMethod = PaymentMethod.retrieve(paymentMethodId);

        PaymentMethodAttachParams params = PaymentMethodAttachParams.builder()
                .setCustomer(customerId)
                .build();

        return paymentMethod.attach(params);
    }

    /**
     * Confirm payment intent
     */
    public PaymentIntent confirmPaymentIntent(String paymentIntentId, String paymentMethodId) throws StripeException {
        PaymentIntent paymentIntent = PaymentIntent.retrieve(paymentIntentId);

        PaymentIntentConfirmParams params = PaymentIntentConfirmParams.builder()
                .setPaymentMethod(paymentMethodId)
                .build();

        return paymentIntent.confirm(params);
    }

    /**
     * Create refund
     */
    public Refund createRefund(String chargeId, BigDecimal amount) throws StripeException {
        RefundCreateParams params = RefundCreateParams.builder()
                .setCharge(chargeId)
                .setAmount(amount.multiply(BigDecimal.valueOf(100)).longValue())
                .build();

        return Refund.create(params);
    }
}

