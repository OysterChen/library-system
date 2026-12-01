package com.chenshenghao.library.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 签发与解析测试。
 * JwtUtil 不依赖 Spring 容器，直接 new 出来就能测。
 */
class JwtUtilTest {

    private static final String SECRET = "library-system-jwt-secret-key-2026-for-unit-test-only";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 1);

    private LoginUser sample() {
        return new LoginUser(2L, "R2024001", "张三", Role.READER, 1L);
    }

    @Test
    @DisplayName("签发后能原样解析出身份信息")
    void createAndParse() {
        String token = jwtUtil.createToken(sample());
        assertNotNull(token);

        LoginUser parsed = jwtUtil.parse(token);

        assertEquals(2L, parsed.getUserId());
        assertEquals("R2024001", parsed.getUsername());
        assertEquals("张三", parsed.getName());
        assertEquals(Role.READER, parsed.getRole());
        assertEquals(1L, parsed.getReaderId());
    }

    @Test
    @DisplayName("管理员 token 的 readerId 为空，且 isAdmin 判定正确")
    void adminToken() {
        LoginUser parsed = jwtUtil.parse(
                jwtUtil.createToken(new LoginUser(1L, "admin", "系统管理员", Role.ADMIN, null)));

        assertTrue(parsed.isAdmin());
        assertFalse(parsed.isReader());
        assertNull(parsed.getReaderId());
    }

    @Test
    @DisplayName("token 被篡改时解析失败，抛 401")
    void tamperedTokenRejected() {
        String token = jwtUtil.createToken(sample());
        // 改掉签名最后一位，模拟别人伪造 token
        String tampered = token.substring(0, token.length() - 1) + (token.endsWith("A") ? "B" : "A");

        BusinessException ex = assertThrows(BusinessException.class, () -> jwtUtil.parse(tampered));

        assertEquals(401, ex.getCode());
    }

    @Test
    @DisplayName("用别的密钥签的 token 解析失败")
    void wrongSecretRejected() {
        JwtUtil other = new JwtUtil("another-secret-key-at-least-32-bytes-long-000000", 1);
        String foreign = other.createToken(sample());

        assertThrows(BusinessException.class, () -> jwtUtil.parse(foreign));
    }

    @Test
    @DisplayName("格式非法的字符串直接被拒绝")
    void garbageRejected() {
        assertThrows(BusinessException.class, () -> jwtUtil.parse("not-a-jwt"));
    }
}
