-- Create projects table
CREATE TABLE projects (
                          id BIGSERIAL PRIMARY KEY,
                          name VARCHAR(255) NOT NULL,
                          description TEXT,
                          slug VARCHAR(255) NOT NULL UNIQUE,
                          user_id BIGINT NOT NULL,
                          team_id BIGINT,
                          type VARCHAR(50) NOT NULL,
                          framework VARCHAR(50),
                          status VARCHAR(20) NOT NULL,
                          repository_url VARCHAR(500),
                          repository_provider VARCHAR(50),
                          default_branch VARCHAR(100) DEFAULT 'main',
                          build_command VARCHAR(500),
                          output_directory VARCHAR(255),
                          install_command VARCHAR(500),
                          root_directory VARCHAR(255),
                          node_version VARCHAR(20),
                          java_version VARCHAR(20),
                          auto_deploy BOOLEAN DEFAULT TRUE,
                          created_at TIMESTAMP DEFAULT NOW(),
                          updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_projects_name ON projects(name);
CREATE INDEX idx_projects_user ON projects(user_id);
CREATE INDEX idx_projects_status ON projects(status);
CREATE INDEX idx_projects_slug ON projects(slug);

-- Create environments table
CREATE TABLE environments (
                              id BIGSERIAL PRIMARY KEY,
                              name VARCHAR(100) NOT NULL,
                              description TEXT,
                              project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
                              branch_pattern VARCHAR(255),
                              url VARCHAR(500),
                              is_production BOOLEAN DEFAULT FALSE,
                              auto_deploy BOOLEAN DEFAULT TRUE,
                              created_at TIMESTAMP DEFAULT NOW(),
                              updated_at TIMESTAMP DEFAULT NOW(),
                              UNIQUE(project_id, name)
);

CREATE INDEX idx_environments_project ON environments(project_id);
CREATE INDEX idx_environments_name ON environments(name);

-- Create environment_variables table
CREATE TABLE environment_variables (
                                       id BIGSERIAL PRIMARY KEY,
                                       project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
                                       environment_id BIGINT REFERENCES environments(id) ON DELETE CASCADE,
                                       key VARCHAR(255) NOT NULL,
                                       value TEXT,
                                       is_encrypted BOOLEAN DEFAULT FALSE,
                                       is_system BOOLEAN DEFAULT FALSE,
                                       created_at TIMESTAMP DEFAULT NOW(),
                                       updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_env_vars_project ON environment_variables(project_id);
CREATE INDEX idx_env_vars_environment ON environment_variables(environment_id);

-- Create domains table
CREATE TABLE domains (
                         id BIGSERIAL PRIMARY KEY,
                         domain VARCHAR(255) NOT NULL UNIQUE,
                         project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
                         environment_id BIGINT REFERENCES environments(id) ON DELETE SET NULL,
                         ssl_enabled BOOLEAN DEFAULT FALSE,
                         ssl_certificate_id VARCHAR(255),
                         verified BOOLEAN DEFAULT FALSE,
                         verification_record VARCHAR(500),
                         verified_at TIMESTAMP,
                         created_at TIMESTAMP DEFAULT NOW(),
                         updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_domains_project ON domains(project_id);
CREATE INDEX idx_domains_domain ON domains(domain);