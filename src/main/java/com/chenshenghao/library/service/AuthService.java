package com.chenshenghao.library.service;

import com.chenshenghao.library.dto.LoginDTO;
import com.chenshenghao.library.vo.LoginVO;

public interface AuthService {

    /**
     * 账号密码登录，成功返回 JWT。
     */
    LoginVO login(LoginDTO dto);
}
