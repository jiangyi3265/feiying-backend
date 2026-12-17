-- The homepage and its tab are independently controlled; preserve content and other switches.
INSERT IGNORE INTO fy_operations_config(config_key, config_value) VALUES ('discoverEnabled', 'false');
