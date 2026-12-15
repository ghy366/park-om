package com.park.om.common.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * 网络设备状态统一枚举
 * 与 network_device.status 存储值一一对应，禁止在业务代码里散写魔法数字
 */
@Getter
public enum DeviceStatus {

    OFFLINE(0, "离线"),
    ONLINE(1, "在线"),
    FAULT(2, "故障"),
    MAINTENANCE(3, "维护中");

    private final Integer code;
    private final String label;

    DeviceStatus(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DeviceStatus of(Integer code) {
        return Arrays.stream(values())
                .filter(s -> s.code.equals(code))
                .findFirst()
                .orElse(null);
    }

    public static String labelOf(Integer code) {
        DeviceStatus status = of(code);
        return status == null ? "未知" : status.getLabel();
    }

    public static boolean isValid(Integer code) {
        return of(code) != null;
    }
}
