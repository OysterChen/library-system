package com.chenshenghao.library.config;

import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.JwtUtil;
import com.chenshenghao.library.common.LoginUser;
import com.chenshenghao.library.common.RequireRole;
import com.chenshenghao.library.common.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 登录与角色校验拦截器。
 *
 * 只拦 /api/**，登录接口和静态页面、Swagger 文档放行。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 浏览器跨域预检不带 token，必须放行，否则前端所有请求都会挂
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(PREFIX)) {
            throw new BusinessException(401, "未登录，请先登录");
        }

        LoginUser user = jwtUtil.parse(header.substring(PREFIX.length()));
        UserContext.set(user);

        if (handler instanceof HandlerMethod method) {
            RequireRole require = method.getMethodAnnotation(RequireRole.class);
            if (require == null) {
                require = method.getBeanType().getAnnotation(RequireRole.class);
            }
            if (require != null && Arrays.stream(require.value())
                    .noneMatch(role -> role.equals(user.getRole()))) {
                throw new BusinessException(403, "当前账号无权访问该功能");
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 线程池复用线程，必须清掉，否则下一个请求会读到上一个用户的身份
        UserContext.clear();
    }
}
