-- ============================================================
-- 005_night_tiers_dm_skills.sql
-- 对应开发计划 3.2 / 3.3（新修仙档位 + DM 技能/版本补齐）
-- 在隔离测试库备份并核对现有结构后分段执行；DDL 隐式提交。
-- 旧表 night_shift_config / night_shift_override 保留但新逻辑不再读写。
-- ============================================================

-- 3.2 一行一档的修仙档位表（组合主键，不用 selectById/updateById）
CREATE TABLE IF NOT EXISTS script_night_tier (
  store_id    BIGINT UNSIGNED NOT NULL,
  script_id   BIGINT UNSIGNED NOT NULL,
  tier_no     TINYINT UNSIGNED NOT NULL,
  day_offset  TINYINT UNSIGNED NOT NULL,
  start_time  TIME NOT NULL,
  amount_cents INT NOT NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (store_id, script_id, tier_no),
  UNIQUE KEY uk_nt_start (store_id, script_id, day_offset, start_time),
  CONSTRAINT ck_nt_no CHECK (tier_no BETWEEN 1 AND 3),
  CONSTRAINT ck_nt_offset CHECK (day_offset IN (0, 1)),
  CONSTRAINT ck_nt_time CHECK (TIME_TO_SEC(start_time) BETWEEN 0 AND 86399),
  CONSTRAINT ck_nt_amount CHECK (amount_cents >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 特殊日覆盖表（一行一档；不存在行即沿用基础价，0 元覆盖必须保留行）
CREATE TABLE IF NOT EXISTS script_night_override (
  store_id     BIGINT UNSIGNED NOT NULL,
  script_id    BIGINT UNSIGNED NOT NULL,
  open_date    DATE NOT NULL,
  tier_no      TINYINT UNSIGNED NOT NULL,
  amount_cents INT NOT NULL,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (store_id, script_id, open_date, tier_no),
  KEY ix_no_tier (store_id, script_id, tier_no),
  CONSTRAINT fk_no_tier FOREIGN KEY (store_id, script_id, tier_no)
    REFERENCES script_night_tier (store_id, script_id, tier_no) ON DELETE RESTRICT,
  CONSTRAINT ck_no_amount CHECK (amount_cents >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3.3 DM 员工乐观锁版本（缺列时执行）
-- ALTER TABLE dm_staff ADD COLUMN row_version INT NOT NULL DEFAULT 0;

-- 角色技能名称宽度对齐 script_character.name（100），避免静默截断
-- ALTER TABLE dm_skill MODIFY ref_name VARCHAR(100) NOT NULL;
