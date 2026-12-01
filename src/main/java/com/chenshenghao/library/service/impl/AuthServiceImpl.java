package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.JwtUtil;
import com.chenshenghao.library.common.LoginUser;
import com.chenshenghao.library.dto.ChangePasswordDTO;
import com.chenshenghao.library.dto.LoginDTO;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.entity.User;
import com.chenshenghao.library.mapper.ReaderMapper;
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
    private final ReaderMapper readerMapper;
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

        // 读者角色的显示名以 reader 表为准：
        // 读者资料被管理员改过名之后，sys_user.name 可能还是旧值，
        // 直接拿账号表的冗余字段显示会出现「登录叫张三、借阅记录叫小猫咪」的割裂
        String displayName = user.getName();
        if (user.getReaderId() != null) {
            Reader reader = readerMapper.selectById(user.getReaderId());
            if (reader == null) {
                throw new BusinessException("该账号关联的读者已被删除，请联系管理员");
            }
            displayName = reader.getName();
        }

        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), displayName,
                user.getRole(), user.getReaderId());
        String token = jwtUtil.createToken(loginUser);

        log.info("登录成功 username={}, role={}", user.getUsername(), user.getRole());
        return new LoginVO(token, user.getId(), user.getUsername(), displayName,
                user.getRole(), user.getReaderId(), jwtUtil.getExpireSeconds());
    }

    @Override
    public void changePassword(Long userId, ChangePasswordDTO dto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "账号不存在");
        }

        // 必须先验旧密码：不然谁捡到一台没锁屏的电脑就能把别人密码改掉
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException("当前密码不正确");
        }
        if (passwordEncoder.matches(dto.getNewPassword(), user.getPassword())) {
            throw new BusinessException("新密码不能与当前密码相同");
        }

        User update = new User();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(update);

        log.info("修改密码成功 username={}", user.getUsername());
    }
}
