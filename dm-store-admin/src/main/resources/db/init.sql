-- ============================================================
-- 剧本杀管理平台 - 数据库初始化脚本
-- 版本: v3.0 | MySQL 8.0 | 字符集: utf8mb4
-- 金额字段统一使用 INT（分）
-- ============================================================

CREATE DATABASE IF NOT EXISTS dm_store
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE dm_store;

SET SESSION sql_mode = 'STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION';

-- ============================================================
-- 1. 门店表
-- ============================================================
CREATE TABLE `store` (
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `store_name`        VARCHAR(100)        NOT NULL    COMMENT '门店名称',
    `address`           VARCHAR(255)        DEFAULT NULL COMMENT '门店地址',
    `contact_phone`     VARCHAR(20)         DEFAULT NULL COMMENT '联系电话',
    `business_hours`    VARCHAR(100)        DEFAULT NULL COMMENT '营业时间，如 14:00-02:00',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1营业中 2暂停营业 3已关闭',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`store_id`),
    KEY `idx_status` (`status`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='门店表';

-- ============================================================
-- 2. 系统用户表
-- ============================================================
CREATE TABLE `sys_user` (
    `user_id`           BIGINT UNSIGNED     NOT NULL    COMMENT '用户ID',
    `store_id`          BIGINT UNSIGNED     DEFAULT NULL COMMENT '所属门店ID',
    `username`          VARCHAR(50)         NOT NULL    COMMENT '登录用户名',
    `password`          VARCHAR(128)        NOT NULL    COMMENT '密码（BCrypt加密）',
    `real_name`         VARCHAR(50)         DEFAULT NULL COMMENT '真实姓名',
    `phone`             VARCHAR(20)         DEFAULT NULL COMMENT '手机号',
    `email`             VARCHAR(100)        DEFAULT NULL COMMENT '邮箱',
    `avatar`            VARCHAR(255)        DEFAULT NULL COMMENT '头像URL',
    `role`              TINYINT             NOT NULL    DEFAULT 2 COMMENT '角色: 1超级管理员 2门店管理员 3店员',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1启用 2禁用',
    `last_login_at`     DATETIME            DEFAULT NULL COMMENT '最后登录时间',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`user_id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_role` (`role`),
    KEY `idx_status` (`status`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

-- ============================================================
-- 3. 会员表
-- ============================================================
CREATE TABLE `member` (
    `member_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '会员ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `name`              VARCHAR(50)         NOT NULL    COMMENT '会员姓名',
    `phone`             VARCHAR(20)         NOT NULL    COMMENT '手机号（加密存储）',
    `level`             TINYINT             NOT NULL    DEFAULT 1 COMMENT '会员等级: 1普通 2白银 3黄金 4钻石',
    `balance`           INT                 NOT NULL    DEFAULT 0 COMMENT '账户余额（分）',
    `total_recharge`    INT                 NOT NULL    DEFAULT 0 COMMENT '累计充值金额（分）',
    `total_spent`       INT                 NOT NULL    DEFAULT 0 COMMENT '累计消费金额（分）',
    `total_game_count`  INT                 NOT NULL    DEFAULT 0 COMMENT '累计打本次数',
    `seat_lock_count`   INT                 NOT NULL    DEFAULT 0 COMMENT '锁人次数（指定场次+DM的可用次数）',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1正常 2冻结',
    `remark`            VARCHAR(500)        DEFAULT NULL COMMENT '备注',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`member_id`),
    UNIQUE KEY `uk_store_phone` (`store_id`, `phone`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_level` (`level`),
    KEY `idx_status` (`status`),
    KEY `idx_phone` (`phone`),
    KEY `idx_deleted` (`deleted`),
    KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会员表';

-- ============================================================
-- 4. 会员等级配置表
-- ============================================================
CREATE TABLE `member_level_config` (
    `config_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '配置ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID（0表示系统默认配置）',
    `level`             TINYINT             NOT NULL    COMMENT '等级: 1普通 2白银 3黄金 4钻石',
    `level_name`        VARCHAR(20)         NOT NULL    COMMENT '等级名称',
    `min_spent`         INT                 NOT NULL    DEFAULT 0 COMMENT '最低累计消费门槛（分）',
    `discount_rate`     INT                 NOT NULL    DEFAULT 10000 COMMENT '折扣率（万分比，如 9500 表示 95折）',
    `icon_url`          VARCHAR(255)        DEFAULT NULL COMMENT '等级图标URL',
    `description`       VARCHAR(255)        DEFAULT NULL COMMENT '等级说明',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`config_id`),
    UNIQUE KEY `uk_store_level` (`store_id`, `level`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会员等级配置表';

-- ============================================================
-- 5. 交易流水表
-- ============================================================
CREATE TABLE `transaction_record` (
    `record_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '流水ID',
    `member_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '会员ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `trans_type`        TINYINT             NOT NULL    COMMENT '交易类型: 1充值 2消费 3退款 4充值赠送 5席次抵扣 6消费赠送金扣减',
    `amount`            INT                 NOT NULL    COMMENT '交易金额（分），充值为正，消费为负',
    `balance_before`    INT                 NOT NULL    COMMENT '交易前余额（分）',
    `balance_after`     INT                 NOT NULL    COMMENT '交易后余额（分）',
    `payment_method`    TINYINT             DEFAULT NULL COMMENT '支付方式: 1现金 2微信 3支付宝 4银行卡 5余额 6其他',
    `biz_type`          TINYINT             DEFAULT NULL COMMENT '业务类型: 1充值 2打本消费 3购买商品 4其他',
    `biz_id`            BIGINT UNSIGNED     DEFAULT NULL COMMENT '关联业务ID',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '交易备注',
    `operator_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '操作人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`record_id`),
    KEY `idx_member_id` (`member_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_trans_type` (`trans_type`),
    KEY `idx_biz_type` (`biz_type`),
    KEY `idx_created_at` (`created_at`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='交易流水表';

-- ============================================================
-- 6. 席次活动表
-- ============================================================
CREATE TABLE `seat_activity` (
    `activity_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '活动ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `name`              VARCHAR(100)        NOT NULL    COMMENT '活动名称',
    `activity_type`     TINYINT             NOT NULL    COMMENT '活动类型: 1节日 2周年庆 3促销 4自定义',
    `start_date`        DATE                NOT NULL    COMMENT '活动开始日期',
    `end_date`          DATE                NOT NULL    COMMENT '活动结束日期',
    `description`       VARCHAR(500)        DEFAULT NULL COMMENT '活动描述',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1草稿 2进行中 3已结束 4已取消',
    `created_by`        BIGINT UNSIGNED     NOT NULL    COMMENT '创建人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`activity_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_status` (`status`),
    KEY `idx_activity_type` (`activity_type`),
    KEY `idx_start_date` (`start_date`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='席次活动表';

-- ============================================================
-- 7. 席次活动规则表
-- ============================================================
CREATE TABLE `seat_activity_rule` (
    `rule_id`           BIGINT UNSIGNED     NOT NULL    COMMENT '规则ID',
    `activity_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '活动ID',
    `member_level`      TINYINT             NOT NULL    COMMENT '会员等级: 1普通 2白银 3黄金 4钻石',
    `grant_count`       INT                 NOT NULL    DEFAULT 0 COMMENT '发放席次数',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`rule_id`),
    UNIQUE KEY `uk_activity_level` (`activity_id`, `member_level`),
    KEY `idx_activity_id` (`activity_id`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='席次活动规则表';

-- ============================================================
-- 8. 席次发放记录表
-- ============================================================
CREATE TABLE `seat_grant_record` (
    `grant_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '发放记录ID',
    `member_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '会员ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `activity_id`       BIGINT UNSIGNED     DEFAULT NULL COMMENT '关联活动ID',
    `grant_type`        TINYINT             NOT NULL    COMMENT '发放渠道: 1活动赠送 2手动发放 3补偿发放 4新会员礼包',
    `grant_count`       INT                 NOT NULL    DEFAULT 1 COMMENT '发放席次数',
    `used_count`        INT                 NOT NULL    DEFAULT 0 COMMENT '已使用次数',
    `expired_at`        DATETIME            DEFAULT NULL COMMENT '过期时间',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1未使用 2已使用 3已过期 4已作废',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `granted_by`        BIGINT UNSIGNED     NOT NULL    COMMENT '发放人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`grant_id`),
    KEY `idx_member_id` (`member_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_activity_id` (`activity_id`),
    KEY `idx_status` (`status`),
    KEY `idx_expired_at` (`expired_at`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='席次发放记录表';

-- ============================================================
-- 9. 席次锁定记录表
-- ============================================================
CREATE TABLE `seat_lock_record` (
    `lock_id`           BIGINT UNSIGNED     NOT NULL    COMMENT '锁定记录ID',
    `member_id`         BIGINT UNSIGNED     DEFAULT NULL COMMENT '会员ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `schedule_id`       BIGINT UNSIGNED     DEFAULT NULL COMMENT '关联排班ID',
    `lock_type`         TINYINT             NOT NULL    COMMENT '锁定类型: 1排班预留 2会员预约 3手动锁定',
    `lock_count`        INT                 NOT NULL    DEFAULT 1 COMMENT '锁定席次数',
    `locked_at`         DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '锁定时间',
    `expire_at`         DATETIME            NOT NULL    COMMENT '过期时间',
    `released_at`       DATETIME            DEFAULT NULL COMMENT '释放时间',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1已锁定 2已释放 3已过期',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `locked_by`         BIGINT UNSIGNED     NOT NULL    COMMENT '锁定操作人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`lock_id`),
    KEY `idx_member_id` (`member_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_schedule_id` (`schedule_id`),
    KEY `idx_status` (`status`),
    KEY `idx_expire_at` (`expire_at`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='席次锁定记录表';

-- ============================================================
-- 9b. 锁人次数修改记录表
-- ============================================================
CREATE TABLE `seat_lock_history` (
    `history_id`        BIGINT UNSIGNED     NOT NULL    COMMENT '记录ID',
    `member_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '会员ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `old_count`         INT                 NOT NULL    DEFAULT 0 COMMENT '修改前次数',
    `new_count`         INT                 NOT NULL    DEFAULT 0 COMMENT '修改后次数',
    `delta`             INT                 NOT NULL    COMMENT '变化量（正数增加/负数减少）',
    `operator_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '操作人用户ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`history_id`),
    KEY `idx_member_id` (`member_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='锁人次数修改记录表';

-- ============================================================
-- 10. 剧本主表
-- ============================================================
CREATE TABLE `script` (
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '剧本ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `name`              VARCHAR(50)         NOT NULL    COMMENT '剧本名称',
    `type`              TINYINT             NOT NULL    COMMENT '剧本类型: 1推理 2情感 3恐怖 4机制 5欢乐 6阵营 7还原 8立意 9其他',
    `difficulty`        TINYINT             NOT NULL    DEFAULT 3 COMMENT '难度: 1-5星',
    `duration_hours`    DECIMAL(3,1)        NOT NULL    COMMENT '预计时长（小时）',
    `player_min`        INT                 NOT NULL    COMMENT '最少人数',
    `player_max`        INT                 NOT NULL    COMMENT '最多人数',
    `lead_count`        INT                 NOT NULL    DEFAULT 0 COMMENT '主角人数',
    `support_count`     INT                 NOT NULL    DEFAULT 0 COMMENT '配角人数',
    `cameo_count`       INT                 NOT NULL    DEFAULT 0 COMMENT '客串人数',
    `purchase_cost`     INT                 NOT NULL    DEFAULT 0 COMMENT '剧本采购成本（分）',
    `is_exclusive`      TINYINT             NOT NULL    DEFAULT 0 COMMENT '是否独家: 0否 1是',
    `cover_url`         VARCHAR(255)        DEFAULT NULL COMMENT '剧本封面图URL',
    `publisher`         VARCHAR(100)        DEFAULT NULL COMMENT '发行商',
    `author`            VARCHAR(100)        DEFAULT NULL COMMENT '作者',
    `description`       TEXT                DEFAULT NULL COMMENT '剧本介绍',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1正常 2停用',
    `row_version`       INT                 NOT NULL    DEFAULT 0 COMMENT '乐观锁版本号',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`script_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_type` (`type`),
    KEY `idx_status` (`store_id`, `status`),
    KEY `idx_name` (`store_id`, `name`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本主表';

-- ============================================================
-- 10.1 剧本角色表
-- ============================================================
CREATE TABLE `script_character` (
    `character_id`      BIGINT UNSIGNED     NOT NULL    COMMENT '角色ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '所属剧本ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `name`              VARCHAR(100)        NOT NULL    COMMENT '角色名称',
    `role_type`         TINYINT             NOT NULL    COMMENT '1主角 2配角 3客串',
    `sort_order`        INT                 NOT NULL    DEFAULT 0 COMMENT '排序',
    `attrs`             TEXT                DEFAULT NULL COMMENT '扩展属性',
    `role_pay_cents`    INT                 DEFAULT NULL COMMENT '角色每场工资（分），软删行可为NULL',
    `night_eligible`    TINYINT             NOT NULL    DEFAULT 0 COMMENT '参与修仙补贴: 0否 1是',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`character_id`),
    KEY `idx_sc_script` (`store_id`, `script_id`, `deleted`, `sort_order`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_sc_role_pay` CHECK ((`deleted` <> 0 OR `role_pay_cents` IS NOT NULL)
        AND (`role_pay_cents` IS NULL OR `role_pay_cents` >= 0)),
    CONSTRAINT `ck_sc_eligible` CHECK (`night_eligible` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本角色表';

-- ============================================================
-- 11. 修仙加收默认配置表
-- ============================================================
CREATE TABLE `night_shift_config` (
    `config_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '配置ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '所属剧本ID',
    `tier1_start`       TIME                NOT NULL    COMMENT '第一时段开始',
    `tier1_end`         TIME                NOT NULL    COMMENT '第一时段结束',
    `tier1_amount`      INT                 NOT NULL    DEFAULT 0 COMMENT '第一时段全场补贴金额（分）',
    `tier2_start`       TIME                NOT NULL    COMMENT '第二时段开始',
    `tier2_end`         TIME                NOT NULL    COMMENT '第二时段结束',
    `tier2_amount`      INT                 NOT NULL    DEFAULT 0 COMMENT '第二时段全场补贴金额（分）',
    `tier3_start`       TIME                NOT NULL    COMMENT '第三时段开始',
    `tier3_end`         TIME                NOT NULL    COMMENT '第三时段结束',
    `tier3_amount`      INT                 NOT NULL    DEFAULT 0 COMMENT '第三时段全场补贴金额（分）',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`config_id`),
    UNIQUE KEY `uk_store_script` (`store_id`, `script_id`),
    KEY `idx_script_id` (`script_id`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_nsc_amount` CHECK (`tier1_amount` >= 0 AND `tier2_amount` >= 0 AND `tier3_amount` >= 0),
    CONSTRAINT `ck_nsc_times` CHECK (
        TIME_TO_SEC(`tier1_start`) BETWEEN 0 AND 86399 AND TIME_TO_SEC(`tier1_end`) BETWEEN 0 AND 86399
        AND TIME_TO_SEC(`tier2_start`) BETWEEN 0 AND 86399 AND TIME_TO_SEC(`tier2_end`) BETWEEN 0 AND 86399
        AND TIME_TO_SEC(`tier3_start`) BETWEEN 0 AND 86399 AND TIME_TO_SEC(`tier3_end`) BETWEEN 0 AND 86399)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本修仙规则表';

-- ============================================================
-- 11.1 阶梯式底薪配置表（按每月出场次数分档）
-- ============================================================
CREATE TABLE `tiered_base_pay_config` (
    `config_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '配置ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `min_sessions`      INT                 NOT NULL    COMMENT '该档所需最少出场场次（含）',
    `base_pay_cents`    INT                 NOT NULL    DEFAULT 0 COMMENT '该档底薪金额（分）',
    `sort_order`        INT                 NOT NULL    DEFAULT 0 COMMENT '排序（按 min_sessions 升序）',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`config_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='阶梯式底薪配置表';

-- ============================================================
-- 12. 修仙加收特殊时段覆盖表
-- ============================================================
CREATE TABLE `night_shift_override` (
    `override_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '覆盖ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '所属剧本ID',
    `override_date`     DATE                NOT NULL    COMMENT '覆盖日期（开场日）',
    `override_type`     TINYINT             NOT NULL    COMMENT '覆盖类型: 1节假日加收 2店庆优惠 3自定义',
    `tier1_amount`      INT                 DEFAULT NULL COMMENT '第一档金额（分），NULL取本剧本第一档',
    `tier2_amount`      INT                 DEFAULT NULL COMMENT '第二档金额（分），NULL取本剧本第二档',
    `tier3_amount`      INT                 DEFAULT NULL COMMENT '第三档金额（分），NULL取本剧本第三档',
    `description`       VARCHAR(255)        DEFAULT NULL COMMENT '说明',
    `created_by`        BIGINT UNSIGNED     NOT NULL    COMMENT '创建人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`override_id`),
    UNIQUE KEY `uk_script_date` (`store_id`, `script_id`, `override_date`),
    KEY `idx_override_date` (`override_date`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_nso_amount` CHECK (
        (`tier1_amount` IS NULL OR `tier1_amount` >= 0)
        AND (`tier2_amount` IS NULL OR `tier2_amount` >= 0)
        AND (`tier3_amount` IS NULL OR `tier3_amount` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本修仙特殊日期覆盖表';

-- ============================================================
-- 12.1 修仙档位表（一行一档；组合主键）
-- ============================================================
CREATE TABLE `script_night_tier` (
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '剧本ID',
    `tier_no`           TINYINT UNSIGNED    NOT NULL    COMMENT '档号 1~3',
    `day_offset`        TINYINT UNSIGNED    NOT NULL    COMMENT '0开场当日 1开场次日',
    `start_time`        TIME                NOT NULL    COMMENT '起算时间',
    `amount_cents`      INT                 NOT NULL    COMMENT '该档全场补贴金额（分）',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`store_id`, `script_id`, `tier_no`),
    UNIQUE KEY `uk_nt_start` (`store_id`, `script_id`, `day_offset`, `start_time`),
    CONSTRAINT `ck_nt_no` CHECK (`tier_no` BETWEEN 1 AND 3),
    CONSTRAINT `ck_nt_offset` CHECK (`day_offset` IN (0, 1)),
    CONSTRAINT `ck_nt_time` CHECK (TIME_TO_SEC(`start_time`) BETWEEN 0 AND 86399),
    CONSTRAINT `ck_nt_amount` CHECK (`amount_cents` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本修仙档位表';

-- ============================================================
-- 12.2 修仙特殊日期覆盖表（一行一档；不存在行即沿用基础价）
-- ============================================================
CREATE TABLE `script_night_override` (
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '剧本ID',
    `open_date`         DATE                NOT NULL    COMMENT '开场日期',
    `tier_no`           TINYINT UNSIGNED    NOT NULL    COMMENT '档号',
    `amount_cents`      INT                 NOT NULL    COMMENT '覆盖金额（分），0表示明确不发',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`store_id`, `script_id`, `open_date`, `tier_no`),
    KEY `ix_no_tier` (`store_id`, `script_id`, `tier_no`),
    CONSTRAINT `fk_no_tier` FOREIGN KEY (`store_id`, `script_id`, `tier_no`)
        REFERENCES `script_night_tier` (`store_id`, `script_id`, `tier_no`) ON DELETE RESTRICT,
    CONSTRAINT `ck_no_amount` CHECK (`amount_cents` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本修仙特殊日期覆盖表';

-- ============================================================
-- 13. DM档案表
-- ============================================================
CREATE TABLE `dm_staff` (
    `dm_id`             BIGINT UNSIGNED     NOT NULL    COMMENT 'DM ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '所属门店ID',
    `name`              VARCHAR(50)         NOT NULL    COMMENT 'DM姓名',
    `phone`             VARCHAR(20)         DEFAULT NULL COMMENT '手机号',
    `employment_type`   TINYINT             NOT NULL    DEFAULT 1 COMMENT '用工类型: 1全职 2兼职',
    `daily_base_pay`    INT                 NOT NULL    DEFAULT 0 COMMENT '日底薪（分）',
    `hourly_base_pay`   INT                 NOT NULL    DEFAULT 0 COMMENT '时薪底薪（分，兼职适用）',
    `default_lead_pay`  INT                 NOT NULL    DEFAULT 0 COMMENT '默认主DM带本费（分）',
    `default_support_pay` INT               NOT NULL    DEFAULT 0 COMMENT '默认副DM带本费（分）',
    `default_cameo_pay` INT                 NOT NULL    DEFAULT 0 COMMENT '默认客串费用（分）',
    `seniority_months`  INT                 NOT NULL    DEFAULT 0 COMMENT '工龄（月）',
    `seniority_bonus`   INT                 NOT NULL    DEFAULT 0 COMMENT '工龄奖金（分/月）',
    `avatar_url`        VARCHAR(255)        DEFAULT NULL COMMENT '头像URL',
    `intro`             VARCHAR(500)        DEFAULT NULL COMMENT '个人简介',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1在职 2休假中 3已离职',
    `joined_at`         DATE                NOT NULL    COMMENT '入职日期',
    `left_at`           DATE                DEFAULT NULL COMMENT '离职日期',
    `row_version`       INT                 NOT NULL    DEFAULT 0 COMMENT '乐观锁版本号',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`dm_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_status` (`status`),
    KEY `idx_employment_type` (`employment_type`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='DM档案表';

-- ============================================================
-- 14. DM技能矩阵表
-- ============================================================
CREATE TABLE `dm_skill` (
    `skill_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '技能ID',
    `dm_id`             BIGINT UNSIGNED     NOT NULL    COMMENT 'DM ID',
    `skill_type`        TINYINT             NOT NULL    COMMENT '技能类型: 1擅长剧本类型 2具体剧本 3具体角色',
    `ref_id`            BIGINT UNSIGNED     DEFAULT NULL COMMENT '关联ID（skill_type=1时为剧本类型，skill_type=2/3时为script_id）',
    `ref_name`          VARCHAR(100)        NOT NULL    COMMENT '名称',
    `proficiency`       TINYINT             NOT NULL    DEFAULT 2 COMMENT '熟练度: 1初学 2熟悉 3精通 4专家',
    `character_id`      BIGINT UNSIGNED     DEFAULT NULL COMMENT '角色ID(skill_type=3使用)',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    `active_target_id`  BIGINT UNSIGNED     GENERATED ALWAYS AS
        (CASE WHEN `deleted` = 0 THEN IF(`skill_type` = 3, `character_id`, `ref_id`) ELSE NULL END) STORED,
    PRIMARY KEY (`skill_id`),
    UNIQUE KEY `uk_dm_skill` (`dm_id`, `skill_type`, `active_target_id`),
    KEY `idx_dm_id` (`dm_id`),
    KEY `idx_skill_type` (`skill_type`),
    KEY `ix_dm_skill_candidate` (`character_id`, `skill_type`, `deleted`, `dm_id`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_dm_skill` CHECK (`deleted` <> 0 OR `skill_type` <> 3
        OR (`character_id` IS NOT NULL AND `ref_id` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='DM技能矩阵表';

-- ============================================================
-- 15. 休假记录表
-- ============================================================
CREATE TABLE `leave_record` (
    `leave_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '休假ID',
    `dm_id`             BIGINT UNSIGNED     NOT NULL    COMMENT 'DM ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `leave_type`        TINYINT             NOT NULL    COMMENT '请假类型: 1事假 2病假 3年假 4调休 5其他',
    `start_date`        DATE                NOT NULL    COMMENT '开始日期',
    `end_date`          DATE                NOT NULL    COMMENT '结束日期',
    `start_time`        TIME                DEFAULT NULL COMMENT '开始时间（半天假使用）',
    `end_time`          TIME                DEFAULT NULL COMMENT '结束时间（半天假使用）',
    `reason`            VARCHAR(255)        DEFAULT NULL COMMENT '请假原因',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1生效 2已取消',
    `approved_by`       BIGINT UNSIGNED     DEFAULT NULL COMMENT '审批人ID',
    `approved_at`       DATETIME            DEFAULT NULL COMMENT '审批时间',
    `reject_reason`     VARCHAR(255)        DEFAULT NULL COMMENT '驳回原因',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`leave_id`),
    KEY `idx_dm_id` (`dm_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_status` (`status`),
    KEY `idx_date_range` (`start_date`, `end_date`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='休假记录表';

-- ============================================================
-- 16. 排班计划表
-- ============================================================
CREATE TABLE `schedule` (
    `schedule_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '排班ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '剧本ID',
    `schedule_date`     DATE                NOT NULL    COMMENT '开场日期',
    `start_time`        TIME                NOT NULL    COMMENT '开始时间',
    `end_time`          TIME                NOT NULL    COMMENT '预计结束时间',
    `end_date`          DATE                NOT NULL    COMMENT '预计结束日期',
    `starts_at`         DATETIME            GENERATED ALWAYS AS (TIMESTAMP(`schedule_date`, `start_time`)) STORED COMMENT '开场时间',
    `ends_at`           DATETIME            GENERATED ALWAYS AS (TIMESTAMP(`end_date`, `end_time`)) STORED COMMENT '预计结束时间',
    `actual_end_at`     DATETIME            DEFAULT NULL COMMENT '实际结束时间',
    `player_count`      INT                 NOT NULL    COMMENT '玩家人数',
    `room_name`         VARCHAR(50)         DEFAULT NULL COMMENT '房间名称',
    `room_key`          VARCHAR(50)         GENERATED ALWAYS AS (NULLIF(LOWER(TRIM(`room_name`)), '')) STORED COMMENT '规范化房间键',
    `script_name_snapshot` VARCHAR(100)     NOT NULL    COMMENT '剧本名称快照',
    `night_rule_snapshot`  JSON            NOT NULL    COMMENT '修仙规则快照（三档时段与金额）',
    `is_night_shift`    TINYINT             NOT NULL    DEFAULT 0 COMMENT '是否命中修仙时段: 0否 1是',
    `night_tier`        TINYINT             DEFAULT NULL COMMENT '命中档位 1/2/3',
    `night_pool_cents`  INT                 NOT NULL    DEFAULT 0 COMMENT '命中档位补贴总池（分）',
    `night_recipient_count` INT             NOT NULL    DEFAULT 0 COMMENT '参与平分人数',
    `night_extra`       INT                 NOT NULL    DEFAULT 0 COMMENT '实际可发补贴总额（分）',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1草稿 2已发布 3执行中 4已完成 5已取消',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `row_version`       INT                 NOT NULL    DEFAULT 0 COMMENT '乐观锁版本号',
    `created_by`        BIGINT UNSIGNED     NOT NULL    COMMENT '创建人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`schedule_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_script_id` (`script_id`),
    KEY `idx_schedule_date` (`schedule_date`),
    KEY `idx_status` (`status`),
    KEY `idx_store_date` (`store_id`, `schedule_date`),
    KEY `ix_schedule_room` (`store_id`, `room_key`, `deleted`, `starts_at`, `ends_at`),
    KEY `ix_schedule_pay` (`store_id`, `deleted`, `schedule_date`, `status`, `ends_at`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_schedule_time` CHECK (`ends_at` > `starts_at`
        AND (`actual_end_at` IS NULL OR `actual_end_at` > `starts_at`)),
    CONSTRAINT `ck_schedule_pool` CHECK (`night_pool_cents` >= 0 AND `night_recipient_count` >= 0
        AND `night_extra` >= 0 AND `night_extra` <= `night_pool_cents`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='排班计划表';

-- ============================================================
-- 16.1 排班角色分配表
-- ============================================================
CREATE TABLE `schedule_character_assignment` (
    `assignment_id`     BIGINT UNSIGNED     NOT NULL    COMMENT '分配ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `schedule_id`       BIGINT UNSIGNED     NOT NULL    COMMENT '排班ID',
    `script_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '剧本ID',
    `character_id`      BIGINT UNSIGNED     NOT NULL    COMMENT '角色ID',
    `dm_id`             BIGINT UNSIGNED     NOT NULL    COMMENT 'DM ID',
    `character_name_snapshot` VARCHAR(100)  NOT NULL    COMMENT '角色名快照',
    `role_type_snapshot` TINYINT            NOT NULL    COMMENT '角色类型快照 1主角 2配角 3客串',
    `pay_cents_snapshot` INT                NOT NULL    COMMENT '角色每场工资快照（分）',
    `night_eligible_snapshot` TINYINT       NOT NULL    DEFAULT 0 COMMENT '参与修仙补贴快照',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP,
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    `active_character_id` BIGINT UNSIGNED   GENERATED ALWAYS AS (IF(`deleted` = 0, `character_id`, NULL)) STORED,
    PRIMARY KEY (`assignment_id`),
    UNIQUE KEY `uk_assignment_character` (`schedule_id`, `active_character_id`),
    KEY `ix_assignment_dm` (`store_id`, `dm_id`, `deleted`, `role_type_snapshot`, `schedule_id`),
    KEY `ix_assignment_by_schedule` (`store_id`, `schedule_id`, `deleted`, `dm_id`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_assignment` CHECK (`pay_cents_snapshot` >= 0 AND `role_type_snapshot` IN (1, 2, 3)
        AND `night_eligible_snapshot` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='排班角色分配表';

-- ============================================================
-- 16.2 排班实际结束时间核对日志表
-- ============================================================
CREATE TABLE `schedule_end_log` (
    `log_id`                BIGINT UNSIGNED NOT NULL    COMMENT '日志ID',
    `store_id`              BIGINT UNSIGNED NOT NULL    COMMENT '门店ID',
    `schedule_id`           BIGINT UNSIGNED NOT NULL    COMMENT '排班ID',
    `operator_id`           BIGINT UNSIGNED NOT NULL    COMMENT '操作人ID',
    `old_actual_end`        DATETIME        DEFAULT NULL COMMENT '原实际结束时间',
    `new_actual_end`        DATETIME        DEFAULT NULL COMMENT '新实际结束时间',
    `old_extra`             INT             NOT NULL    DEFAULT 0 COMMENT '原补贴总额（分）',
    `new_extra`             INT             NOT NULL    DEFAULT 0 COMMENT '新补贴总额（分）',
    `reason`                VARCHAR(255)    NOT NULL    COMMENT '核对原因',
    `created_at`            DATETIME        NOT NULL    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`log_id`),
    KEY `ix_end_log` (`store_id`, `schedule_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='排班实际结束时间核对日志表';

-- ============================================================
-- 17. 班次表
-- ============================================================
CREATE TABLE `shift` (
    `shift_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '班次ID',
    `dm_id`             BIGINT UNSIGNED     NOT NULL    COMMENT 'DM ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `shift_date`        DATE                NOT NULL    COMMENT '班次日期',
    `shift_type`        TINYINT             NOT NULL    COMMENT '班次类型: 1全天 2上午 3下午 4晚班 5修仙班',
    `start_time`        TIME                NOT NULL    COMMENT '上班时间',
    `end_time`          TIME                NOT NULL    COMMENT '下班时间',
    `actual_start`      TIME                DEFAULT NULL COMMENT '实际签到时间',
    `actual_end`        TIME                DEFAULT NULL COMMENT '实际签退时间',
    `status`            TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1正常 2迟到 3早退 4缺勤 5请假',
    `base_pay`          INT                 NOT NULL    DEFAULT 0 COMMENT '当日底薪（分）',
    `remark`            VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`shift_id`),
    UNIQUE KEY `uk_dm_date` (`dm_id`, `shift_date`),
    KEY `idx_dm_id` (`dm_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_shift_date` (`shift_date`),
    KEY `idx_status` (`status`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班次表';

-- ============================================================
-- 18. 工资单表
-- ============================================================
CREATE TABLE `payslip` (
    `payslip_id`            BIGINT UNSIGNED     NOT NULL    COMMENT '工资单ID',
    `dm_id`                 BIGINT UNSIGNED     NOT NULL    COMMENT 'DM ID',
    `store_id`              BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `year_month`            VARCHAR(7)          NOT NULL    COMMENT '工资月份，格式 YYYY-MM',
    `work_days`             INT                 NOT NULL    DEFAULT 0 COMMENT '出勤天数',
    `session_count`         INT                 NOT NULL    DEFAULT 0 COMMENT '出场场次数',
    `night_shift_count`     INT                 NOT NULL    DEFAULT 0 COMMENT '获得正补贴的修仙场次数',
    `total_base_pay`        BIGINT              NOT NULL    DEFAULT 0 COMMENT '阶梯底薪（分）',
    `total_role_pay`        BIGINT              NOT NULL    DEFAULT 0 COMMENT '角色工资合计（分）',
    `total_night_extra`     BIGINT              NOT NULL    DEFAULT 0 COMMENT '修仙补贴分成合计（分）',
    `total_seniority_bonus` BIGINT              NOT NULL    DEFAULT 0 COMMENT '工龄奖金（分）',
    `total_adjustment`      BIGINT              NOT NULL    DEFAULT 0 COMMENT '手动调整合计（分）',
    `total_amount`          BIGINT              NOT NULL    DEFAULT 0 COMMENT '应发总金额（分）',
    `status`                TINYINT             NOT NULL    DEFAULT 1 COMMENT '状态: 1草稿 2已确认 3已发放',
    `calculated_at`         DATETIME            DEFAULT NULL COMMENT '最近一次计算截止时间',
    `row_version`           INT                 NOT NULL    DEFAULT 0 COMMENT '乐观锁版本号',
    `confirmed_by`          BIGINT UNSIGNED     DEFAULT NULL COMMENT '确认人ID',
    `confirmed_at`          DATETIME            DEFAULT NULL COMMENT '确认时间',
    `paid_at`               DATETIME            DEFAULT NULL COMMENT '发放时间',
    `remark`                VARCHAR(255)        DEFAULT NULL COMMENT '备注',
    `created_at`            DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`            DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`               TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`payslip_id`),
    UNIQUE KEY `uk_dm_month` (`dm_id`, `year_month`),
    KEY `ix_payslip_month` (`store_id`, `year_month`, `status`, `deleted`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工资单表';

-- ============================================================
-- 19. 工资单明细表
-- ============================================================
CREATE TABLE `payslip_detail` (
    `detail_id`         BIGINT UNSIGNED     NOT NULL    COMMENT '明细ID',
    `payslip_id`        BIGINT UNSIGNED     NOT NULL    COMMENT '工资单ID',
    `schedule_id`       BIGINT UNSIGNED     DEFAULT NULL COMMENT '关联排班ID',
    `detail_type`       TINYINT             NOT NULL    COMMENT '明细类型: 1阶梯底薪 5修仙补贴 6工龄奖 8角色工资',
    `amount`            INT                 NOT NULL    DEFAULT 0 COMMENT '金额（分）',
    `assignment_id`     BIGINT UNSIGNED     DEFAULT NULL COMMENT '角色分配ID',
    `script_id`         BIGINT UNSIGNED     DEFAULT NULL COMMENT '剧本ID快照',
    `character_id`      BIGINT UNSIGNED     DEFAULT NULL COMMENT '角色ID快照',
    `character_name_snapshot` VARCHAR(100)  DEFAULT NULL COMMENT '角色名称快照',
    `role_type_snapshot` TINYINT            DEFAULT NULL COMMENT '角色类型快照',
    `script_name_snapshot` VARCHAR(100)    DEFAULT NULL COMMENT '剧本名称快照',
    `starts_at_snapshot` DATETIME           DEFAULT NULL COMMENT '开场时间快照',
    `ends_at_snapshot`  DATETIME            DEFAULT NULL COMMENT '预计结束时间快照',
    `actual_end_at_snapshot` DATETIME       DEFAULT NULL COMMENT '实际结束时间快照',
    `room_name_snapshot` VARCHAR(50)        DEFAULT NULL COMMENT '房间快照',
    `night_tier_snapshot` TINYINT           DEFAULT NULL COMMENT '修仙档位快照',
    `night_pool_snapshot` INT               DEFAULT NULL COMMENT '补贴总池快照（分）',
    `recipient_count_snapshot` INT          DEFAULT NULL COMMENT '平分人数快照',
    `description`       VARCHAR(255)        DEFAULT NULL COMMENT '说明',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    `active_assignment_id` BIGINT UNSIGNED  GENERATED ALWAYS AS
        (IF(`deleted` = 0 AND `detail_type` = 8, `assignment_id`, NULL)) STORED,
    `active_night_schedule` BIGINT UNSIGNED GENERATED ALWAYS AS
        (IF(`deleted` = 0 AND `detail_type` = 5, `schedule_id`, NULL)) STORED,
    PRIMARY KEY (`detail_id`),
    UNIQUE KEY `uk_detail_role_line` (`active_assignment_id`),
    UNIQUE KEY `uk_detail_night_line` (`payslip_id`, `active_night_schedule`),
    KEY `idx_payslip_id` (`payslip_id`),
    KEY `idx_schedule_id` (`schedule_id`),
    KEY `idx_detail_type` (`detail_type`),
    KEY `idx_deleted` (`deleted`),
    CONSTRAINT `ck_payslip_detail` CHECK (`detail_type` IN (1, 5, 6, 8)
        AND (`detail_type` <> 8 OR (`assignment_id` IS NOT NULL AND `character_id` IS NOT NULL AND `schedule_id` IS NOT NULL))
        AND (`detail_type` <> 5 OR `schedule_id` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工资单明细表';

-- ============================================================
-- 20. 工资单手动调整表
-- ============================================================
CREATE TABLE `payslip_adjustment` (
    `adjustment_id`     BIGINT UNSIGNED     NOT NULL    COMMENT '调整ID',
    `payslip_id`        BIGINT UNSIGNED     NOT NULL    COMMENT '工资单ID',
    `amount`            INT                 NOT NULL    COMMENT '调整金额（分，正为加，负为减）',
    `reason`            VARCHAR(255)        NOT NULL    COMMENT '调整原因',
    `approved_by`       BIGINT UNSIGNED     NOT NULL    COMMENT '操作人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`adjustment_id`),
    KEY `idx_payslip_id` (`payslip_id`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工资单手动调整表';

-- ============================================================
-- 21. 支出记录表
-- ============================================================
CREATE TABLE `expense` (
    `expense_id`        BIGINT UNSIGNED     NOT NULL    COMMENT '支出ID',
    `store_id`          BIGINT UNSIGNED     NOT NULL    COMMENT '门店ID',
    `expense_type`      TINYINT             NOT NULL    COMMENT '支出类型: 1房租 2水电 3工资 4剧本采购 5物料 6维修 7团建 8其他',
    `amount`            INT                 NOT NULL    COMMENT '金额（分）',
    `expense_date`      DATE                NOT NULL    COMMENT '支出日期',
    `description`       VARCHAR(255)        DEFAULT NULL COMMENT '说明',
    `payee`             VARCHAR(100)        DEFAULT NULL COMMENT '收款方',
    `created_by`        BIGINT UNSIGNED     NOT NULL    COMMENT '创建人ID',
    `created_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME            NOT NULL    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`           TINYINT             NOT NULL    DEFAULT 0 COMMENT '软删除',
    PRIMARY KEY (`expense_id`),
    KEY `idx_store_id` (`store_id`),
    KEY `idx_expense_type` (`expense_type`),
    KEY `idx_expense_date` (`expense_date`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='支出记录表';

-- ============================================================
-- 初始数据
-- ============================================================

-- 会员等级默认配置
INSERT INTO `member_level_config` (`config_id`, `store_id`, `level`, `level_name`, `min_spent`, `discount_rate`, `icon_url`, `description`, `created_at`, `updated_at`, `deleted`)
VALUES
    (1, 0, 1, '普通会员', 0, 10000, NULL, '注册即为普通会员，无折扣', NOW(), NOW(), 0),
    (2, 0, 2, '白银会员', 50000, 9800, NULL, '累计消费满500元，享98折', NOW(), NOW(), 0),
    (3, 0, 3, '黄金会员', 200000, 9500, NULL, '累计消费满2000元，享95折', NOW(), NOW(), 0),
    (4, 0, 4, '钻石会员', 500000, 9000, NULL, '累计消费满5000元，享9折', NOW(), NOW(), 0);

-- 默认门店
INSERT INTO `store` (`store_id`, `store_name`, `address`, `contact_phone`, `business_hours`, `status`, `created_at`, `updated_at`, `deleted`)
VALUES (1, '默认门店', NULL, NULL, '11:00-06:00', 1, NOW(), NOW(), 0);
