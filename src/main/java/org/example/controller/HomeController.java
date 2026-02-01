package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.entity.LoginSession;
import org.example.service.SessionManagementService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 主控制器
 * 处理登录、首页等请求
 */
@Controller
@RequiredArgsConstructor
public class HomeController {

    private final SessionManagementService sessionManagementService;
    private final SessionRegistry sessionRegistry;

    @GetMapping("/")
    public String index() {
        return "redirect:/home";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/home")
    public String home(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !auth.getName().equals("anonymousUser")) {
            String username = auth.getName();

            // 获取用户的所有活跃会话
            List<LoginSession> sessions = sessionManagementService.getActiveSessions(username);

            System.out.println("=== DEBUG: HomeController.home() ===");
            System.out.println("Username: " + username);
            System.out.println("Sessions count: " + sessions.size());
            for (LoginSession session : sessions) {
                System.out.println("Session: " + session);
            }
            System.out.println("=== END DEBUG ===");

            model.addAttribute("username", username);
            model.addAttribute("sessions", sessions);
            model.addAttribute("sessionCount", sessions.size());

            return "home";
        }
        return "redirect:/login";
    }

    @PostMapping("/logout-all")
    public String logoutAll() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            String username = auth.getName();

            // 使所有会话失效
            sessionManagementService.invalidateAllUserSessions(username);

            // 从SessionRegistry中移除所有会话
            List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
            for (SessionInformation session : sessions) {
                session.expireNow();
            }
        }

        return "redirect:/login?logout";
    }

    @PostMapping("/logout-session")
    public String logoutSession(@RequestParam String sessionId) {
        // 使指定会话失效
        sessionManagementService.invalidateSession(sessionId);

        // 从SessionRegistry中移除
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            String username = auth.getName();
            List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
            for (SessionInformation session : sessions) {
                if (session.getSessionId().equals(sessionId)) {
                    session.expireNow();
                }
            }
        }

        return "redirect:/home";
    }
}
