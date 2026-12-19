package com.campus.jobagent.common.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 全局操作日志注解（成员2：文件安全与日志）。
 *
 * <p>标在 Controller 方法上即可自动记录“谁、什么时候、对什么、做了什么、结果如何、耗时多少、来源 IP”，
 * 底层落库到已有的 auth_operation_log 表（复用 auth 模块表结构与敏感字段脱敏逻辑，不新增表）。
 *
 * <pre>
 * &#64;OperationLog(module = "resume", action = "UPLOAD_RESUME", targetType = "resume")
 * </pre>
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {

    /** 业务模块，如 resume / job / internship / interview / policy / file。 */
    String module();

    /** 操作类型，大写蛇形，如 UPLOAD_RESUME、DELETE_RESUME、MERGE_FILE_CHUNK。 */
    String action();

    /** 目标对象类型，留空时取 module。 */
    String targetType() default "";

    /** 是否记录入参（默认记录；文件流、请求对象等不可序列化参数会自动跳过）。 */
    boolean recordArgs() default true;

    /** 操作说明，写进日志 detail 便于人工排查。 */
    String description() default "";
}
