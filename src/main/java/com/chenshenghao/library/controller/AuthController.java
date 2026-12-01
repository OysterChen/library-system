package com.chenshenghao.library.controller;

import com.chenshenghao.library.common.LoginUser;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.common.UserContext;
import com.chenshenghao.library.dto.ChangePasswordDTO;
import com.chenshenghao.library.dto.LoginDTO;
import com.chenshenghao.library.service.AuthService;
import com.chenshenghao.library.vo.LoginVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口。
 * /api/auth/login 在拦截器白名单里，/api/auth/me 需要登录。
 */
@Tag(name = "00. 认证", description = "登录与当前用户信息")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "登录",
            description = "管理员用 admin，读者用读者证号（如 R2024001），初始密码 123456")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(authService.login(dto));
    }

    @Operation(summary = "当前登录用户", description = "前端刷新页面时用它校验 token 是否还有效")
    @GetMapping("/me")
    public Result<LoginUser> me() {
        return Result.success(UserContext.require());
    }

    @Operation(summary = "修改自己的密码",
            description = "需要提供当前密码。改完请重新登录——已签发的旧 token 在过期前依然有效，"
                    + "因为 JWT 是无状态的，服务端不保存会话。")
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        LoginUser user = UserContext.require();
        authService.changePassword(user.getUserId(), dto);
        return Result.success(null);
    }
}
