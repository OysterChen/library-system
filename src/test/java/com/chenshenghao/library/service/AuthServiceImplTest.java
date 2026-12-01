package com.chenshenghao.library.service;

import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.JwtUtil;
import com.chenshenghao.library.common.Role;
import com.chenshenghao.library.dto.LoginDTO;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.entity.User;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.mapper.UserMapper;
import com.chenshenghao.library.service.impl.AuthServiceImpl;
import com.chenshenghao.library.vo.LoginVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * 登录业务单元测试。
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private ReaderMapper readerMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthServiceImpl authService;

    private LoginDTO dto(String username, String password) {
        LoginDTO d = new LoginDTO();
        d.setUsername(username);
        d.setPassword(password);
        return d;
    }

    private Reader reader(Long id, String name) {
        Reader r = new Reader();
        r.setId(id);
        r.setName(name);
        return r;
    }

    private User user(String username, String role, Long readerId, int status) {
        User u = new User();
        u.setId(1L);
        u.setUsername(username);
        u.setPassword("$2a$10$hash");
        u.setName("张三");
        u.setRole(role);
        u.setReaderId(readerId);
        u.setStatus(status);
        return u;
    }

    @Test
    @DisplayName("登录成功：返回 token 与角色信息")
    void login_success() {
        when(userMapper.selectOne(any())).thenReturn(user("R2024001", Role.READER, 1L, 1));
        // 显示名以读者表为准，账号表里可能还是改名前的旧值
        when(readerMapper.selectById(1L)).thenReturn(reader(1L, "小猫咪"));
        when(passwordEncoder.matches("123456", "$2a$10$hash")).thenReturn(true);
        when(jwtUtil.createToken(any())).thenReturn("fake.jwt.token");
        when(jwtUtil.getExpireSeconds()).thenReturn(604800L);

        LoginVO vo = authService.login(dto("R2024001", "123456"));

        assertEquals("fake.jwt.token", vo.getToken());
        assertEquals(Role.READER, vo.getRole());
        assertEquals(1L, vo.getReaderId());
        assertEquals("小猫咪", vo.getName(), "显示名应取读者表的最新姓名");
        assertEquals(604800L, vo.getExpiresIn());
    }

    @Test
    @DisplayName("账号不存在与密码错误返回同一条提示，避免账号枚举")
    void login_sameMessageForUnknownUserAndWrongPassword() {
        when(userMapper.selectOne(any())).thenReturn(null);
        String msg1 = assertThrows(BusinessException.class,
                () -> authService.login(dto("nobody", "123456"))).getMessage();

        when(userMapper.selectOne(any())).thenReturn(user("admin", Role.ADMIN, null, 1));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);
        String msg2 = assertThrows(BusinessException.class,
                () -> authService.login(dto("admin", "wrong"))).getMessage();

        assertEquals("账号或密码错误", msg1);
        assertEquals(msg1, msg2);
        verify(jwtUtil, never()).createToken(any());
    }

    @Test
    @DisplayName("关联的读者已被删除时拒绝登录")
    void login_readerDeleted() {
        when(userMapper.selectOne(any())).thenReturn(user("R2024001", Role.READER, 1L, 1));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
        when(readerMapper.selectById(1L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(dto("R2024001", "123456")));

        assertTrue(ex.getMessage().contains("已被删除"));
        verify(jwtUtil, never()).createToken(any());
    }

    @Test
    @DisplayName("管理员不查读者表，直接用账号显示名")
    void login_adminNoReaderLookup() {
        when(userMapper.selectOne(any())).thenReturn(user("admin", Role.ADMIN, null, 1));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
        when(jwtUtil.createToken(any())).thenReturn("t");
        when(jwtUtil.getExpireSeconds()).thenReturn(1L);

        LoginVO vo = authService.login(dto("admin", "123456"));

        assertEquals(Role.ADMIN, vo.getRole());
        assertNull(vo.getReaderId());
        verify(readerMapper, never()).selectById(any());
    }

    @Test
    @DisplayName("账号被禁用时拒绝登录")
    void login_disabledUser() {
        when(userMapper.selectOne(any())).thenReturn(user("R2024001", Role.READER, 1L, 0));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login(dto("R2024001", "123456")));

        assertTrue(ex.getMessage().contains("禁用"));
        verify(jwtUtil, never()).createToken(any());
    }
}
