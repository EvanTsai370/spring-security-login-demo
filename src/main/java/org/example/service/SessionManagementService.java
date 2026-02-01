package org.example.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.example.entity.LoginSession;
import org.example.repository.LoginSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话管理服务
 * 负责管理用户的登录会话
 */
@Service
@RequiredArgsConstructor
public class SessionManagementService {

    private final LoginSessionRepository sessionRepository;

    /**
     * 创建新的登录会话
     */
    @Transactional
    public void createSession(String username, String sessionId, String deviceType,
            String deviceInfo, String ipAddress) {
        LoginSession session = new LoginSession();
        session.setUsername(username);
        session.setSessionId(sessionId);
        session.setDeviceType(deviceType);
        session.setDeviceInfo(deviceInfo);
        session.setIpAddress(ipAddress);
        session.setLoginTime(LocalDateTime.now());
        session.setLastAccessTime(LocalDateTime.now());
        session.setActive(true);

        sessionRepository.save(session);
    }

    /**
     * 更新会话最后访问时间
     */
    @Transactional
    public void updateLastAccessTime(String sessionId) {
        sessionRepository.findBySessionIdAndActiveTrue(sessionId)
                .ifPresent(session -> {
                    session.setLastAccessTime(LocalDateTime.now());
                    sessionRepository.save(session);
                });
    }

    /**
     * 获取用户的所有活跃会话
     */
    public List<LoginSession> getActiveSessions(String username) {
        return sessionRepository.findByUsernameAndActiveTrue(username);
    }

    /**
     * 获取用户指定设备类型的活跃会话
     */
    public List<LoginSession> getActiveSessionsByDeviceType(String username, String deviceType) {
        return sessionRepository.findByUsernameAndDeviceTypeAndActiveTrue(username, deviceType);
    }

    /**
     * 使会话失效
     */
    @Transactional
    public void invalidateSession(String sessionId) {
        sessionRepository.findBySessionIdAndActiveTrue(sessionId)
                .ifPresent(session -> {
                    session.setActive(false);
                    sessionRepository.save(session);
                });
    }

    /**
     * 使用户的所有会话失效（全端注销）
     */
    @Transactional
    public void invalidateAllUserSessions(String username) {
        List<LoginSession> sessions = sessionRepository.findByUsernameAndActiveTrue(username);
        sessions.forEach(session -> session.setActive(false));
        sessionRepository.saveAll(sessions);
    }

    /**
     * 使用户指定设备类型的所有会话失效
     */
    @Transactional
    public void invalidateUserSessionsByDeviceType(String username, String deviceType) {
        List<LoginSession> sessions = sessionRepository.findByUsernameAndDeviceTypeAndActiveTrue(username, deviceType);
        sessions.forEach(session -> session.setActive(false));
        sessionRepository.saveAll(sessions);
    }

    /**
     * 获取用户活跃会话数量
     */
    public long getActiveSessionCount(String username) {
        return sessionRepository.countByUsernameAndActiveTrue(username);
    }

    /**
     * 从请求中提取设备类型
     */
    public String extractDeviceType(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null) {
            return "UNKNOWN";
        }

        userAgent = userAgent.toLowerCase();
        if (userAgent.contains("mobile") || userAgent.contains("android") || userAgent.contains("iphone")) {
            return "MOBILE";
        } else if (userAgent.contains("tablet") || userAgent.contains("ipad")) {
            return "TABLET";
        } else {
            return "PC";
        }
    }

    /**
     * 获取客户端IP地址
     */
    public String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
