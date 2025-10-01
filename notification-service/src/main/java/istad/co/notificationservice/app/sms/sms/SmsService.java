package istad.co.notificationservice.app.sms.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SmsService {

    @Value("${notification.twilio.account-sid:}")
    private String accountSid;

    @Value("${notification.twilio.auth-token:}")
    private String authToken;

    @Value("${notification.twilio.from-number:}")
    private String fromNumber;

    public boolean sendSms(String to, String message) {
        try {
            log.info("Sending SMS to: {}", to);

            // In production, integrate with Twilio SDK
            // Twilio.init(accountSid, authToken);
            // Message.creator(new PhoneNumber(to), new PhoneNumber(fromNumber), message).create();

            // Simulated for now
            log.info("SMS sent successfully to: {}", to);
            return true;

        } catch (Exception e) {
            log.error("Failed to send SMS to: {}", to, e);
            return false;
        }
    }
}
