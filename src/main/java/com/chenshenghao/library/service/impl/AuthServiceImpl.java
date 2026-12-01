package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.JwtUtil;
import com.chenshenghao.library.common.LoginUser;
import com.chenshenghao.library.dto.LoginDTO;
import com.chenshenghao.library.entity.User;
import com.chenshenghao.library.mapper.UserMapper;
import com.chenshenghao.library.service.AuthService;
import com.chenshenghao.library.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername().trim()));

        // 账号不存在和密码错误返回同一句话：
        // 分开提示等于告诉攻击者"这个账号是存在的"，可以拿去撞库
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("该账号已被禁用，请联系管理员");
        }

        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getName(),
                user.getRole(), user.getReaderId());
        String token = jwtUtil.createToken(loginUser);

        log.info("登录成功 username={}, role={}", user.getUsername(), user.getRole());
        return new LoginVO(token, user.getId(), user.getUsername(), user.getName(),
                user.getRole(), user.getReaderId(), jwtUtil.getExpireSeconds());
    }
}
