package istad.co.projectservice.event;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectEvent {
    private String eventType;
    private Long projectId;
    private String projectName;
    private String projectSlug;
    private Long userId;
    private Long teamId;
    private LocalDateTime timestamp;
}
