package org.example.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 登录会话实体类
 * 用于跟踪用户的登录设备和会话信息
 */
@Entity
@Table(name = "login_sessions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String sessionId;

    @Column
    private String deviceType; // PC, MOBILE, TABLET

    @Column
    private String deviceInfo; // 设备详细信息

    @Column
    private String ipAddress;

    @Column(nullable = false)
    private LocalDateTime loginTime;

    @Column
    private LocalDateTime lastAccessTime;

    @Column(nullable = false)
    private Boolean active = true;
}
