package org.example.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.example.service.SessionManagementService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * 自定义登出成功处理器
 * 处理单端注销和全端注销
 */
@Component
@RequiredArgsConstructor
public class CustomLogoutSuccessHandler implements LogoutSuccessHandler {

    private final SessionManagementService sessionManagementService;
    private final SessionRegistry sessionRegistry;

    @Override
    public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException {
        if (authentication != null) {
            String username = authentication.getName();
            String sessionId = request.getSession().getId();

            // 检查是否是全端注销
            String logoutAll = request.getParameter("logoutAll");

            if ("true".equals(logoutAll)) {
                // 全端注销 - 使所有会话失效
                sessionManagementService.invalidateAllUserSessions(username);

                // 从SessionRegistry中移除所有会话
                List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
                for (SessionInformation session : sessions) {
                    session.expireNow();
                }
            } else {
                // 单端注销 - 只使当前会话失效
                sessionManagementService.invalidateSession(sessionId);
            }
        }

        // 重定向到登录页面
        response.sendRedirect(request.getContextPath() + "/login?logout");
    }
}
