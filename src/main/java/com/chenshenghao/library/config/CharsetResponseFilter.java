package com.chenshenghao.library.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 给 JSON 响应强制补上 charset=UTF-8。
 *
 * 背景：Spring 6 的 Jackson 转换器按规范【故意】不写 charset，只返回
 * "application/json"。Chrome 遇到没有 charset 的中文响应会按本地编码（GBK）猜，
 * 于是中文变成乱码。数据库和返回值本身都是对的，纯粹是响应头的问题。
 *
 * 做法：包一层 Response，凡是 setContentType 到 application/json 的，
 * 自动追加 ";charset=UTF-8"。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CharsetResponseFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (response instanceof HttpServletResponse httpResponse) {
            chain.doFilter(request, new CharsetResponseWrapper(httpResponse));
        } else {
            chain.doFilter(request, response);
        }
    }

    static class CharsetResponseWrapper extends HttpServletResponseWrapper {

        CharsetResponseWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setContentType(String type) {
            super.setContentType(withUtf8(type));
        }

        @Override
        public void setHeader(String name, String value) {
            if ("Content-Type".equalsIgnoreCase(name)) {
                value = withUtf8(value);
            }
            super.setHeader(name, value);
        }

        private static String withUtf8(String type) {
            if (type == null) {
                return null;
            }
            String lower = type.toLowerCase();
            if (lower.startsWith("application/json") && !lower.contains("charset")) {
                return type + ";charset=UTF-8";
            }
            return type;
        }
    }
}
