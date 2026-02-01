package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.dto.SessionDTO;
import org.example.dto.SessionResponse;
import org.example.entity.LoginSession;
import org.example.service.SessionManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SessionApiController {

    private final SessionManagementService sessionManagementService;
    private final SessionRegistry sessionRegistry;

    @GetMapping("/sessions")
    public ResponseEntity<SessionResponse> getSessions() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName().equals("anonymousUser")) {
            return ResponseEntity.status(401).build();
        }

        String username = auth.getName();
        List<LoginSession> sessions = sessionManagementService.getActiveSessions(username);

        List<SessionDTO> sessionDTOs = sessions.stream()
                .map(session -> new SessionDTO(
                        session.getSessionId(),
                        session.getDeviceType(),
                        session.getDeviceInfo(),
                        session.getIpAddress(),
                        session.getLoginTime(),
                        session.getLastAccessTime(),
                        session.getActive()))
                .collect(Collectors.toList());

        SessionResponse response = new SessionResponse(username, sessions.size(), sessionDTOs);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout/single")
    public ResponseEntity<Void> logoutSingle(@RequestParam String sessionId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }

        String username = auth.getName();
        sessionManagementService.invalidateSession(sessionId);

        List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
        for (SessionInformation session : sessions) {
            if (session.getSessionId().equals(sessionId)) {
                session.expireNow();
            }
        }

        return ResponseEntity.ok().build();
    }

    @PostMapping("/logout/all")
    public ResponseEntity<Void> logoutAll() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }

        String username = auth.getName();
        sessionManagementService.invalidateAllUserSessions(username);

        List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
        for (SessionInformation session : sessions) {
            session.expireNow();
        }

        return ResponseEntity.ok().build();
    }
}
