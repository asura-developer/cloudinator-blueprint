package istad.co.identity.event;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Builder
@Data
public class UserVerifiedEvent {
    private Long userId;
    private String email;
    private LocalDateTime timestamp;
}

