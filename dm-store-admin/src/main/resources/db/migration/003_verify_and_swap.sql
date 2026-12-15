-- ============================================================
-- 003_verify_and_swap.sql
-- 对应开发计划 03-F（换名前校验）与 03-G（原子换名）
-- 所有校验结果必须符合注释中的预期，否则停止且不得执行 G
-- ============================================================

-- ---------------- F. 换名前校验 ----------------
-- 全部差值应为 0
SELECT (SELECT COUNT(*) FROM `script`) - (SELECT COUNT(*) FROM rp2_script) AS script_diff,
       (SELECT COUNT(*) FROM script_character) - (SELECT COUNT(*) FROM rp2_character) AS character_diff,
       (SELECT COUNT(*) FROM dm_skill) - (SELECT COUNT(*) FROM rp2_skill) AS skill_diff,
       (SELECT COUNT(*) FROM seat_lock_record) - (SELECT COUNT(*) FROM rp2_lock) AS lock_diff,
       (SELECT COUNT(*) FROM rp2_script WHERE deleted = 0) - (SELECT COUNT(*) FROM rp2_night) AS rule_diff;

-- 常规配置逐剧本比对：应为 0 行
SELECT s.store_id, s.script_id, c.config_id AS source_id, n.config_id AS copied_id
 FROM rp2_script s
 LEFT JOIN night_shift_config m ON m.store_id = s.store_id AND m.deleted = 0
 LEFT JOIN night_shift_config c ON c.store_id = IF(m.config_id IS NULL, 0, s.store_id) AND c.deleted = 0
 LEFT JOIN rp2_night n ON n.store_id = s.store_id AND n.script_id = s.script_id AND n.deleted = 0
 WHERE s.deleted = 0 AND (c.config_id IS NULL OR n.config_id IS NULL
  OR n.tier1_start <> c.tier1_start OR n.tier1_end <> c.tier1_end OR n.tier1_amount <> c.tier1_amount
  OR n.tier2_start <> c.tier2_start OR n.tier2_end <> c.tier2_end OR n.tier2_amount <> c.tier2_amount
  OR n.tier3_start <> c.tier3_start OR n.tier3_end <> c.tier3_end OR n.tier3_amount <> c.tier3_amount);

-- 三档时段按秒展开，跨午夜拆两段；相交或零跨度应为 0 行
WITH tiers AS (
 SELECT script_id, 1 AS k, TIME_TO_SEC(tier1_start) AS lo, TIME_TO_SEC(tier1_end) AS hi FROM rp2_night
 UNION ALL SELECT script_id, 2, TIME_TO_SEC(tier2_start), TIME_TO_SEC(tier2_end) FROM rp2_night
 UNION ALL SELECT script_id, 3, TIME_TO_SEC(tier3_start), TIME_TO_SEC(tier3_end) FROM rp2_night
), segments AS (
 SELECT script_id, k, lo, IF(lo > hi, 86399, hi) AS hi FROM tiers
 UNION ALL SELECT script_id, k, 0, hi FROM tiers WHERE lo > hi
)
SELECT a.script_id, a.k AS tier_a, b.k AS tier_b FROM segments a JOIN segments b
 ON a.script_id = b.script_id AND a.k < b.k AND a.lo <= b.hi AND b.lo <= a.hi
UNION ALL SELECT script_id, k, k FROM tiers WHERE lo = hi;

