package istad.co.identity.event;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Builder
@Data
public class UserLoggedInEvent {
    private Long userId;
    private String username;
    private String ipAddress;
    private LocalDateTime timestamp;
}
