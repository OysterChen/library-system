package com.chenshenghao.library.common;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 从 JWT 解析出来的当前登录用户。
 * 只带业务需要的字段，不放密码等敏感信息。
 */
@Data
@AllArgsConstructor
public class LoginUser {

    private Long userId;
    private String username;
    private String name;
    private String role;
    /** 读者角色才有值 */
    private Long readerId;

    public boolean isAdmin() {
        return Role.ADMIN.equals(role);
    }

    public boolean isReader() {
        return Role.READER.equals(role);
    }
}
