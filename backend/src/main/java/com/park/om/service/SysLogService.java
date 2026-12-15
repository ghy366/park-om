package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.dto.LogQueryDTO;
import com.park.om.entity.LoginLog;
import com.park.om.entity.OperationLog;
import com.park.om.mapper.LoginLogMapper;
import com.park.om.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 日志查询服务：操作日志 + 登录日志
 */
@Service
@RequiredArgsConstructor
public class SysLogService {

    private final OperationLogMapper operationLogMapper;
    private final LoginLogMapper loginLogMapper;

    /**
     * 操作日志分页
     */
    public PageResult<OperationLog> operationPage(LogQueryDTO q) {
        LocalDateTime start = parseStart(q.getStartDate());
        LocalDateTime end = parseEnd(q.getEndDate());
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<OperationLog>()
                .eq(StringUtils.hasText(q.getModule()), OperationLog::getModule, q.getModule())
                .and(StringUtils.hasText(q.getKeyword()), w -> w
                        .like(OperationLog::getUsername, q.getKeyword())
                        .or().like(OperationLog::getRealName, q.getKeyword()))
                .eq(q.getStatus() != null, OperationLog::getStatus, q.getStatus())
                .ge(start != null, OperationLog::getCreateTime, start)
                .le(end != null, OperationLog::getCreateTime, end)
                .orderByDesc(OperationLog::getCreateTime);
        Page<OperationLog> page = operationLogMapper.selectPage(Page.of(q.getPage(), q.getSize()), wrapper);
        return PageResult.of(page);
    }

    /**
     * 登录日志分页
     */
    public PageResult<LoginLog> loginPage(LogQueryDTO q) {
        LocalDateTime start = parseStart(q.getStartDate());
        LocalDateTime end = parseEnd(q.getEndDate());
        LambdaQueryWrapper<LoginLog> wrapper = new LambdaQueryWrapper<LoginLog>()
                .and(StringUtils.hasText(q.getKeyword()), w -> w
                        .like(LoginLog::getUsername, q.getKeyword()))
                .eq(q.getStatus() != null, LoginLog::getStatus, q.getStatus())
                .ge(start != null, LoginLog::getLoginTime, start)
                .le(end != null, LoginLog::getLoginTime, end)
                .orderByDesc(LoginLog::getLoginTime);
        Page<LoginLog> page = loginLogMapper.selectPage(Page.of(q.getPage(), q.getSize()), wrapper);
        return PageResult.of(page);
    }

    /** 日期串可能为空，先判空再解析（条件参数会被提前求值，不能塞进条件里） */
    private LocalDateTime parseStart(String date) {
        return StringUtils.hasText(date) ? LocalDate.parse(date).atStartOfDay() : null;
    }

    private LocalDateTime parseEnd(String date) {
        return StringUtils.hasText(date) ? LocalDate.parse(date).atTime(23, 59, 59) : null;
    }
}
