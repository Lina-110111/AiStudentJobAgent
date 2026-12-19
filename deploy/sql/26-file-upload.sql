USE ai_student_job_agent;

SET @db := DATABASE();

-- =============================================================
-- 26 文件安全（成员2）：分片上传 / 秒传 / 去重所需元信息表
-- 说明：
--   1. 只新增本模块自用的 file_record 表，不改动任何公共表结构；
--   2. 分片会话与分片文件保存在磁盘（uploads/file/.chunks），不落库；
--   3. 不添加物理外键，引用关系由业务代码保证。
-- 可重复执行：表 / 索引已存在时自动跳过。
-- =============================================================

CREATE TABLE IF NOT EXISTS file_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    file_hash     CHAR(64)     NOT NULL COMMENT '文件内容 SHA-256（小写十六进制）',
    file_name     VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_size     BIGINT       NOT NULL COMMENT '文件字节数',
    content_type  VARCHAR(150) NULL COMMENT 'MIME 类型',
    extension     VARCHAR(20)  NULL COMMENT '扩展名（小写，不含点）',
    storage_path  VARCHAR(300) NOT NULL COMMENT '相对存储路径 records，如 ab/abcd...pdf',
    ref_count     INT          NOT NULL DEFAULT 1 COMMENT '引用次数，秒传/去重每次命中 +1',
    uploader_id   BIGINT       NULL COMMENT '首次上传者 user.id',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_file_hash (file_hash),
    KEY idx_file_uploader (uploader_id, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT = '文件元信息表（内容 hash 去重/秒传）';

-- 校验结果
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'file_record'
ORDER BY ORDINAL_POSITION;

SELECT INDEX_NAME, SEQ_IN_INDEX, COLUMN_NAME, NON_UNIQUE
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'file_record'
ORDER BY INDEX_NAME, SEQ_IN_INDEX;
