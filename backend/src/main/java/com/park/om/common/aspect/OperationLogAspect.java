package com.park.om.common.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.park.om.common.annotation.OpLog;
import com.park.om.common.util.WebUtils;
import com.park.om.entity.OperationLog;
import com.park.om.mapper.OperationLogMapper;
import com.park.om.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.Arrays;

/**a
 * 操作日志切面：记录重要业务操作，写日志失败不影响主流程
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final OperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint joinPoint, OpLog opLog) throws Throwable {
        long start = System.currentTimeMillis();
        Object result;
        try {
            result = joinPoint.proceed();
        } catch (Throwable throwable) {
            saveLog(joinPoint, opLog, start, 0, throwable.getMessage());
            throw throwable;
        }
        saveLog(joinPoint, opLog, start, 1, null);
        return result;
    }

    private void saveLog(ProceedingJoinPoint joinPoint, OpLog opLog, long start, int status, String errorMsg) {
        try {
            OperationLog entity = new OperationLog();
            entity.setModule(opLog.module());
            entity.setOperation(opLog.operation());
            entity.setStatus(status);
            entity.setErrorMsg(errorMsg == null ? null : truncate(errorMsg, 900));
            entity.setCostTime(System.currentTimeMillis() - start);
            entity.setCreateTime(LocalDateTime.now());

            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof LoginUser loginUser) {
                entity.setUserId(loginUser.getUserId());
                entity.setUsername(loginUser.getUsername());
                entity.setRealName(loginUser.getRealName());
            }

            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                entity.setRequestMethod(request.getMethod());
                entity.setRequestUrl(truncate(request.getRequestURI(), 250));
                entity.setIp(WebUtils.getIp(request));
            }

            String params = Arrays.stream(joinPoint.getArgs())
                    .filter(arg -> !(arg instanceof HttpServletRequest))
                    .map(this::toJson)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            entity.setRequestParam(truncate(maskSensitive(params), 2000));

            operationLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("写入操作日志失败: {}", e.getMessage());
        }
    }

    private String toJson(Object arg) {
        try {
            return objectMapper.writeValueAsString(arg);
        } catch (Exception e) {
            return String.valueOf(arg);
        }
    }

    /** 脱敏：密码字段统一替换 */
    private String maskSensitive(String text) {
        if (text == null) {
            return null;
        }
        return text.replaceAll("(\"(?:password|oldPassword|newPassword)\"\\s*:\\s*)\"[^\"]*\"", "$1\"***\"");
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
