package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.MetricKey;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.AlarmRuleDTO;
import com.park.om.entity.AlarmRule;
import com.park.om.mapper.AlarmRuleMapper;
import com.park.om.security.LoginUser;
import com.park.om.vo.AlarmRuleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 告警规则 CRUD + 启用停用；规则缓存避免每个采集周期反复查库 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmRuleService {

    private final AlarmRuleMapper ruleMapper;
    private volatile List<AlarmRule> enabledCache = new ArrayList<>();
    private volatile long cacheTime = 0L;
    private static final long CACHE_TTL = 5000L;

    private static final Set<String> OPS = Set.of(">=", "<=", "=", ">", "<");

    public List<AlarmRuleVO> list() {
        List<AlarmRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<AlarmRule>()
                .orderByAsc(AlarmRule::getId));
        return rules.stream().map(this::toVO).toList();
    }

    /** 规则执行使用短 TTL 缓存，修改后立即失效 */
    public List<AlarmRule> getEnabled() {
        long now = System.currentTimeMillis();
        if (now - cacheTime > CACHE_TTL) {
            synchronized (this) {
                if (System.currentTimeMillis() - cacheTime > CACHE_TTL) {
                    enabledCache = new ArrayList<>(ruleMapper.selectEnabled());
                    cacheTime = System.currentTimeMillis();
                }
            }
        }
        return enabledCache;
    }

    private void invalidate() { cacheTime = 0L; }

    @Transactional(rollbackFor = Exception.class)
    public Long create(AlarmRuleDTO dto, LoginUser user) {
        validate(dto);
        AlarmRule rule = new AlarmRule();
        BeanUtils.copyProperties(dto, rule);
        rule.setId(null);
        rule.setRuleCode("RULE_CUSTOM_" + System.currentTimeMillis() % 100000000L + "_" + user.getUserId());
        rule.setCreateBy(user.getRealName());
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateTime(LocalDateTime.now());
        rule.setDeleted(0);
        if (rule.getEnabled() == null) rule.setEnabled(1);
        ruleMapper.insert(rule);
        invalidate();
        log.info("[ALARM-RULE] 新增规则 {} by {}", rule.getRuleName(), user.getUsername());
        return rule.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, AlarmRuleDTO dto, LoginUser user) {
        validate(dto);
        AlarmRule rule = require(id);
        rule.setRuleName(dto.getRuleName());
        rule.setMonitorScope(dto.getMonitorScope());
        rule.setScopeIds(dto.getScopeIds());
        rule.setAlarmType(dto.getAlarmType());
        rule.setAlarmLevel(dto.getAlarmLevel());
        rule.setMetricKey(dto.getMetricKey());
        rule.setThresholdValue(dto.getThresholdValue());
        rule.setThresholdOp(dto.getThresholdOp());
        rule.setDurationCount(dto.getDurationCount());
        rule.setRecoverCount(dto.getRecoverCount());
        rule.setEnabled(dto.getEnabled());
        rule.setRuleDesc(dto.getRuleDesc());
        rule.setUpdateTime(LocalDateTime.now());
        ruleMapper.updateById(rule);
        invalidate();
        log.info("[ALARM-RULE] 修改规则 {} by {}", id, user.getUsername());
    }

    @Transactional(rollbackFor = Exception.class)
    public void enable(Long id, Integer enabled, LoginUser user) {
        if (enabled == null || (enabled != 0 && enabled != 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "启用状态只能是 0 或 1");
        }
        AlarmRule rule = require(id);
        rule.setEnabled(enabled);
        rule.setUpdateTime(LocalDateTime.now());
        ruleMapper.updateById(rule);
        invalidate();
        log.info("[ALARM-RULE] 规则 {} {} by {}", id, enabled == 1 ? "启用" : "停用", user.getUsername());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, LoginUser user) {
        require(id);
        ruleMapper.deleteById(id);
        invalidate();
        log.info("[ALARM-RULE] 删除规则 {} by {}", id, user.getUsername());
    }

    public AlarmRule require(Long id) {
        AlarmRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "告警规则不存在");
        }
        return rule;
    }

    private void validate(AlarmRuleDTO dto) {
        if (MetricKey.of(dto.getMetricKey()) == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的监控指标: " + dto.getMetricKey());
        }
        if (!OPS.contains(dto.getThresholdOp())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "不支持的比较符: " + dto.getThresholdOp());
        }
        if (dto.getAlarmType() == null || dto.getAlarmType() < 1 || dto.getAlarmType() > 9) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "告警类型必须在 1~9 之间");
        }
        if (dto.getAlarmLevel() == null || dto.getAlarmLevel() < 1 || dto.getAlarmLevel() > 4) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "告警等级必须在 1~4 之间");
        }
        if (dto.getMonitorScope() == null || dto.getMonitorScope() < 1 || dto.getMonitorScope() > 3) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "监控对象必须在 1~3 之间");
        }
        if (!StringUtils.hasText(dto.getRuleName())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "规则名称不能为空");
        }
    }

    public AlarmRuleVO toVO(AlarmRule r) {
        AlarmRuleVO vo = new AlarmRuleVO();
        BeanUtils.copyProperties(r, vo);
        vo.setTypeLabel(com.park.om.common.enums.AlarmType.labelOf(r.getAlarmType()));
        vo.setLevelLabel(com.park.om.common.enums.AlarmLevel.labelOf(r.getAlarmLevel()));
        MetricKey key = MetricKey.of(r.getMetricKey());
        vo.setMetricLabel(key == null ? r.getMetricKey() : key.getLabel());
        vo.setScopeLabel(switch (r.getMonitorScope() == null ? 1 : r.getMonitorScope()) {
            case 2 -> "指定设备";
            case 3 -> "指定楼宇";
            default -> "全部设备";
        });
        return vo;
    }
}
