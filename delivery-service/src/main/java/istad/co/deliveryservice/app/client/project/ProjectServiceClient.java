package istad.co.deliveryservice.app.client.project;


import istad.co.deliveryservice.app.client.project.dto.ProjectInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
@Slf4j
public class ProjectServiceClient {

    @Value("${services.project-service.url:http://localhost:8083}")
    private String projectServiceUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    public ProjectInfo getProjectInfo(Long projectId) {
        try {
            String url = projectServiceUrl + "/api/v1/projects/" + projectId;
            return restTemplate.getForObject(url, ProjectInfo.class);
        } catch (Exception e) {
            log.error("Failed to fetch project info: {}", e.getMessage());
            throw new RuntimeException("Failed to fetch project information", e);
        }
    }
}