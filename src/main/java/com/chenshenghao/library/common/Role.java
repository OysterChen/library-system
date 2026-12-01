package com.chenshenghao.library.common;

/**
 * 角色常量。
 *
 * 用常量而不是枚举：JWT 里存的是字符串，直接比较更省事；
 * 枚举在跨层传递（拦截器 / 注解 / 前端）时反而要来回转换。
 */
public final class Role {

    public static final String ADMIN = "ADMIN";
    public static final String READER = "READER";

    private Role() {
    }
}
