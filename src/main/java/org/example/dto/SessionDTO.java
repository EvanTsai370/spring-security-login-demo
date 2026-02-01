package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SessionDTO {
    private String sessionId;
    private String deviceType;
    private String deviceInfo;
    private String ipAddress;
    private LocalDateTime loginTime;
    private LocalDateTime lastAccessTime;
    private Boolean active;
}
