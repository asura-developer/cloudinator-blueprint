CREATE TABLE notifications (
                               id BIGSERIAL PRIMARY KEY,
                               user_id BIGINT NOT NULL,
                               type VARCHAR(20) NOT NULL,
                               subject VARCHAR(500),
                               body TEXT NOT NULL,
                               recipient_email VARCHAR(255),
                               recipient_phone VARCHAR(50),
                               status VARCHAR(20) NOT NULL,
                               error_message TEXT,
                               sent_at TIMESTAMP,
                               retry_count INTEGER DEFAULT 0,
                               max_retries INTEGER DEFAULT 3,
                               created_at TIMESTAMP DEFAULT NOW(),
                               updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_notifications_user ON notifications(user_id);
CREATE INDEX idx_notifications_type ON notifications(type);
CREATE INDEX idx_notifications_status ON notifications(status);
CREATE INDEX idx_notifications_created ON notifications(created_at DESC);

CREATE TABLE notification_metadata (
                                       notification_id BIGINT NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
                                       meta_key VARCHAR(255) NOT NULL,
                                       meta_value VARCHAR(1000),
                                       PRIMARY KEY (notification_id, meta_key)
);

CREATE TABLE notification_templates (
                                        id BIGSERIAL PRIMARY KEY,
                                        name VARCHAR(255) NOT NULL,
                                        event_type VARCHAR(50) NOT NULL,
                                        notification_type VARCHAR(20) NOT NULL,
                                        subject TEXT,
                                        body TEXT NOT NULL,
                                        is_active BOOLEAN DEFAULT TRUE,
                                        created_at TIMESTAMP DEFAULT NOW(),
                                        updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_templates_event_type ON notification_templates(event_type);
CREATE INDEX idx_templates_notification_type ON notification_templates(notification_type);

CREATE TABLE user_preferences (
                                  id BIGSERIAL PRIMARY KEY,
                                  user_id BIGINT NOT NULL UNIQUE,
                                  email_enabled BOOLEAN DEFAULT TRUE,
                                  sms_enabled BOOLEAN DEFAULT FALSE,
                                  slack_enabled BOOLEAN DEFAULT FALSE,
                                  deployment_notifications BOOLEAN DEFAULT TRUE,
                                  alert_notifications BOOLEAN DEFAULT TRUE,
                                  billing_notifications BOOLEAN DEFAULT TRUE,
                                  marketing_notifications BOOLEAN DEFAULT FALSE,
                                  created_at TIMESTAMP DEFAULT NOW(),
                                  updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_preferences_user ON user_preferences(user_id);

-- Insert default templates
INSERT INTO notification_templates (name, event_type, notification_type, subject, body) VALUES
                                                                                            ('Deployment Success', 'DEPLOYMENT_COMPLETED', 'EMAIL',
                                                                                             'Deployment Successful - Project {{projectId}}',
                                                                                             'Your deployment {{deploymentId}} has been completed successfully!\n\nCommit: {{commitSha}}\nStatus: {{status}}'),

                                                                                            ('Deployment Failed', 'DEPLOYMENT_FAILED', 'EMAIL',
                                                                                             'Deployment Failed - Project {{projectId}}',
                                                                                             'Your deployment {{deploymentId}} has failed.\n\nCommit: {{commitSha}}\nPlease check the logs for more details.'),

                                                                                            ('Welcome Email', 'USER_REGISTERED', 'EMAIL',
                                                                                             'Welcome to PaaS Platform!',
                                                                                             'Welcome {{email}}!\n\nThank you for registering. Get started by creating your first project.');
