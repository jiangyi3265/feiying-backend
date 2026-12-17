-- Distinguish an operator closure from automatic full-capacity closure.
-- Add nullable first: only previously unclassified rows are backfilled. If this
-- script is interrupted after ADD COLUMN, rerunning still finishes the backfill.
SET @fy_closure_column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'fy_activity'
      AND column_name = 'recruit_closed_manually'
);
SET @fy_closure_ddl = IF(@fy_closure_column_exists = 0,
    'ALTER TABLE fy_activity ADD COLUMN recruit_closed_manually tinyint NULL DEFAULT NULL COMMENT ''Server-owned explicit admin closure''',
    'SELECT 1');
PREPARE fy_closure_stmt FROM @fy_closure_ddl;
EXECUTE fy_closure_stmt;
DEALLOCATE PREPARE fy_closure_stmt;

-- Legacy "ended" rows lack provenance: keep them closed conservatively.
-- Already classified 0/1 rows (including new automatic closures) are unchanged.
UPDATE fy_activity
SET recruit_closed_manually = IF(recruit_status = '已结束', 1, 0)
WHERE recruit_closed_manually IS NULL;
ALTER TABLE fy_activity MODIFY COLUMN recruit_closed_manually tinyint NOT NULL DEFAULT 0
    COMMENT 'Server-owned explicit admin closure';
