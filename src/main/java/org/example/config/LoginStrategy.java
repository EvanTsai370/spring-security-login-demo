package org.example.config;

/**
 * 登录策略枚举
 */
public enum LoginStrategy {
    /**
     * 单端登录 - 同一账号只能在一个设备登录
     */
    SINGLE_DEVICE,

    /**
     * 多端登录 - 同一账号可以在多个设备同时登录
     */
    MULTI_DEVICE,

    /**
     * 同端互斥登录 - 同类型设备只能单端在线，不同类型设备可同时在线
     */
    DEVICE_TYPE_EXCLUSIVE,

    /**
     * 限量登录 - 限制同时登录的设备数量
     */
    LIMITED_DEVICES
}
