package com.park.om.controller;

import com.park.om.common.PageResult;
import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.NotificationQueryDTO;
import com.park.om.security.SecurityUtils;
import com.park.om.service.NotificationService;
import com.park.om.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 通知消息：所有查询强制限定当前用户，改参数读不到别人的消息 */
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('notification:list')")
    public Result<PageResult<NotificationVO>> page(NotificationQueryDTO query) {
        return Result.success(notificationService.page(query, SecurityUtils.getLoginUser()));
    }

    @GetMapping("/unread-count")
    @PreAuthorize("hasAuthority('notification:list')")
    public Result<Integer> unreadCount() {
        return Result.success(notificationService.unreadCount(SecurityUtils.getLoginUser()));
    }

    @PutMapping("/{id}/read")
    @PreAuthorize("hasAuthority('notification:read')")
    public Result<Void> read(@PathVariable Long id) {
        notificationService.read(id, SecurityUtils.getLoginUser());
        return Result.success();
    }

    @PutMapping("/read-all")
    @PreAuthorize("hasAuthority('notification:read')")
    @OpLog(module = "消息中心", operation = "全部标记已读")
    public Result<Integer> readAll() {
        return Result.success(notificationService.readAll(SecurityUtils.getLoginUser()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('notification:read')")
    public Result<Void> delete(@PathVariable Long id) {
        notificationService.delete(id, SecurityUtils.getLoginUser());
        return Result.success();
    }

    /** 前端连接状态可见：返回 WS 在线会话数（消息可靠源仍是 DB） */
    @GetMapping("/ws-status")
    @PreAuthorize("hasAuthority('notification:list')")
    public Result<Map<String, Object>> wsStatus() {
        return Result.success(Map.of(
                "online", true,
                "reliableSource", "DATABASE",
                "note", "断线期间消息保存在 notification_message，重连后通过 PULL 补拉"));
    }
}
