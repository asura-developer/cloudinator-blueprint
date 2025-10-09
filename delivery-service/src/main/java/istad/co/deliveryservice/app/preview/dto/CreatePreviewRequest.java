package istad.co.deliveryservice.app.preview.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePreviewRequest {
    @NotNull
    private Long projectId;

    @NotNull
    private Long userId;

    @NotNull
    private String branchName;

    private String commitSha;

    private Integer pullRequestNumber;

    private Boolean isProtected = false;

    private Integer expiryDays = 7;
}

