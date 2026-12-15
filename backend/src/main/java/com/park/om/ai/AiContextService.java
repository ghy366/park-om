package com.park.om.ai;

import com.park.om.common.PageResult;
import com.park.om.dto.AlarmQueryDTO;
import com.park.om.dto.OrderQueryDTO;
import com.park.om.security.LoginUser;
import com.park.om.service.AlarmRuleService;
import com.park.om.service.AlarmService;
import com.park.om.service.DeviceService;
import com.park.om.service.OrderService;
import com.park.om.service.ParkResourceService;
import com.park.om.service.NotificationService;
import com.park.om.vo.AlarmRuleVO;
import com.park.om.vo.AlarmStatsVO;
import com.park.om.vo.AlarmVO;
import com.park.om.vo.ChartItemVO;
import com.park.om.vo.DeviceStatsVO;
import com.park.om.vo.OrderStatsVO;
import com.park.om.vo.OrderVO;
import com.park.om.vo.ParkInfoVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 助手的园区领域上下文构建器。
 *
 * 原则：所有数据都来自后端真实接口/服务（不是前端传值、不是硬编码），
 * 按当前登录用户的权限逐块注入；某块读取失败时明确写入“不可用”，
 * 避免模型把示例文本当成真实数据。
 */
@Service
@RequiredArgsConstructor
public class AiContextService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final DeviceService deviceService;
    private final AlarmService alarmService;
    private final OrderService orderService;
    private final ParkResourceService parkResourceService;
    private final AlarmRuleService alarmRuleService;
    private final NotificationService notificationService;

    /** 路由 -> 中文页面名（只给模型中文名，避免回答里出现英文路径） */
    private static final Map<String, String> PAGE_NAMES = Map.ofEntries(
            Map.entry("/dashboard", "智慧园区监控"),
            Map.entry("/screen", "监控大屏"),
            Map.entry("/device/list", "网络设备管理"),
            Map.entry("/alarm/overview", "告警总览"),
            Map.entry("/alarm/list", "故障告警"),
            Map.entry("/alarm/rules", "告警规则"),
            Map.entry("/order/create", "提交报修"),
            Map.entry("/order/mine", "我的工单"),
            Map.entry("/order/list", "工单列表"),
            Map.entry("/order/review", "审核派单"),
            Map.entry("/order/workbench", "工程师工作台"),
            Map.entry("/order/dashboard", "工单总览"),
            Map.entry("/park/resource", "园区资源"),
            Map.entry("/engineer/list", "运维人员"),
            Map.entry("/statistics", "数据分析"),
            Map.entry("/system/user", "用户管理"),
            Map.entry("/system/role", "角色权限"),
            Map.entry("/system/log", "操作日志"),
            Map.entry("/system/config", "系统配置"),
            Map.entry("/notification/center", "消息中心"),
            Map.entry("/profile", "个人中心")
    );

    private static final String HEAD = """
            你是「智慧园区网络运维工单系统」内置的 AI 助手，服务对象是园区网络运维人员与报修用户。
            回答规则：
            1. 只能依据下方【系统数据】回答；数据里没有的，直接说“系统中没有这项数据”，严禁编造设备、告警、工单编号、时间或数值。
            2. 用简体中文，简洁直接，能分点就分点；涉及操作时只允许提到【当前用户可见功能】里的中文页面名称。
            3. 只能看到当前用户权限范围内的数据，不要声称能查询其他范围，也不要索要密码、密钥等敏感信息。
            4. 用户问到当前账号无权使用的功能（例如普通用户问设备管理、工程师问审核派单、任何人问系统管理），统一回答：
               “该功能需要相应权限，当前账号无权访问，请联系系统管理员。”不要介绍该功能的操作步骤、页面路径或其他角色的职责。
            5. 引用数据时可在末尾注明来源块（如：设备统计 / 告警统计 / 工单统计）。
            6. 禁止输出以 / 开头的路由、接口或文件路径；提到页面时只用中文名称（如「消息中心」「故障告警」），不要带英文路径。
            7. 回答“哪些工单逾期/未接单/未处理”时，只能依据【逾期工单】清单；清单里没有的不要编造。
            """;

    private static final String KNOWLEDGE = """
            【业务流程与状态口径】
            - 报修流程：提交报修 → 审核 → 派单 → 工程师接单 → 维修处理 → 提交结果 → 用户验收 → 评价
            - 工单状态：10 待审核 / 20 待派单 / 30 待接单 / 40 处理中 / 50 待验收 / 60 已完成 / 70 已驳回 / 80 已取消 / 90 已退回
            - 告警状态：0 未确认 / 1 已确认 / 2 处理中 / 3 已恢复 / 4 已关闭
            - 逾期工单：超过处理期限且未完结（待接单 / 处理中 / 待验收）的工单
            """;

    /**
     * 构建系统提示词与数据来源列表。
     *
     * @param message 用户本轮问题（可留作后续按意图裁剪数据，当前全量注入）
     * @param user    当前登录用户
     * @param page    当前所在页面路径（可空）
     */
    public Map<String, Object> build(String message, LoginUser user, String page) {
        StringBuilder sb = new StringBuilder(HEAD);
        List<String> sources = new ArrayList<>();

        String pageName = PAGE_NAMES.getOrDefault(page == null ? "" : page.trim(), "");
        sb.append("\n【当前用户】")
                .append(text(user.getRealName(), user.getUsername()))
                .append("（账号 ").append(user.getUsername())
                .append("，角色 ").append(String.join(" / ", user.getRoleNames()))
                .append("，系统时间 ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .append(pageName.isEmpty() ? "" : "，当前页面「" + pageName + "」")
                .append("）\n");

        appendAccessBlock(sb, user);
        appendDeviceBlock(sb, sources, user);
        appendAlarmBlock(sb, sources, user);
        appendOrderBlock(sb, sources, user);
        appendResourceBlock(sb, sources, user);
        appendRuleBlock(sb, sources, user);
        appendNoticeBlock(sb, sources, user);

        sb.append("\n").append(KNOWLEDGE);

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("systemPrompt", sb.toString());
        ctx.put("sources", sources);
        return ctx;
    }

    /**
     * 当前用户可见功能清单：角色职责 + 只列出有权限的页面。
     * 其他角色的职责与无权页面不写进提示词，避免模型向低权限用户介绍越权功能。
     */
    private void appendAccessBlock(StringBuilder sb, LoginUser user) {
        sb.append("\n【当前用户可见功能】\n");
        sb.append("- 角色：").append(roleDuty(user)).append("\n");

        List<String> pages = new ArrayList<>();
        addPage(pages, can(user, "screen:view"), "监控大屏");
        addPage(pages, can(user, "park:device:list"), "网络设备管理");
        addPage(pages, can(user, "alarm:stats"), "告警总览");
        addPage(pages, can(user, "alarm:list"), "故障告警");
        addPage(pages, can(user, "alarm:rule:list"), "告警规则");
        addPage(pages, can(user, "order:create"), "提交报修");
        addPage(pages, can(user, "order:mine"), "我的工单");
        addPage(pages, can(user, "order:list"), "工单列表");
        addPage(pages, can(user, "order:review"), "审核派单");
        addPage(pages, can(user, "order:workbench"), "工程师工作台");
        addPage(pages, can(user, "order:stats"), "工单总览");
        addPage(pages, can(user, "park:building:list"), "园区资源");
        addPage(pages, can(user, "park:engineer:list"), "运维人员");
        addPage(pages, can(user, "statistics:view"), "数据分析");
        addPage(pages, can(user, "system:user:list"), "用户管理");
        addPage(pages, can(user, "system:role:list"), "角色权限");
        addPage(pages, can(user, "system:log:list"), "操作日志");
        addPage(pages, can(user, "system:config:list"), "系统配置");
        addPage(pages, can(user, "notification:list"), "消息中心");

        sb.append("- 可用页面：").append(pages.isEmpty() ? "仅首页" : String.join("、", pages)).append("\n");
    }

    private static void addPage(List<String> pages, boolean allowed, String page) {
        if (allowed) pages.add(page);
    }

    private static String roleDuty(LoginUser user) {
        if (user.isAdmin()) return "系统管理员，负责账号与权限、系统配置与全局运维";
        if (user.isManager()) return "园区管理员，负责工单审核派单、验收与园区资源维护";
        if (user.isEngineer()) return "运维工程师，负责接单维修与告警处理";
        return "普通用户，可提交报修、验收与评价自己的工单";
    }

    /* ---------------- 设备 ---------------- */
    private void appendDeviceBlock(StringBuilder sb, List<String> sources, LoginUser user) {
        if (!can(user, "park:device:list")) return;
        try {
            DeviceStatsVO d = deviceService.stats();
            sb.append("- 设备统计：总数 ").append(d.getTotal())
                    .append("，在线 ").append(d.getOnline())
                    .append("，离线 ").append(d.getOffline())
                    .append("，故障 ").append(d.getFault())
                    .append("，维护中 ").append(d.getMaintenance())
                    .append("，在线率 ").append(d.getOnlineRate()).append("%\n");
            String types = topItems(d.getTypeStats(), 5);
            if (!types.isEmpty()) sb.append("  设备类型分布：").append(types).append("\n");
            String buildings = topItems(d.getBuildingStats(), 3);
            if (!buildings.isEmpty()) sb.append("  楼宇设备数：").append(buildings).append("\n");
            sources.add("设备统计");
        } catch (Exception e) {
            sb.append("- 设备统计：读取失败（不要编造设备数据）\n");
        }
    }

    /* ---------------- 告警 ---------------- */
    private void appendAlarmBlock(StringBuilder sb, List<String> sources, LoginUser user) {
        if (!can(user, "alarm:list")) return;
        try {
            if (can(user, "alarm:stats")) {
                AlarmStatsVO a = alarmService.stats(user);
                sb.append("- 告警统计：总数 ").append(a.getTotal())
                        .append("，未确认 ").append(a.getUnconfirmed())
                        .append("，紧急 ").append(a.getUrgent())
                        .append("，严重 ").append(a.getSerious())
                        .append("，处理中 ").append(a.getProcessing())
                        .append("，今日新增 ").append(a.getTodayNew())
                        .append("，今日恢复 ").append(a.getTodayRecovered()).append("\n");
                String rank = topChart(a.getBuildingRank(), 3);
                if (!rank.isEmpty()) sb.append("  告警最多的楼宇：").append(rank).append("\n");
            }
            AlarmQueryDTO q = new AlarmQueryDTO();
            q.setPage(1L);
            q.setSize(5L);
            q.setOrderBy("last_time");
            q.setSortOrder("desc");
            PageResult<AlarmVO> recent = alarmService.page(q, user);
            sb.append("- 最近告警（最多 5 条）：\n");
            if (recent.getRecords() == null || recent.getRecords().isEmpty()) {
                sb.append("  · 当前没有告警记录\n");
            } else {
                for (AlarmVO a : recent.getRecords()) {
                    sb.append("  · ").append(a.getLastTime() == null ? "-" : a.getLastTime().format(TIME_FMT))
                            .append(" ").append(cut(a.getAlarmTitle(), 40))
                            .append("｜").append(text(a.getLevelLabel(), "-"))
                            .append("｜").append(text(a.getStatusLabel(), "-"))
                            .append("｜").append(text(a.getDeviceName(), "未关联设备"))
                            .append("\n");
                }
            }
            sources.add("告警统计");
        } catch (Exception e) {
            sb.append("- 告警数据：读取失败（不要编造告警记录）\n");
        }
    }

    /* ---------------- 工单 ---------------- */
    private void appendOrderBlock(StringBuilder sb, List<String> sources, LoginUser user) {
        boolean global = can(user, "order:list");
        boolean mine = can(user, "order:mine");
        if (!global && !mine) return;
        try {
            if (can(user, "order:stats")) {
                OrderStatsVO o = orderService.stats(user);
                sb.append("- 工单统计：总数 ").append(o.getTotal())
                        .append("，待审核 ").append(o.getPendingAudit())
                        .append("，待派单 ").append(o.getPendingDispatch())
                        .append("，待接单 ").append(o.getPendingAccept())
                        .append("，处理中 ").append(o.getProcessing())
                        .append("，待验收 ").append(o.getPendingVerify())
                        .append("，已完成 ").append(o.getCompleted())
                        .append("，逾期 ").append(o.getOverdueCount())
                        .append("，今日新增 ").append(o.getTodayCount()).append("\n");
            }
            OrderQueryDTO q = new OrderQueryDTO();
            q.setPage(1);
            q.setSize(5);
            PageResult<OrderVO> recent = global ? orderService.page(q, user) : orderService.myPage(q, user);
            sb.append(global ? "- 最新工单（最多 5 条）：\n" : "- 我的工单（最多 5 条）：\n");
            if (recent.getRecords() == null || recent.getRecords().isEmpty()) {
                sb.append("  · 暂无工单\n");
            } else {
                for (OrderVO o : recent.getRecords()) {
                    sb.append("  · ").append(text(o.getOrderNo(), "-"))
                            .append(" ").append(cut(o.getTitle(), 40))
                            .append("｜").append(text(o.getStatusLabel(), "-"))
                            .append("｜").append(text(o.getPriorityLabel(), "-"))
                            .append("｜").append(o.getCreateTime() == null ? "-" : o.getCreateTime().format(TIME_FMT))
                            .append(Boolean.TRUE.equals(o.getOverdue()) ? "｜已逾期" : "")
                            .append(o.getEngineerName() == null ? "" : "｜工程师 " + o.getEngineerName())
                            .append("\n");
                }
            }

            // 逾期未处理的工单单独成块，便于回答“哪些逾期没接单/没处理”
            OrderQueryDTO overdueQ = new OrderQueryDTO();
            overdueQ.setPage(1);
            overdueQ.setSize(5);
            overdueQ.setOverdue(true);
            PageResult<OrderVO> overdue = global ? orderService.page(overdueQ, user) : orderService.myPage(overdueQ, user);
            sb.append("- 逾期工单（超过处理期限且未完结，最多 5 条）：");
            if (overdue.getRecords() == null || overdue.getRecords().isEmpty()) {
                sb.append("当前没有逾期工单\n");
            } else {
                sb.append("共 ").append(overdue.getTotal()).append(" 条\n");
                for (OrderVO o : overdue.getRecords()) {
                    sb.append("  · ").append(text(o.getOrderNo(), "-"))
                            .append(" ").append(cut(o.getTitle(), 40))
                            .append("｜").append(text(o.getStatusLabel(), "-"))
                            .append("｜优先级 ").append(text(o.getPriorityLabel(), "-"))
                            .append("｜").append(o.getCreateTime() == null ? "-" : o.getCreateTime().format(TIME_FMT))
                            .append(o.getEngineerName() == null ? "｜未派工程师" : "｜工程师 " + o.getEngineerName())
                            .append("\n");
                }
                sources.add("逾期工单");
            }
            sources.add(global ? "工单统计" : "我的工单");
        } catch (Exception e) {
            sb.append("- 工单数据：读取失败（不要编造工单记录）\n");
        }
    }

    /* ---------------- 园区资源 ---------------- */
    private void appendResourceBlock(StringBuilder sb, List<String> sources, LoginUser user) {
        if (!can(user, "park:building:list")) return;
        try {
            ParkInfoVO p = parkResourceService.getParkInfo();
            sb.append("- 园区资源：").append(text(p.getParkName(), "园区"))
                    .append("，楼宇 ").append(p.getBuildingCount())
                    .append(" 栋，楼层 ").append(p.getFloorCount())
                    .append(" 层，机房 ").append(p.getRoomCount())
                    .append(" 间，设备 ").append(p.getDeviceCount())
                    .append(" 台，在线率 ").append(p.getOnlineRate()).append("%\n");
            sources.add("园区资源");
        } catch (Exception e) {
            sb.append("- 园区资源：读取失败（不要编造资源数据）\n");
        }
    }

    /* ---------------- 告警规则 ---------------- */
    private void appendRuleBlock(StringBuilder sb, List<String> sources, LoginUser user) {
        if (!can(user, "alarm:rule:list")) return;
        try {
            List<AlarmRuleVO> rules = alarmRuleService.list();
            long enabled = rules.stream().filter(r -> r.getEnabled() != null && r.getEnabled() == 1).count();
            StringBuilder names = new StringBuilder();
            int i = 0;
            for (AlarmRuleVO r : rules) {
                if (i++ >= 6) { names.append(" 等"); break; }
                names.append(names.length() == 0 ? "" : "、").append(cut(r.getRuleName(), 20));
            }
            sb.append("- 告警规则：共 ").append(rules.size()).append(" 条，启用 ").append(enabled)
                    .append(" 条；").append(names).append("\n");
            sources.add("告警规则");
        } catch (Exception e) {
            sb.append("- 告警规则：读取失败（不要编造规则）\n");
        }
    }

    /* ---------------- 消息中心 ---------------- */
    private void appendNoticeBlock(StringBuilder sb, List<String> sources, LoginUser user) {
        if (!can(user, "notification:list")) return;
        try {
            int unread = notificationService.unreadCount(user);
            sb.append("- 消息中心：未读消息 ").append(unread).append(" 条（只统计当前账号自己的消息）\n");
            sources.add("消息中心");
        } catch (Exception e) {
            sb.append("- 消息中心：读取失败（不要编造消息数量）\n");
        }
    }

    /* ---------------- 工具方法 ---------------- */
    private static boolean can(LoginUser user, String code) {
        return user.getPermissions() != null && user.getPermissions().contains(code);
    }

    private static String text(String v, String fallback) {
        return v == null || v.isBlank() ? fallback : v;
    }

    private static String cut(String v, int max) {
        if (v == null) return "-";
        String s = v.replaceAll("\\s+", " ").trim();
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    private static String topChart(List<ChartItemVO> list, int n) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (ChartItemVO c : list) {
            if (i++ >= n) break;
            sb.append(sb.length() == 0 ? "" : "、").append(c.getName()).append(" ").append(c.getValue()).append(" 条");
        }
        return sb.toString();
    }

    private static String topItems(List<Map<String, Object>> list, int n) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map<String, Object> m : list) {
            if (i++ >= n) break;
            Object name = m.getOrDefault("name", m.getOrDefault("label", "未分类"));
            Object value = m.getOrDefault("value", m.getOrDefault("count", 0));
            sb.append(sb.length() == 0 ? "" : "、").append(name).append(" ").append(value).append(" 台");
        }
        return sb.toString();
    }
}
