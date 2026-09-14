ALTER TABLE alert
    ADD COLUMN event_id VARCHAR(36) NULL;

CREATE UNIQUE INDEX ux_alert_event_id
    ON alert (event_id);