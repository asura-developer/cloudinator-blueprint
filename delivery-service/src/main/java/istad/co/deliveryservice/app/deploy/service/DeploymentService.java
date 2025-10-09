package istad.co.deliveryservice.app.deploy.service;

import istad.co.deliveryservice.app.deploy.dto.CreateDeploymentRequest;
import istad.co.deliveryservice.app.deploy.dto.DeploymentDTO;
import istad.co.deliveryservice.app.deploy.dto.DeploymentLogsDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DeploymentService {

    DeploymentDTO createDeployment(CreateDeploymentRequest request);

    DeploymentDTO getDeployment(Long id);

    Page<DeploymentDTO> getProjectDeployments(Long projectId, Pageable pageable);

    DeploymentLogsDTO getDeploymentLogs(Long id);

    DeploymentDTO rollbackDeployment(Long deploymentId);

    void cancelDeployment(Long id);

    DeploymentDTO createDeploymentWithStrategy(CreateDeploymentRequest request);

}
