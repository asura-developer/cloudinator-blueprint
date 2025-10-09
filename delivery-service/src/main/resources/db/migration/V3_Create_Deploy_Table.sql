

CREATE TABLE deployment_strategies (
                                       id BIGSERIAL PRIMARY KEY,
                                       project_id BIGINT NOT NULL,
                                       environment_id BIGINT NOT NULL,
                                       strategy_type VARCHAR(50) NOT NULL,
                                       is_default BOOLEAN DEFAULT false,

    -- Blue-Green specific
                                       blue_green_switch_mode VARCHAR(50),

    -- Canary specific
                                       canary_percentage INTEGER,
                                       canary_increment INTEGER,
                                       canary_duration_minutes INTEGER,
                                       auto_promote BOOLEAN DEFAULT false,
                                       auto_rollback BOOLEAN DEFAULT true,

    -- Health checks
                                       health_check_path VARCHAR(255) DEFAULT '/actuator/health',
                                       success_threshold INTEGER DEFAULT 3,
                                       failure_threshold INTEGER DEFAULT 2,

    -- Monitoring
                                       error_rate_threshold DOUBLE PRECISION DEFAULT 5.0,
                                       response_time_threshold_ms INTEGER DEFAULT 1000,

                                       created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                       updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

                                       CONSTRAINT uk_strategy_project_env UNIQUE (project_id, environment_id)
);

CREATE INDEX idx_strategy_project ON deployment_strategies(project_id);
CREATE INDEX idx_strategy_environment ON deployment_strategies(environment_id);


CREATE TABLE preview_deployments (
                                     id BIGSERIAL PRIMARY KEY,
                                     project_id BIGINT NOT NULL,
                                     deployment_id BIGINT,
                                     pull_request_number INTEGER,
                                     branch_name VARCHAR(255) NOT NULL,
                                     preview_url VARCHAR(500),
                                     status VARCHAR(50) NOT NULL,
                                     expires_at TIMESTAMP,
                                     is_protected BOOLEAN DEFAULT false,
                                     created_by BIGINT,
                                     created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                     updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

                                     CONSTRAINT fk_preview_deployment FOREIGN KEY (deployment_id)
                                         REFERENCES deployments(id) ON DELETE CASCADE
);

CREATE INDEX idx_preview_project ON preview_deployments(project_id);
CREATE INDEX idx_preview_pr ON preview_deployments(pull_request_number);
CREATE INDEX idx_preview_status ON preview_deployments(status);
CREATE INDEX idx_preview_branch ON preview_deployments(branch_name);


CREATE TABLE deployment_analytics (
                                      id BIGSERIAL PRIMARY KEY,
                                      deployment_id BIGINT NOT NULL,
                                      project_id BIGINT NOT NULL,

    -- Build metrics
                                      build_duration_seconds BIGINT,
                                      build_cache_hit BOOLEAN,
                                      docker_image_size_mb BIGINT,

    -- Deployment metrics
                                      deploy_duration_seconds BIGINT,
                                      total_duration_seconds BIGINT,

    -- Resource usage
                                      cpu_usage_percent DOUBLE PRECISION,
                                      memory_usage_mb BIGINT,

    -- Performance metrics
                                      avg_response_time_ms INTEGER,
                                      error_rate_percent DOUBLE PRECISION,
                                      success_rate_percent DOUBLE PRECISION,

    -- Health metrics
                                      health_check_failures INTEGER,
                                      restart_count INTEGER,

    -- Cost estimation
                                      estimated_cost_usd DECIMAL(10, 4),

                                      timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

                                      CONSTRAINT fk_analytics_deployment FOREIGN KEY (deployment_id)
                                          REFERENCES deployments(id) ON DELETE CASCADE,
                                      CONSTRAINT uk_analytics_deployment UNIQUE (deployment_id)
);

CREATE INDEX idx_analytics_deployment ON deployment_analytics(deployment_id);
CREATE INDEX idx_analytics_project ON deployment_analytics(project_id);
CREATE INDEX idx_analytics_timestamp ON deployment_analytics(timestamp);


