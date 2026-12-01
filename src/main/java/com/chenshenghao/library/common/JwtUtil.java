package com.chenshenghao.library.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与解析。
 *
 * 用的是 HS256（对称签名）：密钥只存在服务端，
 * 签名保证 token 内容不被篡改，但内容本身是 Base64 明文——所以里面绝不放密码。
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expire-hours:168}") long expireHours) {
        // HS256 要求密钥至少 256 位（32 字节），太短会直接抛异常
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireHours * 60 * 60 * 1000;
    }

    public String createToken(LoginUser user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getUserId())
                .claim("name", user.getName())
                .claim("role", user.getRole())
                .claim("readerId", user.getReaderId())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                // 显式指定 HS256：不写的话 jjwt 会按密钥长度自动选算法，
                // 密钥 48 字节以上就变成 HS384，header 里的 alg 也跟着变
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * 解析并校验 token（签名不对、过期、格式错都会抛 JwtException）。
     */
    public LoginUser parse(String token) {
        try {
            Claims c = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();

            Number uid = c.get("uid", Number.class);
            Number readerId = c.get("readerId", Number.class);
            return new LoginUser(
                    uid == null ? null : uid.longValue(),
                    c.getSubject(),
                    c.get("name", String.class),
                    c.get("role", String.class),
                    readerId == null ? null : readerId.longValue());
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(401, "登录已过期，请重新登录");
        }
    }

    public long getExpireSeconds() {
        return expireMillis / 1000;
    }
}
