package istad.co.deliveryservice.app.preview.controller;

import istad.co.deliveryservice.app.preview.dto.CreatePreviewRequest;
import istad.co.deliveryservice.app.preview.dto.PreviewDeploymentDTO;
import istad.co.deliveryservice.app.preview.service.PreviewDeploymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/preview-deployments")
@RequiredArgsConstructor
@Slf4j
public class PreviewDeploymentController {

    private final PreviewDeploymentService previewService;

    @PostMapping
    public ResponseEntity<PreviewDeploymentDTO> createPreviewDeployment(
            @Valid @RequestBody CreatePreviewRequest request) {
        PreviewDeploymentDTO preview = previewService.createPreviewDeployment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(preview);
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<PreviewDeploymentDTO>> getProjectPreviews(
            @PathVariable Long projectId) {
        List<PreviewDeploymentDTO> previews = previewService.getProjectPreviews(projectId);
        return ResponseEntity.ok(previews);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PreviewDeploymentDTO> getPreviewDeployment(@PathVariable Long id) {
        PreviewDeploymentDTO preview = previewService.getPreviewDeployment(id);
        return ResponseEntity.ok(preview);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePreviewDeployment(@PathVariable Long id) {
        previewService.deletePreviewDeployment(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/extend")
    public ResponseEntity<PreviewDeploymentDTO> extendPreviewExpiry(
            @PathVariable Long id,
            @RequestParam Integer days) {
        PreviewDeploymentDTO preview = previewService.extendExpiry(id, days);
        return ResponseEntity.ok(preview);
    }
}

