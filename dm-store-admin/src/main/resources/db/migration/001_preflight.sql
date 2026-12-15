-- ============================================================
-- 001_preflight.sql  (只读预检，在隔离测试库副本执行，不写死 USE)
-- 对应开发计划 03-A
-- ============================================================

SELECT DATABASE() AS db_name, VERSION() AS mysql_version, @@sql_mode AS sql_mode;

-- 应为空：不得存在任意 rp2_/bak_rp2_/retired_rp2_ 对象
SELECT table_name FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name REGEXP '^(rp2_|bak_rp2_|retired_rp2_)';

-- 盘点现有表结构与引擎，所有被交换表必须为 InnoDB
SELECT t.table_name, t.engine, c.column_name, c.column_type, c.is_nullable, c.column_default, c.extra
 FROM information_schema.tables t JOIN information_schema.columns c
   ON c.table_schema = t.table_schema AND c.table_name = t.table_name
 WHERE t.table_schema = DATABASE() AND t.table_name IN
   ('script', 'script_character', 'schedule', 'schedule_character_assignment', 'dm_skill',
    'payslip', 'payslip_detail', 'payslip_adjustment', 'seat_lock_record',
    'night_shift_config', 'night_shift_override')
 ORDER BY t.table_name, c.ordinal_position;

-- 外键 / 触发器 / 视图检查：有结果必须停止并单独设计保留方案
SELECT table_name, constraint_name, referenced_table_name FROM information_schema.key_column_usage
 WHERE (table_schema = DATABASE() OR referenced_table_schema = DATABASE())
   AND referenced_table_name IS NOT NULL;

SELECT event_object_table, trigger_name FROM information_schema.triggers WHERE trigger_schema = DATABASE();

SELECT view_name, table_name FROM information_schema.view_table_usage WHERE table_schema = DATABASE();

-- 索引盘点
SELECT table_name, index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
 FROM information_schema.statistics WHERE table_schema = DATABASE()
   AND table_name IN ('dm_skill', 'schedule', 'payslip', 'payslip_detail', 'script_character',
                      'night_shift_config', 'night_shift_override')
 GROUP BY table_name, index_name, non_unique;

-- 关联锁记录：有仍占用（status NOT IN (0,2,3)）的关联锁必须先行按原业务释放
SELECT COUNT(*) AS linked_locks,
       SUM(CASE WHEN deleted = 0 AND status NOT IN (0, 2, 3) THEN 1 ELSE 0 END) AS active_locks
 FROM seat_lock_record WHERE schedule_id IS NOT NULL;

-- 数据异常检查（均应返回 0 行）
SELECT store_id, min_sessions, COUNT(*) AS n FROM tiered_base_pay_config
 WHERE deleted = 0 GROUP BY store_id, min_sessions HAVING COUNT(*) > 1;

SELECT store_id, script_id FROM `script` WHERE lead_pay < 0 OR support_pay < 0 OR cameo_pay < 0;

SELECT store_id, COUNT(*) AS n FROM night_shift_config WHERE deleted = 0
 GROUP BY store_id HAVING COUNT(*) > 1;

SELECT store_id, override_date, COUNT(*) AS n FROM night_shift_override WHERE deleted = 0
 GROUP BY store_id, override_date HAVING COUNT(*) > 1;

-- 缺少本店配置且缺少系统默认配置（store_id=0）的剧本：阻断该批次
SELECT s.store_id, s.script_id, s.name FROM `script` s
 LEFT JOIN night_shift_config m ON m.store_id = s.store_id AND m.deleted = 0
 LEFT JOIN night_shift_config g ON g.store_id = 0 AND g.deleted = 0
 WHERE s.deleted = 0 AND m.config_id IS NULL AND g.config_id IS NULL;

SELECT config_id FROM night_shift_config WHERE deleted = 0 AND
 (LEAST(tier1_amount, tier2_amount, tier3_amount) < 0
  OR LEAST(TIME_TO_SEC(tier1_start), TIME_TO_SEC(tier1_end), TIME_TO_SEC(tier2_start),
           TIME_TO_SEC(tier2_end), TIME_TO_SEC(tier3_start), TIME_TO_SEC(tier3_end)) < 0
  OR GREATEST(TIME_TO_SEC(tier1_start), TIME_TO_SEC(tier1_end), TIME_TO_SEC(tier2_start),
              TIME_TO_SEC(tier2_end), TIME_TO_SEC(tier3_start), TIME_TO_SEC(tier3_end)) > 86399);

SELECT override_id FROM night_shift_override WHERE deleted = 0
 AND (tier1_amount < -1 OR tier2_amount < -1 OR tier3_amount < -1);

-- 旧唯一键核对（实际命名不同时需同步修改 002_prepare.sql）
SHOW INDEX FROM night_shift_config WHERE Non_unique = 0;
SHOW INDEX FROM night_shift_override WHERE Non_unique = 0;
SHOW INDEX FROM dm_skill WHERE Key_name = 'uk_dm_skill';
SHOW CREATE TABLE `schedule`;
