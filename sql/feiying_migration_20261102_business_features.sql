-- Global business suspension: missing switches also default to disabled in the application.
-- INSERT IGNORE preserves later intentional administrator choices on repeated deployments.
INSERT IGNORE INTO fy_operations_config(config_key,config_value) VALUES ('mallEnabled','false'),('withdrawalEnabled','false');
