-- ============================================================
-- 002_prepare.sql  (停写窗口内执行，不可重复运行)
-- 对应开发计划 03-B / 03-C / 03-C1 / 03-D / 03-E
-- 所有 DDL 隐式提交；执行前须备份并验证可恢复
-- ============================================================

-- ------------------------------------------------------------
-- B. 缺表补基线（只建不存在的表）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS script_character (
 character_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
 script_id BIGINT UNSIGNED NOT NULL, store_id BIGINT UNSIGNED NOT NULL,
 name VARCHAR(100) NOT NULL, role_type TINYINT NOT NULL, sort_order INT NOT NULL DEFAULT 0,
 attrs TEXT NULL, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted TINYINT NOT NULL DEFAULT 0,
 KEY idx_sc_script(store_id, script_id, deleted, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS schedule_character_assignment (
 assignment_id BIGINT UNSIGNED NOT NULL PRIMARY KEY, schedule_id BIGINT UNSIGNED NOT NULL,
 character_id BIGINT UNSIGNED NOT NULL, dm_id BIGINT UNSIGNED NOT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 角色异常检查：应为空
SELECT c.character_id, c.script_id, c.store_id, c.role_type FROM script_character c
 LEFT JOIN `script` s ON s.script_id = c.script_id AND s.store_id = c.store_id
 WHERE c.deleted = 0 AND (s.script_id IS NULL OR s.deleted <> 0 OR c.role_type IS NULL
   OR c.role_type NOT IN (1, 2, 3) OR NULLIF(TRIM(c.name), '') IS NULL OR CHAR_LENGTH(c.name) > 100);

-- 业务表行数基线（保存结果用于换名后核对）
SELECT 'schedule' AS src, COUNT(*) AS n FROM `schedule`
 UNION ALL SELECT 'assignment', COUNT(*) FROM schedule_character_assignment
 UNION ALL SELECT 'payslip', COUNT(*) FROM payslip
 UNION ALL SELECT 'detail', COUNT(*) FROM payslip_detail
 UNION ALL SELECT 'adjustment', COUNT(*) FROM payslip_adjustment;

-- ------------------------------------------------------------
-- C. 复制保留数据（空结构 + 基础表数据）
-- ------------------------------------------------------------
CREATE TABLE rp2_script LIKE `script`;
CREATE TABLE rp2_character LIKE script_character;
CREATE TABLE rp2_skill LIKE dm_skill;
CREATE TABLE rp2_lock LIKE seat_lock_record;
CREATE TABLE rp2_schedule LIKE `schedule`;
CREATE TABLE rp2_payslip LIKE payslip;
CREATE TABLE rp2_detail LIKE payslip_detail;
CREATE TABLE rp2_adjustment LIKE payslip_adjustment;

START TRANSACTION;
INSERT INTO rp2_script SELECT * FROM `script`;
INSERT INTO rp2_character SELECT * FROM script_character;
INSERT INTO rp2_skill SELECT * FROM dm_skill;
INSERT INTO rp2_lock SELECT * FROM seat_lock_record;
COMMIT;

-- 解除已释放/过期/已软删锁对旧测试排班的引用；结果必须为空
UPDATE rp2_lock SET schedule_id = NULL, updated_at = updated_at
 WHERE schedule_id IS NOT NULL AND (deleted = 1 OR status IN (0, 2, 3));
SELECT lock_id, status FROM rp2_lock WHERE schedule_id IS NOT NULL;

-- ------------------------------------------------------------
-- C1. 修仙配置由门店级拆到剧本级（V3）
-- ------------------------------------------------------------
CREATE TABLE rp2_night LIKE night_shift_config;

ALTER TABLE rp2_night
 DROP INDEX uk_store_id,
 ADD COLUMN script_id BIGINT UNSIGNED NOT NULL AFTER store_id,
 ADD UNIQUE KEY uk_rp2_night_script(store_id, script_id),
 ADD CONSTRAINT ck_rp2_night_amount CHECK (tier1_amount >= 0 AND tier2_amount >= 0 AND tier3_amount >= 0),
 ADD CONSTRAINT ck_rp2_night_times CHECK (
  TIME_TO_SEC(tier1_start) BETWEEN 0 AND 86399 AND TIME_TO_SEC(tier1_end) BETWEEN 0 AND 86399
  AND TIME_TO_SEC(tier2_start) BETWEEN 0 AND 86399 AND TIME_TO_SEC(tier2_end) BETWEEN 0 AND 86399
  AND TIME_TO_SEC(tier3_start) BETWEEN 0 AND 86399 AND TIME_TO_SEC(tier3_end) BETWEEN 0 AND 86399);

CREATE TABLE rp2_override LIKE night_shift_override;

ALTER TABLE rp2_override
 DROP INDEX uk_store_date,
 ADD COLUMN script_id BIGINT UNSIGNED NOT NULL AFTER store_id,
 MODIFY tier1_amount INT NULL DEFAULT NULL COMMENT '分，NULL取本剧本第一档',
 MODIFY tier2_amount INT NULL DEFAULT NULL COMMENT '分，NULL取本剧本第二档',
 MODIFY tier3_amount INT NULL DEFAULT NULL COMMENT '分，NULL取本剧本第三档',
 ADD UNIQUE KEY uk_rp2_script_date(store_id, script_id, override_date),
 ADD CONSTRAINT ck_rp2_override_amount CHECK (
  (tier1_amount IS NULL OR tier1_amount >= 0) AND (tier2_amount IS NULL OR tier2_amount >= 0)
  AND (tier3_amount IS NULL OR tier3_amount >= 0));

START TRANSACTION;
INSERT INTO rp2_night
 (config_id, store_id, script_id, tier1_start, tier1_end, tier1_amount,
  tier2_start, tier2_end, tier2_amount, tier3_start, tier3_end, tier3_amount,
  remark, created_at, updated_at, deleted)
SELECT s.script_id, s.store_id, s.script_id, c.tier1_start, c.tier1_end, c.tier1_amount,
 c.tier2_start, c.tier2_end, c.tier2_amount, c.tier3_start, c.tier3_end, c.tier3_amount,
 c.remark, c.created_at, c.updated_at, 0
 FROM rp2_script s
 LEFT JOIN night_shift_config m ON m.store_id = s.store_id AND m.deleted = 0
 JOIN night_shift_config c ON c.store_id = IF(m.config_id IS NULL, 0, s.store_id) AND c.deleted = 0
 WHERE s.deleted = 0;

INSERT INTO rp2_override
 (override_id, store_id, script_id, override_date, override_type, tier1_amount, tier2_amount,
  tier3_amount, description, created_by, created_at, updated_at, deleted)
SELECT ROW_NUMBER() OVER (ORDER BY s.store_id, s.script_id, o.override_date, o.override_id),
 s.store_id, s.script_id, o.override_date, o.override_type, NULLIF(o.tier1_amount, -1),
 NULLIF(o.tier2_amount, -1), NULLIF(o.tier3_amount, -1), o.description, o.created_by, o.created_at, o.updated_at, 0
 FROM rp2_script s
 LEFT JOIN night_shift_config m ON m.store_id = s.store_id AND m.deleted = 0
 JOIN night_shift_override o ON o.deleted = 0 AND
 (o.store_id = s.store_id OR (o.store_id = 0 AND m.config_id IS NULL AND NOT EXISTS (
   SELECT 1 FROM night_shift_override local_o WHERE local_o.store_id = s.store_id
   AND local_o.override_date = o.override_date AND local_o.deleted = 0)))
 WHERE s.deleted = 0;

SELECT (SELECT COUNT(*) FROM rp2_script WHERE deleted = 0) AS expected_configs,
       (SELECT COUNT(*) FROM rp2_night WHERE deleted = 0) AS copied_configs;
COMMIT;

-- ------------------------------------------------------------
-- D. 角色工资、资格、人数、技能
-- ------------------------------------------------------------
ALTER TABLE rp2_character
 ADD COLUMN role_pay_cents INT NULL COMMENT '角色每场工资，分',
 ADD COLUMN night_eligible TINYINT NOT NULL DEFAULT 0 COMMENT '参与修仙平分',
 MODIFY COLUMN name VARCHAR(100) NOT NULL COMMENT '角色名称',
 MODIFY COLUMN attrs TEXT NULL COMMENT '扩展属性',
 ADD CONSTRAINT ck_rp2_eligible CHECK (night_eligible IN (0, 1));

-- 旧部署角色表索引对齐（如缺少复合索引则重建）
SET @has_old_sc_idx := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'rp2_character' AND index_name = 'idx_script_id');
SET @sc_idx_sql := IF(@has_old_sc_idx > 0,
  'ALTER TABLE rp2_character DROP INDEX idx_script_id, DROP INDEX idx_store_id, ADD KEY idx_sc_script(store_id, script_id, deleted, sort_order)',
  'SELECT 1');
PREPARE st FROM @sc_idx_sql; EXECUTE st; DEALLOCATE PREPARE st;

UPDATE rp2_character c JOIN `script` s ON s.store_id = c.store_id AND s.script_id = c.script_id
 SET c.role_pay_cents = CASE c.role_type WHEN 1 THEN s.lead_pay
   WHEN 2 THEN s.support_pay WHEN 3 THEN s.cameo_pay END,
   c.updated_at = c.updated_at
 WHERE c.role_pay_cents IS NULL AND c.role_type IN (1, 2, 3);

-- 应为空
SELECT character_id FROM rp2_character
 WHERE (deleted = 0 AND role_pay_cents IS NULL) OR role_pay_cents < 0;

ALTER TABLE rp2_character ADD CONSTRAINT ck_rp2_role_pay
 CHECK ((deleted <> 0 OR role_pay_cents IS NOT NULL) AND (role_pay_cents IS NULL OR role_pay_cents >= 0));

-- 无角色剧本清单（交接补录参考）
SELECT s.store_id, s.script_id, s.name, s.lead_count, s.support_count, s.cameo_count
 FROM rp2_script s LEFT JOIN rp2_character c ON c.store_id = s.store_id
 AND c.script_id = s.script_id AND c.deleted = 0
 WHERE s.deleted = 0 AND c.character_id IS NULL;

UPDATE rp2_script s JOIN (
 SELECT store_id, script_id, SUM(role_type = 1) AS n1, SUM(role_type = 2) AS n2, SUM(role_type = 3) AS n3
 FROM rp2_character WHERE deleted = 0 GROUP BY store_id, script_id
) c ON c.store_id = s.store_id AND c.script_id = s.script_id
 SET s.lead_count = c.n1, s.support_count = c.n2, s.cameo_count = c.n3, s.updated_at = s.updated_at;

ALTER TABLE rp2_script DROP COLUMN lead_pay, DROP COLUMN support_pay, DROP COLUMN cameo_pay,
 ADD COLUMN row_version INT NOT NULL DEFAULT 0;

-- 仅当 character_id 不存在时补列；已存在则跳过（兼容已有技能列的部署）
SET @has_skill_char := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'rp2_skill' AND column_name = 'character_id');
SET @skill_col_sql := IF(@has_skill_char = 0,
  'ALTER TABLE rp2_skill ADD COLUMN character_id BIGINT UNSIGNED NULL',
  'SELECT 1');
PREPARE st FROM @skill_col_sql; EXECUTE st; DEALLOCATE PREPARE st;

-- 两条均应为空
SELECT k.skill_id, k.dm_id, k.ref_id, k.character_id FROM rp2_skill k
 LEFT JOIN dm_staff d ON d.dm_id = k.dm_id
 LEFT JOIN rp2_character c ON c.character_id = k.character_id AND c.store_id = d.store_id
 AND c.script_id = k.ref_id AND c.deleted = 0
 WHERE k.deleted = 0 AND k.skill_type = 3 AND c.character_id IS NULL;

SELECT dm_id, skill_type, IF(skill_type = 3, character_id, ref_id) AS target_id, COUNT(*) AS n
 FROM rp2_skill WHERE deleted = 0 AND IF(skill_type = 3, character_id, ref_id) IS NOT NULL
 GROUP BY dm_id, skill_type, IF(skill_type = 3, character_id, ref_id) HAVING COUNT(*) > 1;

ALTER TABLE rp2_skill DROP INDEX uk_dm_skill,
 ADD COLUMN active_target_id BIGINT UNSIGNED GENERATED ALWAYS AS
 (CASE WHEN deleted = 0 THEN IF(skill_type = 3, character_id, ref_id) ELSE NULL END) STORED,
 ADD UNIQUE KEY uk_rp2_skill(dm_id, skill_type, active_target_id),
 ADD KEY ix_rp2_candidate(character_id, skill_type, deleted, dm_id),
 ADD CONSTRAINT ck_rp2_skill CHECK (deleted <> 0 OR skill_type <> 3 OR (character_id IS NOT NULL AND ref_id IS NOT NULL));

-- ------------------------------------------------------------
-- E. 新排班、分配、工资（影子表均为空）
-- ------------------------------------------------------------
ALTER TABLE rp2_schedule
 DROP INDEX idx_lead_dm_id, DROP COLUMN lead_dm_id, DROP COLUMN support_dm_ids,
 DROP COLUMN cameo_dm_ids, DROP COLUMN actual_end_time,
 MODIFY end_time TIME NOT NULL,
 ADD COLUMN end_date DATE NOT NULL,
 ADD COLUMN starts_at DATETIME GENERATED ALWAYS AS (TIMESTAMP(schedule_date, start_time)) STORED,
 ADD COLUMN ends_at DATETIME GENERATED ALWAYS AS (TIMESTAMP(end_date, end_time)) STORED,
 ADD COLUMN actual_end_at DATETIME NULL,
 ADD COLUMN script_name_snapshot VARCHAR(100) NOT NULL,
 ADD COLUMN room_key VARCHAR(50) GENERATED ALWAYS AS (NULLIF(LOWER(TRIM(room_name)), '')) STORED,
 ADD COLUMN night_rule_snapshot JSON NOT NULL,
 ADD COLUMN night_tier TINYINT NULL,
 ADD COLUMN night_pool_cents INT NOT NULL DEFAULT 0,
 ADD COLUMN night_recipient_count INT NOT NULL DEFAULT 0,
 ADD COLUMN row_version INT NOT NULL DEFAULT 0,
 ADD KEY ix_rp2_room(store_id, room_key, deleted, starts_at, ends_at),
 ADD KEY ix_rp2_pay(store_id, deleted, schedule_date, status, ends_at),
 ADD CONSTRAINT ck_rp2_time CHECK (ends_at > starts_at AND (actual_end_at IS NULL OR actual_end_at > starts_at)),
 ADD CONSTRAINT ck_rp2_pool CHECK (night_pool_cents >= 0 AND night_recipient_count >= 0
 AND night_extra >= 0 AND night_extra <= night_pool_cents);

CREATE TABLE rp2_assignment (
 assignment_id BIGINT UNSIGNED NOT NULL PRIMARY KEY, store_id BIGINT UNSIGNED NOT NULL,
 schedule_id BIGINT UNSIGNED NOT NULL, script_id BIGINT UNSIGNED NOT NULL,
 character_id BIGINT UNSIGNED NOT NULL, dm_id BIGINT UNSIGNED NOT NULL,
 character_name_snapshot VARCHAR(100) NOT NULL, role_type_snapshot TINYINT NOT NULL,
 pay_cents_snapshot INT NOT NULL, night_eligible_snapshot TINYINT NOT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted TINYINT NOT NULL DEFAULT 0,
 active_character_id BIGINT UNSIGNED GENERATED ALWAYS AS (IF(deleted = 0, character_id, NULL)) STORED,
 UNIQUE KEY uk_rp2_assignment(schedule_id, active_character_id),
 KEY ix_rp2_dm(store_id, dm_id, deleted, role_type_snapshot, schedule_id),
 KEY ix_rp2_by_schedule(store_id, schedule_id, deleted, dm_id),
 CONSTRAINT ck_rp2_assignment CHECK (pay_cents_snapshot >= 0 AND role_type_snapshot IN (1, 2, 3)
 AND night_eligible_snapshot IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE rp2_payslip
 DROP COLUMN total_lead_pay, DROP COLUMN total_support_pay, DROP COLUMN total_cameo_pay,
 ADD COLUMN total_role_pay BIGINT NOT NULL DEFAULT 0,
 ADD COLUMN session_count INT NOT NULL DEFAULT 0,
 ADD COLUMN calculated_at DATETIME NULL,
 ADD COLUMN row_version INT NOT NULL DEFAULT 0,
 MODIFY total_amount BIGINT NOT NULL DEFAULT 0,
 MODIFY total_adjustment BIGINT NOT NULL DEFAULT 0,
 MODIFY total_night_extra BIGINT NOT NULL DEFAULT 0,
 MODIFY total_base_pay BIGINT NOT NULL DEFAULT 0,
 MODIFY total_seniority_bonus BIGINT NOT NULL DEFAULT 0,
 ADD KEY ix_rp2_month(store_id, `year_month`, status, deleted);

ALTER TABLE rp2_detail
 MODIFY detail_type TINYINT NOT NULL COMMENT '1阶梯底薪 5修仙补贴 6工龄奖 8角色工资',
 ADD COLUMN assignment_id BIGINT UNSIGNED NULL, ADD COLUMN script_id BIGINT UNSIGNED NULL,
 ADD COLUMN character_id BIGINT UNSIGNED NULL, ADD COLUMN character_name_snapshot VARCHAR(100) NULL,
 ADD COLUMN role_type_snapshot TINYINT NULL, ADD COLUMN script_name_snapshot VARCHAR(100) NULL,
 ADD COLUMN starts_at_snapshot DATETIME NULL, ADD COLUMN ends_at_snapshot DATETIME NULL,
 ADD COLUMN actual_end_at_snapshot DATETIME NULL, ADD COLUMN room_name_snapshot VARCHAR(50) NULL,
 ADD COLUMN night_tier_snapshot TINYINT NULL, ADD COLUMN night_pool_snapshot INT NULL,
 ADD COLUMN recipient_count_snapshot INT NULL,
 ADD COLUMN active_assignment_id BIGINT UNSIGNED GENERATED ALWAYS AS
 (IF(deleted = 0 AND detail_type = 8, assignment_id, NULL)) STORED,
 ADD COLUMN active_night_schedule BIGINT UNSIGNED GENERATED ALWAYS AS
 (IF(deleted = 0 AND detail_type = 5, schedule_id, NULL)) STORED,
 ADD UNIQUE KEY uk_rp2_role_line(active_assignment_id),
 ADD UNIQUE KEY uk_rp2_night_line(payslip_id, active_night_schedule),
 ADD CONSTRAINT ck_rp2_detail CHECK (detail_type IN (1, 5, 6, 8)
 AND (detail_type <> 8 OR (assignment_id IS NOT NULL AND character_id IS NOT NULL AND schedule_id IS NOT NULL))
 AND (detail_type <> 5 OR schedule_id IS NOT NULL));

CREATE TABLE rp2_end_log (
 log_id BIGINT UNSIGNED NOT NULL PRIMARY KEY, store_id BIGINT UNSIGNED NOT NULL,
 schedule_id BIGINT UNSIGNED NOT NULL, operator_id BIGINT UNSIGNED NOT NULL,
 old_actual_end DATETIME NULL, new_actual_end DATETIME NULL,
 old_extra INT NOT NULL, new_extra INT NOT NULL, reason VARCHAR(255) NOT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY ix_rp2_end_log(store_id, schedule_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
