package org.example.controller;

import lombok.RequiredArgsConstructor;
import org.example.config.CustomAuthenticationSuccessHandler;
import org.example.config.LoginStrategy;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 策略配置控制器
 * 用于动态切换登录策略
 */
@RestController
@RequestMapping("/api/strategy")
@RequiredArgsConstructor
public class StrategyController {

    private final CustomAuthenticationSuccessHandler authenticationSuccessHandler;

    /**
     * 设置登录策略
     */
    @PostMapping("/set")
    public Map<String, Object> setStrategy(@RequestParam String strategy,
            @RequestParam(required = false, defaultValue = "3") int maxDevices) {
        Map<String, Object> result = new HashMap<>();

        try {
            LoginStrategy loginStrategy = LoginStrategy.valueOf(strategy);
            authenticationSuccessHandler.setLoginStrategy(loginStrategy);

            if (loginStrategy == LoginStrategy.LIMITED_DEVICES) {
                authenticationSuccessHandler.setMaxDevices(maxDevices);
            }

            result.put("success", true);
            result.put("message", "登录策略已设置为: " + loginStrategy);
            result.put("strategy", loginStrategy);
            if (loginStrategy == LoginStrategy.LIMITED_DEVICES) {
                result.put("maxDevices", maxDevices);
            }
        } catch (IllegalArgumentException e) {
            result.put("success", false);
            result.put("message", "无效的策略: " + strategy);
        }

        return result;
    }

    /**
     * 获取所有可用的登录策略
     */
    @GetMapping("/list")
    public Map<String, Object> listStrategies() {
        Map<String, Object> result = new HashMap<>();
        Map<String, String> strategies = new HashMap<>();

        strategies.put("SINGLE_DEVICE", "单端登录 - 同一账号只能在一个设备登录");
        strategies.put("MULTI_DEVICE", "多端登录 - 同一账号可以在多个设备同时登录");
        strategies.put("DEVICE_TYPE_EXCLUSIVE", "同端互斥登录 - 同类型设备只能单端在线");
        strategies.put("LIMITED_DEVICES", "限量登录 - 限制同时登录的设备数量");

        result.put("strategies", strategies);
        return result;
    }
}
