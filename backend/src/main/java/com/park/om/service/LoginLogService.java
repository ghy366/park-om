package com.park.om.service;

import com.park.om.common.util.WebUtils;
import com.park.om.entity.LoginLog;
import com.park.om.mapper.LoginLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 登录日志服务
 * <p>
 * 使用独立事务（REQUIRES_NEW）：登录失败时业务事务会回滚，但失败日志必须落库，
 * 否则「密码错误 / 账号禁用」这类审计记录全部丢失。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLogService {

    private final LoginLogMapper loginLogMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void record(String username, Long userId, String ip, String userAgent, int status, String msg) {
        try {
            LoginLog loginLog = new LoginLog();
            loginLog.setUserId(userId);
            loginLog.setUsername(username);
            loginLog.setIp(ip);
            loginLog.setBrowser(WebUtils.getBrowser(userAgent));
            loginLog.setOs(WebUtils.getOs(userAgent));
            loginLog.setStatus(status);
            loginLog.setMsg(msg);
            loginLog.setLoginTime(LocalDateTime.now());
            loginLogMapper.insert(loginLog);
        } catch (Exception e) {
            log.warn("写入登录日志失败: {}", e.getMessage());
        }
    }
}
