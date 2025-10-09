package istad.co.identity.event;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Builder
@Data
public class UserUpdatedEvent {
    private Long userId;
    private String username;
    private LocalDateTime timestamp;
}
