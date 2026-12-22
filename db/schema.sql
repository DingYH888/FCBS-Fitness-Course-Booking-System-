-- =====================================================================
-- 健身课程预约管理系统 —— 数据库结构脚本 schema.sql
-- 数据库：fitness_booking
-- 字符集：utf8mb4 / utf8mb4_general_ci    引擎：InnoDB
-- 说明：
--   1) 本脚本只含 DDL，初始化数据见 data.sql
--   2) 所有外键均为 ON DELETE RESTRICT，禁止级联删除，业务数据只做软状态变更
--   3) 不落库任何“已完成”状态，预约状态由 course.start_time / end_time 动态推导
-- =====================================================================

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS fitness_booking
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;
USE fitness_booking;

-- 按外键依赖倒序清理，保证脚本可重复执行
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS reservation;
DROP TABLE IF EXISTS course;
DROP TABLE IF EXISTS coach;
DROP TABLE IF EXISTS sys_user;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 1. sys_user 用户表（管理员与学员共用）
-- ---------------------------------------------------------------------
CREATE TABLE sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID，主键',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录用户名，全局唯一',
    password    VARCHAR(100) NOT NULL                COMMENT 'BCrypt 密码密文（60 位，预留至 100 位）',
    real_name   VARCHAR(50)           DEFAULT NULL   COMMENT '真实姓名',
    phone       VARCHAR(20)           DEFAULT NULL   COMMENT '手机号，全局唯一（允许 NULL）',
    role        VARCHAR(20)  NOT NULL DEFAULT 'STUDENT' COMMENT '角色：ADMIN-管理员，STUDENT-学员',
    status      TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1-启用，0-禁用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    UNIQUE KEY uk_phone (phone),
    CONSTRAINT chk_user_role   CHECK (role IN ('ADMIN', 'STUDENT')),
    CONSTRAINT chk_user_status CHECK (status IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT = '用户表：管理员与学员共用';

-- ---------------------------------------------------------------------
-- 2. coach 教练表
-- ---------------------------------------------------------------------
CREATE TABLE coach (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '教练ID，主键',
    name        VARCHAR(50)  NOT NULL                COMMENT '教练姓名',
    gender      TINYINT      NOT NULL DEFAULT 1      COMMENT '性别：1-男，2-女',
    title       VARCHAR(50)           DEFAULT NULL   COMMENT '职称或专长，如“高级瑜伽教练”',
    phone       VARCHAR(20)           DEFAULT NULL   COMMENT '联系电话',
    intro       TEXT                                 COMMENT '教练简介',
    avatar      VARCHAR(255)          DEFAULT NULL   COMMENT '头像相对路径，如 /uploads/coach/wang.jpg',
    status      TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1-在职，0-离职（软启停，不物理删除）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT chk_coach_gender CHECK (gender IN (1, 2)),
    CONSTRAINT chk_coach_status CHECK (status IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT = '教练表';

-- ---------------------------------------------------------------------
-- 3. course 课程表
-- ---------------------------------------------------------------------
CREATE TABLE course (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '课程ID，主键',
    name         VARCHAR(100) NOT NULL                COMMENT '课程名称',
    coach_id     BIGINT       NOT NULL                COMMENT '授课教练ID，外键 → coach.id',
    start_time   DATETIME     NOT NULL                COMMENT '上课开始时间',
    end_time     DATETIME     NOT NULL                COMMENT '上课结束时间，必须晚于开始时间',
    capacity     INT          NOT NULL                COMMENT '课程总容量，必须大于 0',
    booked_count INT          NOT NULL DEFAULT 0      COMMENT '已预约人数（冗余计数，由预约/取消事务原子维护，需与预约表核对 NFR-03）',
    intro        TEXT                                 COMMENT '课程介绍',
    image        VARCHAR(255)          DEFAULT NULL   COMMENT '课程配图相对路径，如 /upload/course/course_01.jpg',
    status       TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1-已上架，0-已下架',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_coach_id (coach_id),
    KEY idx_start_time (start_time),
    KEY idx_status (status),
    KEY idx_status_start (status, start_time),
    CONSTRAINT fk_course_coach FOREIGN KEY (coach_id) REFERENCES coach (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_course_time     CHECK (end_time > start_time),
    CONSTRAINT chk_course_capacity CHECK (capacity > 0),
    CONSTRAINT chk_course_booked   CHECK (booked_count >= 0 AND booked_count <= capacity),
    CONSTRAINT chk_course_status   CHECK (status IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT = '课程表';

-- ---------------------------------------------------------------------
-- 4. reservation 预约记录表（不存状态字段，状态全部动态推导）
--    active_course_id = course_id  → 有效预约
--    active_course_id = NULL      → 已取消（cancel_time 有值），记录保留为历史
-- ---------------------------------------------------------------------
CREATE TABLE reservation (
    id               BIGINT   NOT NULL AUTO_INCREMENT COMMENT '预约记录ID，主键',
    user_id          BIGINT   NOT NULL                COMMENT '预约学员ID，外键 → sys_user.id',
    course_id        BIGINT   NOT NULL                COMMENT '被预约课程ID，外键 → course.id',
    active_course_id BIGINT            DEFAULT NULL   COMMENT '有效预约标记：有效时等于 course_id，取消后置 NULL（利用唯一索引对 NULL 不判重实现“取消后可反复预约并保留历史”）',
    reserve_time     DATETIME NOT NULL                COMMENT '预约时刻（服务器时间）',
    cancel_time      DATETIME          DEFAULT NULL   COMMENT '取消时刻，未取消为 NULL',
    create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_active_course (user_id, active_course_id),
    KEY idx_user_active (user_id, active_course_id),
    KEY idx_course_id (course_id),
    CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reservation_course FOREIGN KEY (course_id) REFERENCES course (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_reservation_active CHECK (active_course_id IS NULL OR active_course_id = course_id),
    CONSTRAINT chk_reservation_cancel CHECK (
        (active_course_id IS NULL AND cancel_time IS NOT NULL)
        OR (active_course_id IS NOT NULL AND cancel_time IS NULL)
    )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT = '预约记录表（状态动态推导，不落库）';
