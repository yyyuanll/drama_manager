-- ============================================================
-- rollback_before_writes.sql
-- 对应开发计划 09.4：仅在 G 之后、无任何新业务写入时执行
-- ============================================================

RENAME TABLE
 `script` TO retired_rp2_script, bak_rp2_script TO `script`,
 script_character TO retired_rp2_character, bak_rp2_character TO script_character,
 dm_skill TO retired_rp2_skill, bak_rp2_skill TO dm_skill,
 seat_lock_record TO retired_rp2_lock, bak_rp2_lock TO seat_lock_record,
 night_shift_config TO retired_rp2_night, bak_rp2_night TO night_shift_config,
 night_shift_override TO retired_rp2_override, bak_rp2_override TO night_shift_override,
 `schedule` TO retired_rp2_schedule, bak_rp2_schedule TO `schedule`,
 schedule_character_assignment TO retired_rp2_assignment, bak_rp2_assignment TO schedule_character_assignment,
 payslip TO retired_rp2_payslip, bak_rp2_payslip TO payslip,
 payslip_detail TO retired_rp2_detail, bak_rp2_detail TO payslip_detail,
 payslip_adjustment TO retired_rp2_adjustment, bak_rp2_adjustment TO payslip_adjustment,
 schedule_end_log TO retired_rp2_end_log;

SELECT (SELECT COUNT(*) FROM `script`) AS scripts,
       (SELECT COUNT(*) FROM `script`) AS old_scripts_live,
       (SELECT COUNT(*) FROM payslip) AS payslips,
       (SELECT COUNT(*) FROM member) AS members;
