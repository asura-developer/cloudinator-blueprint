package istad.co.deliveryservice.app.stategyDeployment.controller;

import istad.co.deliveryservice.app.stategyDeployment.dto.TrafficSplitDTO;
import istad.co.deliveryservice.app.stategyDeployment.repository.TrafficSplitRepository;
import istad.co.deliveryservice.domain.TrafficSplit;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/traffic-splits")
@RequiredArgsConstructor
@Slf4j
public class TrafficSplitController {

    private final TrafficSplitRepository trafficSplitRepository;

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<TrafficSplitDTO>> getProjectTrafficSplits(
            @PathVariable Long projectId) {
        List<TrafficSplit> splits = trafficSplitRepository
                .findByProjectIdOrderByCreatedAtDesc(projectId);

        List<TrafficSplitDTO> splitDTOs = splits.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());

        return ResponseEntity.ok(splitDTOs);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TrafficSplitDTO> getTrafficSplit(@PathVariable Long id) {
        TrafficSplit split = trafficSplitRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Traffic split not found"));
        return ResponseEntity.ok(mapToDTO(split));
    }

    @GetMapping("/project/{projectId}/environment/{environmentId}/active")
    public ResponseEntity<TrafficSplitDTO> getActiveTrafficSplit(
            @PathVariable Long projectId,
            @PathVariable Long environmentId) {
        TrafficSplit split = trafficSplitRepository
                .findByProjectIdAndEnvironmentIdAndIsActive(projectId, environmentId, true)
                .orElse(null);

        if (split == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(mapToDTO(split));
    }

    private TrafficSplitDTO mapToDTO(TrafficSplit split) {
        return TrafficSplitDTO.builder()
                .id(split.getId())
                .projectId(split.getProjectId())
                .environmentId(split.getEnvironmentId())
                .currentDeploymentId(split.getCurrentDeploymentId())
                .targetDeploymentId(split.getTargetDeploymentId())
                .splitType(split.getSplitType())
                .currentPercentage(split.getCurrentPercentage())
                .targetPercentage(split.getTargetPercentage())
                .isActive(split.getIsActive())
                .startedAt(split.getStartedAt())
                .completedAt(split.getCompletedAt())
                .nextIncrementAt(split.getNextIncrementAt())
                .build();
    }
}
