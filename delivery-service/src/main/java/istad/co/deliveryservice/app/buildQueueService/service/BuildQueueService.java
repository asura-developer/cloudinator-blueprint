package istad.co.deliveryservice.app.buildQueueService.service;

import istad.co.deliveryservice.app.build.service.BuildService;
import istad.co.deliveryservice.app.buildQueueService.repository.BuildQueueRepository;
import istad.co.deliveryservice.domain.BuildQueueEntry;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.domain.status.BuildPriority;
import istad.co.deliveryservice.domain.status.BuildQueueStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class BuildQueueService {

    private final BuildQueueRepository queueRepository;
    private final BuildService buildService;
    private final PriorityBlockingQueue<BuildQueueEntry> buildQueue =
            new PriorityBlockingQueue<>(100, (a, b) ->
                    Integer.compare(b.getPriority().getLevel(), a.getPriority().getLevel())
            );

    @Transactional
    public BuildQueueEntry enqueue(Deployment deployment, BuildPriority priority) {
        log.info("Enqueueing build for deployment: {} with priority: {}",
                deployment.getId(), priority);

        BuildQueueEntry entry = BuildQueueEntry.builder()
                .deploymentId(deployment.getId())
                .projectId(deployment.getProjectId())
                .status(BuildQueueStatus.QUEUED)
                .priority(priority)
                .build();

        entry = queueRepository.save(entry);
        buildQueue.offer(entry);

        return entry;
    }

    @Scheduled(fixedDelay = 5000) // Check queue every 5 seconds
    public void processQueue() {
        BuildQueueEntry entry = buildQueue.poll();

        if (entry != null) {
            processBuild(entry);
        }
    }

    @Transactional
    protected void processBuild(BuildQueueEntry entry) {
        try {
            entry.setStatus(BuildQueueStatus.IN_PROGRESS);
            entry.setStartedAt(LocalDateTime.now());
            queueRepository.save(entry);

            log.info("Processing build from queue: {}", entry.getId());

            // Build processing happens in DeploymentService
            // This just tracks queue status

            entry.setStatus(BuildQueueStatus.COMPLETED);
            entry.setCompletedAt(LocalDateTime.now());
            queueRepository.save(entry);

        } catch (Exception e) {
            log.error("Build failed for queue entry: {}", entry.getId(), e);
            handleBuildFailure(entry, e.getMessage());
        }
    }

    private void handleBuildFailure(BuildQueueEntry entry, String errorMessage) {
        entry.setRetryCount(entry.getRetryCount() + 1);
        entry.setErrorMessage(errorMessage);

        if (entry.getRetryCount() < entry.getMaxRetries()) {
            entry.setStatus(BuildQueueStatus.QUEUED);
            buildQueue.offer(entry);  // Re-queue
            log.info("Re-queuing build: {}, retry: {}", entry.getId(), entry.getRetryCount());
        } else {
            entry.setStatus(BuildQueueStatus.FAILED);
            entry.setCompletedAt(LocalDateTime.now());
            log.error("Build failed after {} retries: {}", entry.getMaxRetries(), entry.getId());
        }

        queueRepository.save(entry);
    }

}
