package com.chenshenghao.library.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色限制，标在方法或整个 Controller 上。
 *
 * 不标注 = 任何已登录用户都能访问。
 * 由 AuthInterceptor 统一校验，避免每个方法里写 if (isAdmin())。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /** 允许访问的角色，满足其一即可 */
    String[] value();
}
