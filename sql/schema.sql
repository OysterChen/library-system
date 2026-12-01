-- ============================================================
-- 图书管理系统 建表脚本（MySQL 8）
-- 用法：mysql -u root -p < schema.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS library
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_general_ci;

USE library;

-- ------------------------------------------------------------
-- 1. 图书表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS book
(
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    isbn            VARCHAR(20)  NOT NULL COMMENT 'ISBN',
    title           VARCHAR(100) NOT NULL COMMENT '书名',
    author          VARCHAR(50)  DEFAULT NULL COMMENT '作者',
    publisher       VARCHAR(100) DEFAULT NULL COMMENT '出版社',
    category        VARCHAR(50)  DEFAULT NULL COMMENT '分类',
    total_stock     INT          NOT NULL DEFAULT 0 COMMENT '馆藏总量',
    available_stock INT          NOT NULL DEFAULT 0 COMMENT '可借数量',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除 0正常 1删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_isbn (isbn),
    KEY idx_title (title),
    KEY idx_category (category)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='图书';

-- ------------------------------------------------------------
-- 2. 读者表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS reader
(
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    reader_no   VARCHAR(20) NOT NULL COMMENT '读者证号',
    name        VARCHAR(50) NOT NULL COMMENT '姓名',
    phone       VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    email       VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态 1正常 0禁用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reader_no (reader_no)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='读者';

-- ------------------------------------------------------------
-- 3. 借阅记录表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS borrow_record
(
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    book_id     BIGINT   NOT NULL COMMENT '图书ID',
    reader_id   BIGINT   NOT NULL COMMENT '读者ID',
    borrow_time DATETIME NOT NULL COMMENT '借出时间',
    due_time    DATETIME NOT NULL COMMENT '应还时间',
    return_time DATETIME DEFAULT NULL COMMENT '实际归还时间',
    status      TINYINT  NOT NULL DEFAULT 0 COMMENT '0借阅中 1已归还',
    renew_count TINYINT  NOT NULL DEFAULT 0 COMMENT '已续借次数',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_book_id (book_id),
    KEY idx_reader_id (reader_id),
    KEY idx_status (status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='借阅记录';


-- ------------------------------------------------------------
-- 4. 系统账号表（管理员与读者共用，用 role 区分）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_user
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '登录账号：管理员 admin，读者用读者证号',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
    role        VARCHAR(20)  NOT NULL COMMENT 'ADMIN 管理员 / READER 读者',
    reader_id   BIGINT       DEFAULT NULL COMMENT '读者角色关联 reader.id',
    name        VARCHAR(50)  DEFAULT NULL COMMENT '显示名',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_reader_id (reader_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='系统账号';

-- ------------------------------------------------------------
-- 初始数据
-- ------------------------------------------------------------
INSERT INTO book (isbn, title, author, publisher, category, total_stock, available_stock)
VALUES ('9787111213826', 'Java 编程思想', 'Bruce Eckel', '机械工业出版社', '计算机', 5, 5),
       ('9787115546081', '深入理解 Java 虚拟机', '周志明', '机械工业出版社', '计算机', 3, 3),
       ('9787111544937', 'Java 并发编程实战', 'Brian Goetz', '机械工业出版社', '计算机', 2, 2),
       ('9787020002207', '红楼梦', '曹雪芹', '人民文学出版社', '文学', 8, 8),
       ('9787506365437', '活着', '余华', '作家出版社', '文学', 6, 6),
       ('9787101003048', '史记', '司马迁', '中华书局', '历史', 4, 4)
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO reader (reader_no, name, phone, email, status)
VALUES ('R2024001', '张三', '13800000001', 'zhangsan@example.com', 1),
       ('R2024002', '李四', '13800000002', 'lisi@example.com', 1),
       ('R2024003', '王五', '13800000003', 'wangwu@example.com', 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 系统账号：密码统一 123456（BCrypt 密文）
-- 生成方式：new BCryptPasswordEncoder().encode("123456")
INSERT INTO sys_user (username, password, role, reader_id, name) VALUES
('admin',    '$2a$10$IA6ccrLdroqcGGuSlg87Ket.d.xqOd8253MI2yukSdNlbMh/stuR.', 'ADMIN',  NULL, '系统管理员'),
('R2024001', '$2a$10$IA6ccrLdroqcGGuSlg87Ket.d.xqOd8253MI2yukSdNlbMh/stuR.', 'READER', 1,    '张三'),
('R2024002', '$2a$10$IA6ccrLdroqcGGuSlg87Ket.d.xqOd8253MI2yukSdNlbMh/stuR.', 'READER', 2,    '李四'),
('R2024003', '$2a$10$IA6ccrLdroqcGGuSlg87Ket.d.xqOd8253MI2yukSdNlbMh/stuR.', 'READER', 3,    '王五');
