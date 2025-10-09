package istad.co.identity.event;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Builder
@Data
public class UserRegisteredEvent {
    private Long userId;
    private String uuid;
    private String email;
    private String username;
    private LocalDateTime timestamp;
}
