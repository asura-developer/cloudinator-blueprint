CREATE TABLE deployments (
                             id BIGSERIAL PRIMARY KEY,
                             deployment_number VARCHAR(255) NOT NULL UNIQUE,
                             project_id BIGINT NOT NULL,
                             environment_id BIGINT NOT NULL,
                             user_id BIGINT NOT NULL,
                             status VARCHAR(20) NOT NULL,

    -- Git information
                             repository_url VARCHAR(500),
                             commit_sha VARCHAR(255),
                             branch VARCHAR(255),

    -- Project configuration
                             project_type VARCHAR(50),
                             build_command VARCHAR(500),
                             output_directory VARCHAR(255),

    -- Deployment details
                             docker_image VARCHAR(500),
                             deployment_url VARCHAR(500),
                             nexus_artifact_url VARCHAR(500),

    -- Timing
                             build_start_time TIMESTAMP,
                             build_end_time TIMESTAMP,
                             deploy_start_time TIMESTAMP,
                             deploy_end_time TIMESTAMP,

    -- Error handling
                             error_message TEXT,
                             build_logs_url VARCHAR(500),

    -- Flags
                             is_production BOOLEAN DEFAULT FALSE,
                             is_rollback BOOLEAN DEFAULT FALSE,
                             previous_deployment_id BIGINT,

    -- Timestamps
                             created_at TIMESTAMP DEFAULT NOW(),
                             updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_deployments_project ON deployments(project_id);
CREATE INDEX idx_deployments_environment ON deployments(environment_id);
CREATE INDEX idx_deployments_status ON deployments(status);
CREATE INDEX idx_deployments_created ON deployments(created_at DESC);
CREATE INDEX idx_deployments_user ON deployments(user_id);

CREATE TABLE deployment_steps (
                                  id BIGSERIAL PRIMARY KEY,
                                  deployment_id BIGINT NOT NULL REFERENCES deployments(id) ON DELETE CASCADE,
                                  step_name VARCHAR(255) NOT NULL,
                                  step_order INTEGER NOT NULL,
                                  status VARCHAR(20) NOT NULL,
                                  started_at TIMESTAMP,
                                  completed_at TIMESTAMP,
                                  duration_seconds BIGINT,
                                  logs TEXT,
                                  error_message TEXT,
                                  created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_deployment_steps_deployment ON deployment_steps(deployment_id);
CREATE INDEX idx_deployment_steps_order ON deployment_steps(deployment_id, step_order);