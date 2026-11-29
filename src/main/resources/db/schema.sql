-- =====================================================================
--  班级学生成绩管理系统 —— 建表脚本（MySQL 8 基线）
--  说明：应用启动时若检测到 t_student 表不存在，会自动执行本脚本；
--       也可以手工执行：mysql -uroot -p grade_db < schema.sql
-- =====================================================================

-- 用户表：教师与学生共用，role 区分身份，student_id 关联学生档案
CREATE TABLE IF NOT EXISTS t_user (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    username     VARCHAR(40) NOT NULL COMMENT '登录账号（学生=学号）',
    password     VARCHAR(80) NOT NULL COMMENT 'SHA-256 摘要',
    role         VARCHAR(20) NOT NULL COMMENT 'TEACHER / STUDENT',
    student_id   BIGINT      NULL COMMENT '学生账号关联的学生 id',
    display_name VARCHAR(40) NOT NULL COMMENT '显示名称',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '登录用户';

-- 学生表
CREATE TABLE IF NOT EXISTS t_student (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    sno        VARCHAR(20) NOT NULL COMMENT '学号',
    sname      VARCHAR(30) NOT NULL COMMENT '姓名',
    gender     VARCHAR(4)  NOT NULL COMMENT '性别',
    class_name VARCHAR(40) NOT NULL COMMENT '班级',
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_sno (sno),
    KEY idx_student_class (class_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '学生档案';

-- 课程表
CREATE TABLE IF NOT EXISTS t_course (
    id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    cname  VARCHAR(40)  NOT NULL COMMENT '课程名称',
    credit DECIMAL(3,1) NOT NULL COMMENT '学分',
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_cname (cname)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '课程';

-- 成绩表：一个学生 + 一门课程 只有一条记录
CREATE TABLE IF NOT EXISTS t_score (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id  BIGINT       NOT NULL COMMENT '学生 id',
    course_id   BIGINT       NOT NULL COMMENT '课程 id',
    score       DECIMAL(5,2) NOT NULL COMMENT '成绩 0~100',
    update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_score_student_course (student_id, course_id),
    KEY idx_score_course (course_id),
    CONSTRAINT fk_score_student FOREIGN KEY (student_id) REFERENCES t_student (id) ON DELETE CASCADE,
    CONSTRAINT fk_score_course FOREIGN KEY (course_id) REFERENCES t_course (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '成绩';

-- 成绩变更审计表：落实业务规则「成绩修改必须记录修改人」
CREATE TABLE IF NOT EXISTS t_score_audit (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id    BIGINT       NOT NULL COMMENT '学生 id',
    course_id     BIGINT       NOT NULL COMMENT '课程 id',
    action        VARCHAR(10)  NOT NULL COMMENT 'CREATE / UPDATE / DELETE',
    old_score     DECIMAL(5,2) NULL COMMENT '修改前成绩（新增时为 NULL）',
    new_score     DECIMAL(5,2) NULL COMMENT '修改后成绩（删除时为 NULL）',
    operator_id   BIGINT       NULL COMMENT '操作人用户 id',
    operator_name VARCHAR(40)  NOT NULL COMMENT '操作人姓名',
    operate_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_audit_time (operate_time),
    KEY idx_audit_student (student_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '成绩变更审计日志';