-- 特殊日期按“剧本×适用日期”双向核对：应为 0 行
WITH expected AS (
 SELECT s.store_id, s.script_id, o.override_date, o.override_type,
 NULLIF(o.tier1_amount, -1) AS v1, NULLIF(o.tier2_amount, -1) AS v2, NULLIF(o.tier3_amount, -1) AS v3
 FROM rp2_script s JOIN night_shift_override o ON o.store_id = s.store_id AND o.deleted = 0 WHERE s.deleted = 0
 UNION ALL
 SELECT s.store_id, s.script_id, o.override_date, o.override_type,
 NULLIF(o.tier1_amount, -1), NULLIF(o.tier2_amount, -1), NULLIF(o.tier3_amount, -1)
 FROM rp2_script s JOIN night_shift_override o ON o.store_id = 0 AND o.deleted = 0
 WHERE s.deleted = 0 AND NOT EXISTS (SELECT 1 FROM night_shift_config m WHERE m.store_id = s.store_id AND m.deleted = 0)
 AND NOT EXISTS (SELECT 1 FROM night_shift_override x WHERE x.store_id = s.store_id
 AND x.override_date = o.override_date AND x.deleted = 0)
)
SELECT e.store_id, e.script_id, e.override_date, 'missing_or_changed' AS issue
 FROM expected e LEFT JOIN rp2_override n ON n.store_id = e.store_id AND n.script_id = e.script_id
 AND n.override_date = e.override_date AND n.deleted = 0
 WHERE n.override_id IS NULL OR n.override_type <> e.override_type OR NOT (n.tier1_amount <=> e.v1)
 OR NOT (n.tier2_amount <=> e.v2) OR NOT (n.tier3_amount <=> e.v3)
UNION ALL
SELECT n.store_id, n.script_id, n.override_date, 'unexpected' FROM rp2_override n
 LEFT JOIN expected e ON e.store_id = n.store_id AND e.script_id = n.script_id AND e.override_date = n.override_date
 WHERE n.deleted = 0 AND e.script_id IS NULL;

-- 价格比对：应为 0
SELECT COUNT(*) AS wrong_price FROM rp2_character c
 LEFT JOIN `script` s ON s.script_id = c.script_id AND s.store_id = c.store_id
 WHERE c.deleted = 0 AND (s.script_id IS NULL OR NOT (c.role_pay_cents <=>
 CASE c.role_type WHEN 1 THEN s.lead_pay WHEN 2 THEN s.support_pay WHEN 3 THEN s.cameo_pay END));

-- 五张业务影子表为空：应为 0
SELECT (SELECT COUNT(*) FROM rp2_schedule) + (SELECT COUNT(*) FROM rp2_assignment)
     + (SELECT COUNT(*) FROM rp2_payslip) + (SELECT COUNT(*) FROM rp2_detail)
     + (SELECT COUNT(*) FROM rp2_adjustment) + (SELECT COUNT(*) FROM rp2_end_log) AS expected_zero;

-- ---------------- G. 原子换名（仅限已确认的纯测试库、停写状态） ----------------
RENAME TABLE
 `script` TO bak_rp2_script, rp2_script TO `script`,
 script_character TO bak_rp2_character, rp2_character TO script_character,
 dm_skill TO bak_rp2_skill, rp2_skill TO dm_skill,
 seat_lock_record TO bak_rp2_lock, rp2_lock TO seat_lock_record,
 night_shift_config TO bak_rp2_night, rp2_night TO night_shift_config,
 night_shift_override TO bak_rp2_override, rp2_override TO night_shift_override,
 `schedule` TO bak_rp2_schedule, rp2_schedule TO `schedule`,
 schedule_character_assignment TO bak_rp2_assignment, rp2_assignment TO schedule_character_assignment,
 payslip TO bak_rp2_payslip, rp2_payslip TO payslip,
 payslip_detail TO bak_rp2_detail, rp2_detail TO payslip_detail,
 payslip_adjustment TO bak_rp2_adjustment, rp2_adjustment TO payslip_adjustment,
 rp2_end_log TO schedule_end_log;

SELECT 'schedule' AS kind, (SELECT COUNT(*) FROM bak_rp2_schedule) AS archived, COUNT(*) AS live FROM `schedule`
 UNION ALL SELECT 'assignment', (SELECT COUNT(*) FROM bak_rp2_assignment), COUNT(*) FROM schedule_character_assignment
 UNION ALL SELECT 'payslip', (SELECT COUNT(*) FROM bak_rp2_payslip), COUNT(*) FROM payslip
 UNION ALL SELECT 'detail', (SELECT COUNT(*) FROM bak_rp2_detail), COUNT(*) FROM payslip_detail
 UNION ALL SELECT 'adjustment', (SELECT COUNT(*) FROM bak_rp2_adjustment), COUNT(*) FROM payslip_adjustment;
