package com.chenshenghao.library.common;

/**
 * 当前请求的登录用户。
 *
 * 用 ThreadLocal 存放：一个请求由一个 Tomcat 线程处理，
 * 请求进来时拦截器写入，处理完必须 clear()，否则线程被复用时会串号。
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * 取当前用户，未登录直接抛 401。
     * 正常流程下拦截器已经挡掉未登录请求，这里是兜底。
     */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        return user;
    }

    public static boolean isAdmin() {
        LoginUser u = HOLDER.get();
        return u != null && u.isAdmin();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
