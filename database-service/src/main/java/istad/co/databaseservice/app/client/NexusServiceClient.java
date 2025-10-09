package istad.co.databaseservice.app.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@FeignClient(name = "delivery-service", path = "/api/v1/nexus")
public interface NexusServiceClient {

    @PostMapping("/upload-backup")
    String uploadBackup(
            @RequestParam String projectId,
            @RequestParam String databaseId,
            @RequestParam String fileName,
            @RequestPart("file") MultipartFile file
    );

    @GetMapping("/download-backup")
    byte[] downloadBackup(
            @RequestParam String artifactPath
    );

    @DeleteMapping("/backup")
    void deleteBackup(
            @RequestParam String artifactPath
    );
}
