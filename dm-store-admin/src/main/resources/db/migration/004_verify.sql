-- ============================================================
-- 004_verify.sql  (换名后结构核对，在启动新服务前执行)
-- ============================================================

SHOW COLUMNS FROM `script` LIKE 'lead_pay';
SHOW COLUMNS FROM script_character LIKE 'role_pay_cents';
SHOW COLUMNS FROM script_character LIKE 'night_eligible';
SHOW COLUMNS FROM night_shift_config LIKE 'script_id';
SHOW COLUMNS FROM night_shift_override LIKE 'script_id';
SHOW COLUMNS FROM `schedule` LIKE 'end_date';
SHOW COLUMNS FROM `schedule` LIKE 'night_rule_snapshot';
SHOW COLUMNS FROM schedule_character_assignment LIKE 'pay_cents_snapshot';
SHOW COLUMNS FROM payslip LIKE 'total_role_pay';
SHOW COLUMNS FROM payslip_detail LIKE 'assignment_id';
SHOW TABLES LIKE 'schedule_end_log';

-- 基础数据行数应与迁移前一致（样例，人工核对）
SELECT (SELECT COUNT(*) FROM `script`) AS scripts,
       (SELECT COUNT(*) FROM script_character) AS script_characters,
       (SELECT COUNT(*) FROM dm_skill) AS dm_skills,
       (SELECT COUNT(*) FROM night_shift_config) AS night_configs,
       (SELECT COUNT(*) FROM night_shift_override) AS night_overrides,
       (SELECT COUNT(*) FROM member) AS members;

-- 任一未软删剧本缺修仙规则：应为 0
SELECT COUNT(*) AS scripts_without_rule FROM `script` s
 LEFT JOIN night_shift_config c ON c.store_id = s.store_id AND c.script_id = s.script_id AND c.deleted = 0
 WHERE s.deleted = 0 AND c.config_id IS NULL;

-- 任一未软删角色缺工资：应为 0
SELECT COUNT(*) AS chars_without_pay FROM script_character
 WHERE deleted = 0 AND (role_pay_cents IS NULL OR role_pay_cents < 0);

-- 新业务表应为空
SELECT (SELECT COUNT(*) FROM `schedule`) AS schedules,
       (SELECT COUNT(*) FROM schedule_character_assignment) AS assignments,
       (SELECT COUNT(*) FROM payslip) AS payslips,
       (SELECT COUNT(*) FROM payslip_detail) AS payslip_details;
