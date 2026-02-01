package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SessionResponse {
    private String username;
    private Integer sessionCount;
    private List<SessionDTO> sessions;
}
