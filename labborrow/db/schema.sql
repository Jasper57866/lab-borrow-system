-- ============================================================
--  LabBorrow 数据库结构
--  用法：mysql -u root -p < db/schema.sql
--  说明：可重复执行（全部使用 IF NOT EXISTS，不会删除已有数据）
-- ============================================================

CREATE DATABASE IF NOT EXISTS `lab_borrow`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE `lab_borrow`;

-- 设备表
CREATE TABLE IF NOT EXISTS `equipment` (
  `id`             bigint       NOT NULL AUTO_INCREMENT,
  `name`           varchar(64)  NOT NULL,
  `model`          varchar(64)  NOT NULL,
  `category`       varchar(32)  DEFAULT NULL,
  `status`         varchar(32)  NOT NULL DEFAULT 'AVAILABLE' COMMENT 'AVAILABLE/MAINTENANCE/SCRAPPED',
  `total_quantity` int          NOT NULL,
  `remark`         varchar(255) DEFAULT NULL,
  `created_at`     datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`     datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name_model` (`name`, `model`),
  KEY `idx_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 借用申请表
CREATE TABLE IF NOT EXISTS `borrow_request` (
  `id`              bigint       NOT NULL AUTO_INCREMENT,
  `equipment_id`    bigint       NOT NULL,
  `equipment_name`  varchar(64)  NOT NULL,
  `equipment_model` varchar(64)  NOT NULL,
  `user_id`         bigint       NOT NULL,
  `username`        varchar(32)  NOT NULL,
  `quantity`        int          NOT NULL,
  `start_time`      datetime     NOT NULL,
  `end_time`        datetime     NOT NULL,
  `purpose`         varchar(200) NOT NULL,
  `state`           varchar(32)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/BORROWED/RETURNED/REJECTED/CANCELLED',
  `reviewer_id`     bigint       DEFAULT NULL,
  `reviewer_name`   varchar(32)  DEFAULT NULL,
  `review_time`     datetime     DEFAULT NULL,
  `reject_reason`   varchar(200) DEFAULT NULL,
  `pickup_time`     datetime     DEFAULT NULL,
  `return_time`     datetime     DEFAULT NULL,
  `created_at`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_equipment_id` (`equipment_id`),
  KEY `idx_state` (`state`),
  KEY `idx_start_end` (`start_time`, `end_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 用户表（当前登录用的是代码里的演示账号，这张表预留给后续接入真实用户）
CREATE TABLE IF NOT EXISTS `user` (
  `id`         bigint      NOT NULL AUTO_INCREMENT,
  `username`   varchar(32) NOT NULL,
  `password`   varchar(64) NOT NULL,
  `role`       varchar(32) NOT NULL DEFAULT 'STUDENT',
  `created_at` datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
