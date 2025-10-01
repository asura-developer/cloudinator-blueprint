package istad.co.notificationservice.app.slack.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
@Slf4j
public class SlackService {

    @Value("${notification.slack.webhook-url:}")
    private String webhookUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    public boolean sendSlackMessage(String message) {
        try {
            log.info("Sending Slack notification");

            if (webhookUrl == null || webhookUrl.isEmpty()) {
                log.warn("Slack webhook URL not configured");
                return false;
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, String> payload = Map.of("text", message);
            HttpEntity<Map<String, String>> request = new HttpEntity<>(payload, headers);

            restTemplate.postForEntity(webhookUrl, request, String.class);

            log.info("Slack notification sent successfully");
            return true;

        } catch (Exception e) {
            log.error("Failed to send Slack notification", e);
            return false;
        }
    }
}

