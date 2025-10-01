package istad.co.billingservice.app.billing.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class BillingScheduler {

    private final BillingService billingService;

    /**
     * Check for overdue invoices daily at 1 AM
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void checkOverdueInvoices() {
        log.info("Running scheduled job: Check overdue invoices");
        try {
            billingService.markInvoiceOverdue();
        } catch (Exception e) {
            log.error("Error checking overdue invoices", e);
        }
    }
}
