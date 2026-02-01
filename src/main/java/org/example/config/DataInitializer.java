package org.example.config;

import lombok.RequiredArgsConstructor;
import org.example.entity.User;
import org.example.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 数据初始化配置
 * 创建测试用户
 */
@Configuration
@RequiredArgsConstructor
public class DataInitializer {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    public CommandLineRunner initData() {
        return args -> {
            // 创建测试用户
            if (!userRepository.existsByUsername("user1")) {
                User user1 = new User();
                user1.setUsername("user1");
                user1.setPassword(passwordEncoder.encode("password"));
                user1.setEnabled(true);
                user1.setRoles("ROLE_USER");
                userRepository.save(user1);
            }

            if (!userRepository.existsByUsername("user2")) {
                User user2 = new User();
                user2.setUsername("user2");
                user2.setPassword(passwordEncoder.encode("password"));
                user2.setEnabled(true);
                user2.setRoles("ROLE_USER");
                userRepository.save(user2);
            }

            if (!userRepository.existsByUsername("admin")) {
                User admin = new User();
                admin.setUsername("admin");
                admin.setPassword(passwordEncoder.encode("admin"));
                admin.setEnabled(true);
                admin.setRoles("ROLE_USER,ROLE_ADMIN");
                userRepository.save(admin);
            }

            System.out.println("=== 测试用户已创建 ===");
            System.out.println("用户名: user1, 密码: password");
            System.out.println("用户名: user2, 密码: password");
            System.out.println("用户名: admin, 密码: admin");
        };
    }
}
