package istad.co.identity.features.event;

import istad.co.identity.event.UserLoggedInEvent;
import istad.co.identity.event.UserRegisteredEvent;
import istad.co.identity.event.UserUpdatedEvent;
import istad.co.identity.event.UserVerifiedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String USER_EVENTS_TOPIC = "user-events";

    public void publishUserRegistered(UserRegisteredEvent event) {
        log.info("Publishing user registered event: {}", event);
        kafkaTemplate.send(USER_EVENTS_TOPIC, "user.registered", event);
    }

    public void publishUserVerified(UserVerifiedEvent event) {
        log.info("Publishing user verified event: {}", event);
        kafkaTemplate.send(USER_EVENTS_TOPIC, "user.verified", event);
    }

    public void publishUserLoggedIn(UserLoggedInEvent event) {
        log.info("Publishing user logged in event: {}", event);
        kafkaTemplate.send(USER_EVENTS_TOPIC, "user.logged_in", event);
    }

    public void publishUserUpdated(UserUpdatedEvent event) {
        log.info("Publishing user updated event: {}", event);
        kafkaTemplate.send(USER_EVENTS_TOPIC, "user.updated", event);
    }
}

