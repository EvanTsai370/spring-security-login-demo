package org.example.repository;

import org.example.entity.LoginSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 登录会话数据访问层
 */
@Repository
public interface LoginSessionRepository extends JpaRepository<LoginSession, Long> {

    List<LoginSession> findByUsernameAndActiveTrue(String username);

    List<LoginSession> findByUsernameAndDeviceTypeAndActiveTrue(String username, String deviceType);

    Optional<LoginSession> findBySessionIdAndActiveTrue(String sessionId);

    void deleteByUsername(String username);

    void deleteBySessionId(String sessionId);

    long countByUsernameAndActiveTrue(String username);
}
