package org.example.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.entity.LoginSession;
import org.example.service.SessionManagementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;

/**
 * 自定义登录成功处理器
 * 根据不同的登录策略处理登录成功后的逻辑
 */
@Component
public class CustomAuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final SessionManagementService sessionManagementService;
    private SessionRegistry sessionRegistry;

    // 当前使用的登录策略，可以通过配置文件设置
    private LoginStrategy loginStrategy = LoginStrategy.MULTI_DEVICE;

    // 限量登录时的最大设备数
    private int maxDevices = 3;

    public CustomAuthenticationSuccessHandler(SessionManagementService sessionManagementService) {
        this.sessionManagementService = sessionManagementService;
    }

    @Autowired(required = false)
    @Lazy
    public void setSessionRegistry(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, jakarta.servlet.ServletException {
        String username = authentication.getName();
        String sessionId = request.getSession().getId();
        String deviceType = sessionManagementService.extractDeviceType(request);
        String deviceInfo = request.getHeader("User-Agent");
        String ipAddress = sessionManagementService.getClientIp(request);

        // 根据不同策略处理登录
        switch (loginStrategy) {
            case SINGLE_DEVICE:
                handleSingleDeviceLogin(username, sessionId);
                break;
            case DEVICE_TYPE_EXCLUSIVE:
                handleDeviceTypeExclusiveLogin(username, sessionId, deviceType);
                break;
            case LIMITED_DEVICES:
                handleLimitedDevicesLogin(username, sessionId);
                break;
            case MULTI_DEVICE:
            default:
                // 多端登录不需要特殊处理
                break;
        }

        // 创建新的会话记录
        sessionManagementService.createSession(username, sessionId, deviceType, deviceInfo, ipAddress);

        // 重定向到首页
        setDefaultTargetUrl("/home");
        super.onAuthenticationSuccess(request, response, authentication);
    }

    /**
     * 处理单端登录
     * 踢掉该用户的所有其他会话
     */
    private void handleSingleDeviceLogin(String username, String currentSessionId) {
        // 获取用户的所有活跃会话
        List<LoginSession> activeSessions = sessionManagementService.getActiveSessions(username);

        // 使所有其他会话失效
        for (LoginSession session : activeSessions) {
            if (!session.getSessionId().equals(currentSessionId)) {
                sessionManagementService.invalidateSession(session.getSessionId());

                // 同时从Spring Security的SessionRegistry中移除
                if (sessionRegistry != null) {
                    List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
                    for (SessionInformation sessionInfo : sessions) {
                        if (sessionInfo.getSessionId().equals(session.getSessionId())) {
                            sessionInfo.expireNow();
                        }
                    }
                }
            }
        }
    }

    /**
     * 处理同端互斥登录
     * 踢掉该用户在同类型设备上的其他会话
     */
    private void handleDeviceTypeExclusiveLogin(String username, String currentSessionId, String deviceType) {
        // 获取用户在同类型设备上的所有活跃会话
        List<LoginSession> activeSessions = sessionManagementService
                .getActiveSessionsByDeviceType(username, deviceType);

        // 使同类型设备的其他会话失效
        for (LoginSession session : activeSessions) {
            if (!session.getSessionId().equals(currentSessionId)) {
                sessionManagementService.invalidateSession(session.getSessionId());

                // 同时从Spring Security的SessionRegistry中移除
                if (sessionRegistry != null) {
                    List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
                    for (SessionInformation sessionInfo : sessions) {
                        if (sessionInfo.getSessionId().equals(session.getSessionId())) {
                            sessionInfo.expireNow();
                        }
                    }
                }
            }
        }
    }

    /**
     * 处理限量登录
     * 如果超过最大设备数，踢掉最早登录的设备
     */
    private void handleLimitedDevicesLogin(String username, String currentSessionId) {
        long activeCount = sessionManagementService.getActiveSessionCount(username);

        if (activeCount >= maxDevices) {
            // 获取所有活跃会话，按登录时间排序
            List<LoginSession> activeSessions = sessionManagementService.getActiveSessions(username);
            activeSessions.sort(Comparator.comparing(LoginSession::getLoginTime));

            // 计算需要踢掉的会话数量
            int toRemove = (int) (activeCount - maxDevices + 1);

            // 踢掉最早登录的会话
            for (int i = 0; i < toRemove && i < activeSessions.size(); i++) {
                LoginSession session = activeSessions.get(i);
                sessionManagementService.invalidateSession(session.getSessionId());

                // 同时从Spring Security的SessionRegistry中移除
                if (sessionRegistry != null) {
                    List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
                    for (SessionInformation sessionInfo : sessions) {
                        if (sessionInfo.getSessionId().equals(session.getSessionId())) {
                            sessionInfo.expireNow();
                        }
                    }
                }
            }
        }
    }

    public void setLoginStrategy(LoginStrategy loginStrategy) {
        this.loginStrategy = loginStrategy;
    }

    public void setMaxDevices(int maxDevices) {
        this.maxDevices = maxDevices;
    }
}
