package istad.co.projectservice.app.enviroment.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DomainDTO {
    private Long id;
    private String domain;
    private Long projectId;
    private Long environmentId;
    private Boolean sslEnabled;
    private Boolean verified;
    private String verificationRecord;
}
