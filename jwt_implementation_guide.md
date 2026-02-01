# JWT Token 多端登录策略实现方案

## 目录
- [概述](#概述)
- [Session vs JWT 对比](#session-vs-jwt-对比)
- [技术架构](#技术架构)
- [核心组件实现](#核心组件实现)
- [四种登录策略](#四种登录策略)
- [完整代码示例](#完整代码示例)
- [最佳实践](#最佳实践)

---

## 概述

本文档详细说明如何使用JWT Token实现多端登录控制策略,包括单端登录、多端登录、限制设备数量、同类型设备互踢等场景。

### 核心思想

JWT本身是**无状态**的,但要实现多端登录控制,需要借助**Redis**等外部存储来维护token的活跃状态。

---

## Session vs JWT 对比

| 特性 | Session-based | JWT-based |
|------|--------------|-----------|
| **状态管理** | 有状态(服务器存储session) | 无状态(token自包含信息) |
| **存储位置** | 服务器内存/数据库/Redis | 客户端(localStorage/cookie) |
| **验证方式** | 查询session存储 | 验证签名+检查黑名单 |
| **扩展性** | 需要session共享机制 | 天然支持分布式 |
| **主动失效** | 简单(直接删除session) | 复杂(需要黑名单机制) |
| **跨域** | 依赖cookie,有限制 | 不依赖cookie,友好 |
| **性能** | 每次请求查询存储 | 只需验证签名(除非检查黑名单) |
| **Token大小** | 只有session ID(小) | 包含用户信息(较大) |
| **适用场景** | 单体应用、传统Web | 微服务、移动端、SPA |

---

## 技术架构

### 依赖组件

```xml
<!-- pom.xml -->
<dependencies>
    <!-- JWT -->
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-api</artifactId>
        <version>0.11.5</version>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-impl</artifactId>
        <version>0.11.5</version>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-jackson</artifactId>
        <version>0.11.5</version>
    </dependency>
    
    <!-- Redis -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-redis</artifactId>
    </dependency>
    
    <!-- Spring Security -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
</dependencies>
```

### 架构图

```mermaid
graph TB
    Client[客户端] -->|1. 登录请求| LoginController
    LoginController -->|2. 验证用户| AuthService
    AuthService -->|3. 生成JWT| JwtService
    AuthService -->|4. 存储Token信息| Redis[(Redis)]
    Redis -->|Token列表| SessionKey["user:sessions:{username}"]
    Redis -->|黑名单| Blacklist["blacklist:{token}"]
    Client -->|5. 携带Token请求| JwtFilter
    JwtFilter -->|6. 验证Token| JwtService
    JwtFilter -->|7. 检查黑名单| Redis
```

---

## 核心组件实现

### 1. JWT工具类

```java
package org.example.util;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Component
public class JwtService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration:86400000}") // 默认24小时
    private Long expiration;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成Token
     */
    public String generateToken(String username, Map<String, Object> claims) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setSubject(username)
                .addClaims(claims)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(getSigningKey(), SignatureAlgorithm.HS512)
                .compact();
    }

    /**
     * 从Token中获取用户名
     */
    public String getUsernameFromToken(String token) {
        return getClaimsFromToken(token).getSubject();
    }

    /**
     * 从Token中获取Claims
     */
    public Claims getClaimsFromToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 验证Token是否过期
     */
    public boolean isTokenExpired(String token) {
        try {
            Date expiration = getClaimsFromToken(token).getExpiration();
            return expiration.before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 获取Token剩余有效时间(秒)
     */
    public long getRemainingTime(String token) {
        try {
            Date expiration = getClaimsFromToken(token).getExpiration();
            long remaining = (expiration.getTime() - System.currentTimeMillis()) / 1000;
            return Math.max(remaining, 0);
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * 验证Token
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token);
            return !isTokenExpired(token);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
```

### 2. Token信息实体

```java
package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TokenInfo {
    private String token;
    private String deviceType;  // PC, MOBILE, TABLET
    private String deviceInfo;  // 设备详细信息
    private String ipAddress;
    private Date loginTime;
    private Date lastAccessTime;

    public TokenInfo(String token, String deviceType, String deviceInfo, String ipAddress) {
        this.token = token;
        this.deviceType = deviceType;
        this.deviceInfo = deviceInfo;
        this.ipAddress = ipAddress;
        this.loginTime = new Date();
        this.lastAccessTime = new Date();
    }
}
```

### 3. JWT会话管理服务

```java
package org.example.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.dto.SessionDTO;
import org.example.dto.TokenInfo;
import org.example.util.JwtService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JwtSessionService {

    private final RedisTemplate<String, String> redisTemplate;
    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    private static final String SESSION_KEY_PREFIX = "user:sessions:";
    private static final String BLACKLIST_KEY_PREFIX = "blacklist:";

    /**
     * 登录并生成Token
     */
    public String login(String username, String deviceType, String deviceInfo, String ipAddress) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("deviceType", deviceType);
        claims.put("deviceInfo", deviceInfo);
        claims.put("loginTime", System.currentTimeMillis());

        String token = jwtService.generateToken(username, claims);

        // 存储Token信息到Redis
        TokenInfo tokenInfo = new TokenInfo(token, deviceType, deviceInfo, ipAddress);
        addTokenToRedis(username, tokenInfo);

        return token;
    }

    /**
     * 添加Token到Redis
     */
    private void addTokenToRedis(String username, TokenInfo tokenInfo) {
        try {
            String sessionKey = SESSION_KEY_PREFIX + username;
            String tokenJson = objectMapper.writeValueAsString(tokenInfo);
            redisTemplate.opsForSet().add(sessionKey, tokenJson);
            redisTemplate.expire(sessionKey, 30, TimeUnit.DAYS);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize TokenInfo", e);
        }
    }

    /**
     * 获取用户所有活跃会话
     */
    public List<SessionDTO> getActiveSessions(String username) {
        String sessionKey = SESSION_KEY_PREFIX + username;
        Set<String> sessions = redisTemplate.opsForSet().members(sessionKey);

        if (sessions == null || sessions.isEmpty()) {
            return Collections.emptyList();
        }

        return sessions.stream()
                .map(this::parseTokenInfo)
                .filter(Objects::nonNull)
                .filter(info -> !jwtService.isTokenExpired(info.getToken()))
                .filter(info -> !isTokenBlacklisted(info.getToken()))
                .map(this::toSessionDTO)
                .collect(Collectors.toList());
    }

    /**
     * 单设备退出
     */
    public void logoutSingle(String username, String token) {
        String sessionKey = SESSION_KEY_PREFIX + username;
        Set<String> sessions = redisTemplate.opsForSet().members(sessionKey);

        if (sessions == null) {
            return;
        }

        // 找到对应的token并移除
        sessions.stream()
                .map(this::parseTokenInfo)
                .filter(Objects::nonNull)
                .filter(info -> info.getToken().equals(token))
                .forEach(info -> {
                    try {
                        String tokenJson = objectMapper.writeValueAsString(info);
                        redisTemplate.opsForSet().remove(sessionKey, tokenJson);
                    } catch (JsonProcessingException e) {
                        log.error("Failed to serialize TokenInfo", e);
                    }
                });

        // 加入黑名单
        addToBlacklist(token);
    }

    /**
     * 全局退出(踢出所有设备)
     */
    public void logoutAll(String username) {
        String sessionKey = SESSION_KEY_PREFIX + username;
        Set<String> sessions = redisTemplate.opsForSet().members(sessionKey);

        if (sessions == null) {
            return;
        }

        // 所有token加入黑名单
        sessions.stream()
                .map(this::parseTokenInfo)
                .filter(Objects::nonNull)
                .forEach(info -> addToBlacklist(info.getToken()));

        // 清空会话列表
        redisTemplate.delete(sessionKey);
    }

    /**
     * 添加Token到黑名单
     */
    private void addToBlacklist(String token) {
        long ttl = jwtService.getRemainingTime(token);
        if (ttl > 0) {
            String blacklistKey = BLACKLIST_KEY_PREFIX + token;
            redisTemplate.opsForValue().set(blacklistKey, "1", ttl, TimeUnit.SECONDS);
        }
    }

    /**
     * 检查Token是否在黑名单中
     */
    public boolean isTokenBlacklisted(String token) {
        String blacklistKey = BLACKLIST_KEY_PREFIX + token;
        return Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey));
    }

    /**
     * 更新Token最后访问时间
     */
    public void updateLastAccessTime(String username, String token) {
        String sessionKey = SESSION_KEY_PREFIX + username;
        Set<String> sessions = redisTemplate.opsForSet().members(sessionKey);

        if (sessions == null) {
            return;
        }

        sessions.stream()
                .map(this::parseTokenInfo)
                .filter(Objects::nonNull)
                .filter(info -> info.getToken().equals(token))
                .forEach(info -> {
                    try {
                        // 移除旧的
                        String oldJson = objectMapper.writeValueAsString(info);
                        redisTemplate.opsForSet().remove(sessionKey, oldJson);

                        // 更新时间后重新添加
                        info.setLastAccessTime(new Date());
                        String newJson = objectMapper.writeValueAsString(info);
                        redisTemplate.opsForSet().add(sessionKey, newJson);
                    } catch (JsonProcessingException e) {
                        log.error("Failed to update last access time", e);
                    }
                });
    }

    // 辅助方法
    private TokenInfo parseTokenInfo(String json) {
        try {
            return objectMapper.readValue(json, TokenInfo.class);
        } catch (JsonProcessingException e) {
            log.error("Failed to parse TokenInfo", e);
            return null;
        }
    }

    private SessionDTO toSessionDTO(TokenInfo info) {
        SessionDTO dto = new SessionDTO();
        dto.setSessionId(info.getToken().substring(0, 16) + "...");
        dto.setDeviceType(info.getDeviceType());
        dto.setDeviceInfo(info.getDeviceInfo());
        dto.setIpAddress(info.getIpAddress());
        dto.setLoginTime(info.getLoginTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime());
        dto.setLastAccessTime(info.getLastAccessTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime());
        dto.setActive(!jwtService.isTokenExpired(info.getToken()));
        return dto;
    }
}
```

### 4. JWT认证过滤器

```java
package org.example.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.example.service.JwtSessionService;
import org.example.util.JwtService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final JwtSessionService jwtSessionService;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        
        String token = extractToken(request);

        if (token != null && jwtService.validateToken(token)) {
            // 检查黑名单
            if (jwtSessionService.isTokenBlacklisted(token)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("Token has been revoked");
                return;
            }

            String username = jwtService.getUsernameFromToken(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities()
                    );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            // 更新最后访问时间
            jwtSessionService.updateLastAccessTime(username, token);
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
```

---

## 四种登录策略

### 策略1: 单端登录

**场景**: 同一时间只允许一个设备登录,新登录会踢掉旧设备

```java
@Service
public class SingleDeviceLoginStrategy implements LoginStrategy {

    @Override
    public String login(String username, String deviceType, String deviceInfo, String ipAddress) {
        // 获取所有现有会话
        List<SessionDTO> existingSessions = jwtSessionService.getActiveSessions(username);
        
        // 踢掉所有现有会话
        if (!existingSessions.isEmpty()) {
            jwtSessionService.logoutAll(username);
        }
        
        // 生成新token
        return jwtSessionService.login(username, deviceType, deviceInfo, ipAddress);
    }
}
```

### 策略2: 多端登录

**场景**: 允许多个设备同时登录,无限制

```java
@Service
public class MultiDeviceLoginStrategy implements LoginStrategy {

    @Override
    public String login(String username, String deviceType, String deviceInfo, String ipAddress) {
        // 直接生成新token,不踢掉任何设备
        return jwtSessionService.login(username, deviceType, deviceInfo, ipAddress);
    }
}
```

### 策略3: 限制设备数量

**场景**: 最多允许N个设备同时登录,超过后踢掉最早的

```java
@Service
public class LimitedDeviceLoginStrategy implements LoginStrategy {

    private static final int MAX_SESSIONS = 3; // 最多3个设备

    @Override
    public String login(String username, String deviceType, String deviceInfo, String ipAddress) {
        List<SessionDTO> existingSessions = jwtSessionService.getActiveSessions(username);
        
        // 如果达到上限,踢掉最早登录的
        if (existingSessions.size() >= MAX_SESSIONS) {
            SessionDTO oldest = existingSessions.stream()
                    .min(Comparator.comparing(SessionDTO::getLoginTime))
                    .orElseThrow();
            
            jwtSessionService.logoutSingle(username, oldest.getSessionId());
        }
        
        return jwtSessionService.login(username, deviceType, deviceInfo, ipAddress);
    }
}
```

### 策略4: 同类型设备互踢

**场景**: PC只能一个,手机只能一个,平板只能一个

```java
@Service
public class SameTypeDeviceKickStrategy implements LoginStrategy {

    @Override
    public String login(String username, String deviceType, String deviceInfo, String ipAddress) {
        List<SessionDTO> existingSessions = jwtSessionService.getActiveSessions(username);
        
        // 找到相同设备类型的会话并踢掉
        existingSessions.stream()
                .filter(session -> session.getDeviceType().equals(deviceType))
                .forEach(session -> jwtSessionService.logoutSingle(username, session.getSessionId()));
        
        return jwtSessionService.login(username, deviceType, deviceInfo, ipAddress);
    }
}
```

---

## 完整代码示例

### 登录控制器

```java
package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.dto.LoginRequest;
import org.example.dto.LoginResponse;
import org.example.service.AuthService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String ipAddress = getClientIp(httpRequest);
        
        String token = authService.login(
                request.getUsername(),
                request.getPassword(),
                request.getDeviceType(),
                request.getDeviceInfo(),
                ipAddress
        );
        
        return new LoginResponse(token, "Login successful");
    }

    @PostMapping("/logout")
    public void logout(@RequestHeader("Authorization") String token) {
        String jwt = token.substring(7); // Remove "Bearer "
        authService.logout(jwt);
    }

    @PostMapping("/logout/all")
    public void logoutAll() {
        authService.logoutAll();
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
```

### 认证服务

```java
package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.util.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtSessionService jwtSessionService;
    private final JwtService jwtService;
    private final LoginStrategyFactory loginStrategyFactory;

    public String login(String username, String password, String deviceType, 
                       String deviceInfo, String ipAddress) {
        // 验证用户名密码
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password)
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // 根据策略生成token
        LoginStrategy strategy = loginStrategyFactory.getStrategy();
        return strategy.login(username, deviceType, deviceInfo, ipAddress);
    }

    public void logout(String token) {
        String username = jwtService.getUsernameFromToken(token);
        jwtSessionService.logoutSingle(username, token);
    }

    public void logoutAll() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        jwtSessionService.logoutAll(username);
    }
}
```

### Security配置

```java
package org.example.config;

import lombok.RequiredArgsConstructor;
import org.example.filter.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class JwtSecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> 
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/auth/register").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) 
            throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

### 配置文件

```yaml
# application.yml
spring:
  redis:
    host: localhost
    port: 6379
    password: 
    database: 0
    lettuce:
      pool:
        max-active: 8
        max-idle: 8
        min-idle: 0

jwt:
  secret: your-256-bit-secret-key-here-must-be-at-least-32-characters-long
  expiration: 86400000  # 24小时(毫秒)
  
login:
  strategy: MULTI_DEVICE  # SINGLE_DEVICE, MULTI_DEVICE, LIMITED_DEVICE, SAME_TYPE_KICK
  max-sessions: 3  # 仅用于LIMITED_DEVICE策略
```

---

## 最佳实践

### 1. Token刷新机制

```java
public class RefreshTokenService {
    
    public String refreshToken(String oldToken) {
        if (!jwtService.validateToken(oldToken)) {
            throw new InvalidTokenException("Invalid token");
        }
        
        String username = jwtService.getUsernameFromToken(oldToken);
        Claims claims = jwtService.getClaimsFromToken(oldToken);
        
        // 生成新token
        Map<String, Object> newClaims = new HashMap<>(claims);
        String newToken = jwtService.generateToken(username, newClaims);
        
        // 替换Redis中的token
        jwtSessionService.replaceToken(username, oldToken, newToken);
        
        return newToken;
    }
}
```

### 2. 设备指纹识别

```java
public class DeviceFingerprint {
    
    public static String generate(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        String acceptLanguage = request.getHeader("Accept-Language");
        String ip = getClientIp(request);
        
        String raw = userAgent + "|" + acceptLanguage + "|" + ip;
        return DigestUtils.md5DigestAsHex(raw.getBytes());
    }
}
```

### 3. Token续期策略

```java
@Component
public class TokenRenewalInterceptor implements HandlerInterceptor {
    
    private static final long RENEWAL_THRESHOLD = 3600000; // 1小时
    
    @Override
    public boolean preHandle(HttpServletRequest request, 
                            HttpServletResponse response, 
                            Object handler) {
        String token = extractToken(request);
        if (token != null) {
            long remaining = jwtService.getRemainingTime(token);
            if (remaining < RENEWAL_THRESHOLD) {
                String newToken = refreshTokenService.refreshToken(token);
                response.setHeader("X-New-Token", newToken);
            }
        }
        return true;
    }
}
```

### 4. 安全建议

#### ✅ 推荐做法
- 使用HTTPS传输token
- Token存储在httpOnly cookie中(防XSS)
- 设置合理的过期时间(不要太长)
- 使用强加密算法(HS512或RS256)
- 定期轮换secret key
- 实现refresh token机制
- 记录登录日志和异常行为

#### ❌ 避免做法
- 不要在token中存储敏感信息(密码、信用卡等)
- 不要使用弱加密算法(HS256已不够安全)
- 不要在URL中传递token
- 不要设置过长的过期时间
- 不要忽略token验证

### 5. 性能优化

```java
// 使用Redis Pipeline批量操作
public void batchAddToBlacklist(List<String> tokens) {
    redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
        tokens.forEach(token -> {
            long ttl = jwtService.getRemainingTime(token);
            String key = BLACKLIST_KEY_PREFIX + token;
            connection.setEx(key.getBytes(), ttl, "1".getBytes());
        });
        return null;
    });
}

// 使用本地缓存减少Redis访问
@Cacheable(value = "tokenBlacklist", key = "#token")
public boolean isTokenBlacklisted(String token) {
    String blacklistKey = BLACKLIST_KEY_PREFIX + token;
    return Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey));
}
```

---

## 总结

### JWT vs Session 选择建议

| 场景 | 推荐方案 | 原因 |
|------|---------|------|
| 单体应用 | Session | 实现简单,无需额外存储 |
| 微服务架构 | JWT | 无状态,易于扩展 |
| 移动端APP | JWT | 不依赖cookie |
| 高并发场景 | JWT | 减少数据库查询 |
| 需要实时踢人 | Session | 主动失效更简单 |
| 跨域应用 | JWT | 不受同源策略限制 |

### 关键要点

1. **JWT不是完全无状态**: 要实现多端登录控制,必须借助Redis等存储
2. **黑名单是必需的**: 用于实现主动退出和踢人功能
3. **性能权衡**: JWT减少了数据库查询,但增加了Redis访问
4. **安全第一**: 正确实现token验证、黑名单检查、HTTPS传输
5. **监控告警**: 记录异常登录行为,及时发现安全问题

---

**文档版本**: 1.0  
**最后更新**: 2026-01-30  
**作者**: Antigravity AI