CREATE TABLE traffic_splits (
                                id BIGSERIAL PRIMARY KEY,
                                project_id BIGINT NOT NULL,
                                environment_id BIGINT NOT NULL,
                                current_deployment_id BIGINT,
                                target_deployment_id BIGINT,
                                split_type VARCHAR(50) NOT NULL,
                                current_percentage INTEGER DEFAULT 100,
                                target_percentage INTEGER DEFAULT 0,
                                is_active BOOLEAN DEFAULT true,
                                started_at TIMESTAMP,
                                completed_at TIMESTAMP,
                                next_increment_at TIMESTAMP,
                                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

                                CONSTRAINT fk_traffic_current_deployment FOREIGN KEY (current_deployment_id)
                                    REFERENCES deployments(id) ON DELETE SET NULL,
                                CONSTRAINT fk_traffic_target_deployment FOREIGN KEY (target_deployment_id)
                                    REFERENCES deployments(id) ON DELETE SET NULL
);

CREATE INDEX idx_traffic_project ON traffic_splits(project_id);
CREATE INDEX idx_traffic_environment ON traffic_splits(environment_id);
CREATE INDEX idx_traffic_active ON traffic_splits(is_active);
CREATE INDEX idx_traffic_next_increment ON traffic_splits(next_increment_at);


