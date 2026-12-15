package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.NotifyType;
import com.park.om.common.exception.BusinessException;
import com.park.om.config.websocket.NotificationWebSocketHandler;
import com.park.om.dto.NotificationQueryDTO;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.NotificationMessage;
import com.park.om.mapper.NotificationMapper;
import com.park.om.mapper.SysUserMapper;
import com.park.om.security.LoginUser;
import com.park.om.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 通知消息：DB 是可靠来源，WebSocket 只负责实时提醒。
 * send() 先落库再推送，推送异常被吞掉并记录日志，绝不影响告警入库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final NotificationWebSocketHandler wsHandler;
    private final SysUserMapper userMapper;

    /** 落库 + 尽力推送 */
    public NotificationMessage send(Long userId, NotifyType type, String title, String content,
                                    Long alarmId, Long orderId, boolean isMock) {
        if (userId == null) return null;
        NotificationMessage msg = new NotificationMessage();
        msg.setUserId(userId);
        msg.setNotifyType(type.name());
        msg.setTitle(truncate(title, 120));
        msg.setContent(truncate(content, 500));
        msg.setAlarmId(alarmId);
        msg.setOrderId(orderId);
        msg.setIsRead(0);
        msg.setIsMock(isMock ? 1 : 0);
        msg.setCreateTime(LocalDateTime.now());
        msg.setDeleted(0);
        notificationMapper.insert(msg);
        pushQuietly(userId, toVO(msg));
        return msg;
    }

    /** 按角色推送管理类通知（同一用户去重） */
    public int sendToRoles(List<String> roles, NotifyType type, String title, String content,
                           Long alarmId, Long orderId, boolean isMock) {
        Set<Long> ids = new LinkedHashSet<>();
        for (String role : roles) {
            try { ids.addAll(userMapper.selectUserIdsByRole(role)); }
            catch (Exception e) { log.warn("[NOTIFY] 查询角色 {} 用户失败：{}", role, e.getMessage()); }
        }
        for (Long id : ids) send(id, type, title, content, alarmId, orderId, isMock);
        return ids.size();
    }

    /** 新告警：管理类通知给 ADMIN/MANAGER；紧急告警额外通知全部启用用户 */
    public void notifyNewAlarm(DeviceAlarm alarm) {
        boolean mock = Integer.valueOf(1).equals(alarm.getIsMock());
        String suffix = mock ? "【MOCK 模拟数据】" : "";
        String title = suffix + "新告警：" + alarm.getAlarmTitle();
        String content = alarm.getDeviceName() + " · " + com.park.om.common.enums.AlarmLevel.labelOf(alarm.getAlarmLevel())
                + " · " + alarm.getAlarmNo();
        sendToRoles(List.of("ADMIN", "MANAGER"), NotifyType.NEW_ALARM, title, content,
                alarm.getId(), alarm.getOrderId(), mock);
        if (alarm.getAlarmLevel() != null && alarm.getAlarmLevel() == 1) {
            for (Long id : userMapper.selectEnabledUserIds()) {
                send(id, NotifyType.URGENT_ALARM, suffix + "紧急告警：" + alarm.getAlarmTitle(),
                        content, alarm.getId(), alarm.getOrderId(), mock);
            }
        }
    }

    public void notifyAlarmRecover(DeviceAlarm alarm) {
        boolean mock = Integer.valueOf(1).equals(alarm.getIsMock());
        String content = alarm.getDeviceName() + " · " + alarm.getAlarmNo() + " 已由 MOCK 监控检测恢复";
        sendToRoles(List.of("ADMIN", "MANAGER"), NotifyType.ALARM_RECOVER,
                "告警恢复：" + alarm.getAlarmTitle(), content, alarm.getId(), alarm.getOrderId(), mock);
    }

    public PageResult<NotificationVO> page(NotificationQueryDTO dto, LoginUser user) {
        long page = dto.getPage() == null || dto.getPage() < 1 ? 1 : dto.getPage();
        long size = dto.getSize() == null || dto.getSize() < 1 || dto.getSize() > 100 ? 10 : dto.getSize();
        LambdaQueryWrapper<NotificationMessage> q = new LambdaQueryWrapper<>();
        // 强制限定当前用户，杜绝改参数读取他人消息
        q.eq(NotificationMessage::getUserId, user.getUserId());
        if (StringUtils.hasText(dto.getNotifyType())) q.eq(NotificationMessage::getNotifyType, dto.getNotifyType());
        if (dto.getIsRead() != null) q.eq(NotificationMessage::getIsRead, dto.getIsRead());
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            q.and(w -> w.like(NotificationMessage::getTitle, kw).or().like(NotificationMessage::getContent, kw));
        }
        q.orderByDesc(NotificationMessage::getId);
        IPage<NotificationMessage> p = notificationMapper.selectPage(new Page<>(page, size), q);
        List<NotificationVO> list = p.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(p, list);
    }

    public int unreadCount(LoginUser user) {
        return notificationMapper.countUnread(user.getUserId());
    }

    public void read(Long id, LoginUser user) {
        NotificationMessage msg = notificationMapper.selectById(id);
        if (msg == null) throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "消息不存在");
        if (!user.getUserId().equals(msg.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能阅读自己的消息");
        }
        notificationMapper.markRead(id, user.getUserId());
    }

    public int readAll(LoginUser user) {
        return notificationMapper.markAllRead(user.getUserId());
    }

    public void delete(Long id, LoginUser user) {
        NotificationMessage msg = notificationMapper.selectById(id);
        if (msg == null) throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "消息不存在");
        if (!user.getUserId().equals(msg.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能删除自己的消息");
        }
        notificationMapper.deleteById(id);
    }

    public NotificationVO toVO(NotificationMessage m) {
        NotificationVO vo = new NotificationVO();
        BeanUtils.copyProperties(m, vo);
        try { vo.setTypeLabel(NotifyType.valueOf(m.getNotifyType()).getLabel()); }
        catch (Exception ignored) { vo.setTypeLabel(m.getNotifyType()); }
        return vo;
    }

    private void pushQuietly(Long userId, NotificationVO vo) {
        try {
            wsHandler.pushToUser(userId, Map.of("type", "NOTIFICATION", "data", vo));
        } catch (Exception e) {
            log.warn("[NOTIFY] WebSocket 推送失败（消息已入库）：{}", e.getMessage());
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}
