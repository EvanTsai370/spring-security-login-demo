package org.example.config;

import org.example.service.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;

/**
 * Spring Security 配置类
 * 配置各种登录会话策略
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

        private final CustomUserDetailsService userDetailsService;
        private final CustomAuthenticationSuccessHandler authenticationSuccessHandler;
        private final CustomLogoutSuccessHandler logoutSuccessHandler;

        public SecurityConfig(CustomUserDetailsService userDetailsService,
                        @Lazy CustomAuthenticationSuccessHandler authenticationSuccessHandler,
                        @Lazy CustomLogoutSuccessHandler logoutSuccessHandler) {
                this.userDetailsService = userDetailsService;
                this.authenticationSuccessHandler = authenticationSuccessHandler;
                this.logoutSuccessHandler = logoutSuccessHandler;
        }

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                http
                                .authorizeHttpRequests(auth -> auth
                                                .requestMatchers("/", "/login", "/register", "/css/**", "/js/**",
                                                                "/h2-console/**")
                                                .permitAll()
                                                .requestMatchers("/api/**").authenticated() // API endpoints require
                                                                                            // authentication
                                                .anyRequest().authenticated())
                                .formLogin(form -> form
                                                .loginPage("/login")
                                                .successHandler(authenticationSuccessHandler)
                                                .permitAll())
                                .logout(logout -> logout
                                                .logoutUrl("/logout")
                                                .logoutSuccessHandler(logoutSuccessHandler)
                                                .deleteCookies("JSESSIONID")
                                                .invalidateHttpSession(true)
                                                .permitAll())
                                .rememberMe(remember -> remember
                                                .rememberMeServices(rememberMeServices())
                                                .key("uniqueAndSecret")
                                                .tokenValiditySeconds(86400) // 1天
                                )
                                .sessionManagement(session -> session
                                                .maximumSessions(10) // 允许最多10个并发会话（多端登录）
                                                .sessionRegistry(sessionRegistry())
                                                .maxSessionsPreventsLogin(false) // false表示新登录会踢掉旧会话
                                )
                                .csrf(csrf -> csrf
                                                .ignoringRequestMatchers("/h2-console/**", "/api/logout/**", "/logout")) // Allow
                                                                                                                         // CSRF
                                                                                                                         // for
                                                                                                                         // logout
                                                                                                                         // endpoints
                                .headers(headers -> headers
                                                .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));

                return http.build();
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        @Bean
        public SessionRegistry sessionRegistry() {
                return new SessionRegistryImpl();
        }

        @Bean
        public RememberMeServices rememberMeServices() {
                TokenBasedRememberMeServices rememberMeServices = new TokenBasedRememberMeServices("uniqueAndSecret",
                                userDetailsService);
                rememberMeServices.setAlwaysRemember(false);
                return rememberMeServices;
        }
}