CREATE TABLE deployment_hooks (
                                  id BIGSERIAL PRIMARY KEY,
                                  project_id BIGINT NOT NULL,
                                  name VARCHAR(255) NOT NULL,
                                  hook_type VARCHAR(50) NOT NULL,
                                  trigger VARCHAR(50) NOT NULL,
                                  script TEXT,
                                  webhook_url VARCHAR(500),
                                  timeout_seconds INTEGER DEFAULT 300,
                                  retry_on_failure BOOLEAN DEFAULT false,
                                  enabled BOOLEAN DEFAULT true,
                                  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_hook_project ON deployment_hooks(project_id);
CREATE INDEX idx_hook_enabled ON deployment_hooks(enabled);
CREATE INDEX idx_hook_trigger ON deployment_hooks(trigger);


-- Add new fields to existing deployments table if not present
ALTER TABLE deployments ADD COLUMN IF NOT EXISTS nexus_artifact_url VARCHAR(500);
ALTER TABLE deployments ADD COLUMN IF NOT EXISTS build_logs_url VARCHAR(500);


CREATE TABLE deployment_settings (
                                     id BIGSERIAL PRIMARY KEY,
                                     project_id BIGINT NOT NULL,

    -- Auto-deployment
                                     auto_deploy_enabled BOOLEAN DEFAULT true,
                                     auto_deploy_branch VARCHAR(255) DEFAULT 'main',

    -- Preview deployments
                                     preview_enabled BOOLEAN DEFAULT true,
                                     preview_expiry_days INTEGER DEFAULT 7,
                                     preview_require_auth BOOLEAN DEFAULT false,

    -- Rollback settings
                                     keep_previous_versions INTEGER DEFAULT 5,
                                     auto_rollback_on_failure BOOLEAN DEFAULT true,

    -- Build settings
                                     parallel_builds_enabled BOOLEAN DEFAULT false,
                                     cache_enabled BOOLEAN DEFAULT true,

                                     created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                     updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

                                     CONSTRAINT uk_settings_project UNIQUE (project_id)
);

CREATE INDEX idx_settings_project ON deployment_settings(project_id);


CREATE OR REPLACE VIEW deployment_metrics_summary AS
SELECT
    d.project_id,
    COUNT(*) as total_deployments,
    COUNT(*) FILTER (WHERE d.status = 'READY') as successful_deployments,
    COUNT(*) FILTER (WHERE d.status = 'ERROR') as failed_deployments,
    AVG(EXTRACT(EPOCH FROM (d.deploy_end_time - d.build_start_time))) as avg_total_duration,
    AVG(EXTRACT(EPOCH FROM (d.build_end_time - d.build_start_time))) as avg_build_duration,
    AVG(EXTRACT(EPOCH FROM (d.deploy_end_time - d.deploy_start_time))) as avg_deploy_duration,
    MAX(d.created_at) as last_deployment_at
FROM deployments d
WHERE d.created_at >= NOW() - INTERVAL '30 days'
GROUP BY d.project_id;


CREATE OR REPLACE VIEW deployment_analytics_summary AS
SELECT
    da.project_id,
    COUNT(*) as total_analytics,
    AVG(da.build_duration_seconds) as avg_build_duration,
    AVG(da.deploy_duration_seconds) as avg_deploy_duration,
    AVG(da.total_duration_seconds) as avg_total_duration,
    AVG(da.cpu_usage_percent) as avg_cpu_usage,
    AVG(da.memory_usage_mb) as avg_memory_usage,
    AVG(da.avg_response_time_ms) as avg_response_time,
    AVG(da.error_rate_percent) as avg_error_rate,
    AVG(da.success_rate_percent) as avg_success_rate,
    SUM(da.estimated_cost_usd) as total_cost,
    MAX(da.timestamp) as last_updated
FROM deployment_analytics da
WHERE da.timestamp >= NOW() - INTERVAL '30 days'
GROUP BY da.project_id;

-- Insert default rolling deployment strategy for existing projects
INSERT INTO deployment_strategies (
    project_id,
    environment_id,
    strategy_type,
    is_default,
    auto_rollback,
    health_check_path,
    success_threshold,
    failure_threshold,
    error_rate_threshold,
    response_time_threshold_ms
)
SELECT DISTINCT
    p.id as project_id,
    1 as environment_id,
    'ROLLING' as strategy_type,
    true as is_default,
    true as auto_rollback,
    '/actuator/health' as health_check_path,
    3 as success_threshold,
    2 as failure_threshold,
    5.0 as error_rate_threshold,
    1000 as response_time_threshold_ms
FROM projects p
WHERE NOT EXISTS (
    SELECT 1 FROM deployment_strategies ds
    WHERE ds.project_id = p.id AND ds.environment_id = 1
);


-- Additional indexes for better query performance
CREATE INDEX IF NOT EXISTS idx_deployments_project_status
    ON deployments(project_id, status);

CREATE INDEX IF NOT EXISTS idx_deployments_project_created
    ON deployments(project_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_deployments_environment_status
    ON deployments(environment_id, status);

CREATE INDEX IF NOT EXISTS idx_deployment_steps_deployment_order
    ON deployment_steps(deployment_id, step_order);

-- For very large datasets, consider partitioning deployment_analytics by date
-- This is optional and depends on your scale

-- Create partitioned table (PostgreSQL 10+)
CREATE TABLE deployment_analytics_partitioned (
                                                  LIKE deployment_analytics INCLUDING ALL
) PARTITION BY RANGE (timestamp);

-- Create monthly partitions (example for 2024)
CREATE TABLE deployment_analytics_2024_01 PARTITION OF deployment_analytics_partitioned
    FOR VALUES FROM ('2024-01-01') TO ('2024-02-01');

CREATE TABLE deployment_analytics_2024_02 PARTITION OF deployment_analytics_partitioned
    FOR VALUES FROM ('2024-02-01') TO ('2024-03-01');

-- Add more partitions as needed

-- Function to update updated_at timestamp
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
RETURN NEW;
END;
$$ language 'plpgsql';

-- Apply trigger to tables with updated_at column
CREATE TRIGGER update_deployment_strategies_updated_at
    BEFORE UPDATE ON deployment_strategies
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_preview_deployments_updated_at
    BEFORE UPDATE ON preview_deployments
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_deployment_hooks_updated_at
    BEFORE UPDATE ON deployment_hooks
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_deployment_settings_updated_at
    BEFORE UPDATE ON deployment_settings
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();