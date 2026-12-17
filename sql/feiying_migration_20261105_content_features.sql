-- Initially suspend public route/booking and community services for every user.
-- Repeated deployment preserves later choices made in the management console.
INSERT IGNORE INTO fy_operations_config(config_key,config_value)
VALUES ('activitiesEnabled','false'),('communityEnabled','false');
