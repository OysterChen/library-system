package com.chenshenghao.library.service;

import com.chenshenghao.library.dto.ChangePasswordDTO;
import com.chenshenghao.library.dto.LoginDTO;
import com.chenshenghao.library.vo.LoginVO;

public interface AuthService {

    /**
     * 账号密码登录，成功返回 JWT。
     */
    LoginVO login(LoginDTO dto);

    /**
     * 修改当前登录账号的密码，需要验证旧密码。
     *
     * @param userId 当前登录用户 id，取自 token，不信前端传的
     */
    void changePassword(Long userId, ChangePasswordDTO dto);
}
