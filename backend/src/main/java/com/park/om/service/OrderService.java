package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.OrderAction;
import com.park.om.common.enums.OrderPriority;
import com.park.om.common.enums.OrderStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.config.websocket.NotificationWebSocketHandler;
import com.park.om.dto.OrderAuditDTO;
import com.park.om.dto.OrderCreateDTO;
import com.park.om.dto.OrderDispatchDTO;
import com.park.om.dto.OrderEvaluateDTO;
import com.park.om.dto.OrderProcessDTO;
import com.park.om.dto.OrderQueryDTO;
import com.park.om.dto.OrderReturnDTO;
import com.park.om.dto.OrderUpdateDTO;
import com.park.om.dto.OrderVerifyDTO;
import com.park.om.entity.FaultType;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.entity.NetworkDevice;
import com.park.om.entity.OrderDispatch;
import com.park.om.entity.OrderEvaluation;
import com.park.om.entity.OrderProcess;
import com.park.om.entity.SysRole;
import com.park.om.entity.SysUser;
import com.park.om.mapper.FaultTypeMapper;
import com.park.om.mapper.MaintenanceOrderMapper;
import com.park.om.mapper.MaintenanceStaffMapper;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.mapper.OrderDispatchMapper;
import com.park.om.mapper.OrderEvaluationMapper;
import com.park.om.mapper.OrderProcessMapper;
import com.park.om.mapper.SysUserMapper;
import com.park.om.security.LoginUser;
import com.park.om.vo.EngineerOptionVO;
import com.park.om.vo.FaultTypeVO;
import com.park.om.vo.OrderDetailVO;
import com.park.om.vo.OrderDeviceOptionVO;
import com.park.om.vo.OrderProcessVO;
import com.park.om.vo.OrderSlaConfigVO;
import com.park.om.vo.OrderStatsVO;
import com.park.om.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 工单业务服务
 * <p>
 * 所有状态变更都委托给 {@link OrderStateMachine}，本类不直接写 status 字段；
 * 所有越权判断都委托给 {@link OrderPermission}，接口权限由 Controller 上的
 * {@code @PreAuthorize} 负责。三者职责不重叠。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final MaintenanceOrderMapper orderMapper;
    private final OrderDispatchMapper dispatchMapper;
    private final OrderProcessMapper processMapper;
    private final OrderEvaluationMapper evaluationMapper;
    private final FaultTypeMapper faultTypeMapper;
    private final MaintenanceStaffMapper staffMapper;
    private final NetworkDeviceMapper deviceMapper;
    private final SysUserMapper userMapper;
    private final OrderScopeService scopeService;
    private final OrderStateMachine stateMachine;
    private final OrderPermission permission;
    private final OrderAssembler assembler;
    private final OrderSlaConfigService slaConfigService;
    private final NotificationWebSocketHandler wsHandler;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    // ==================== 查询 ====================

    public PageResult<OrderVO> page(OrderQueryDTO query, LoginUser user) {
        LambdaQueryWrapper<MaintenanceOrder> wrapper = buildWrapper(query, user);
        wrapper.orderByDesc(MaintenanceOrder::getCreateTime).orderByDesc(MaintenanceOrder::getId);
        Page<MaintenanceOrder> page = orderMapper.selectPage(
                new Page<>(Math.max(1, query.getPage()), Math.min(Math.max(1, query.getSize()), 100)), wrapper);
        return PageResult.of(page, assembler.toVOList(page.getRecords(), user));
    }

    /** 我的工单：普通用户看待自己报修的，工程师看待派给自己的 */
    public PageResult<OrderVO> myPage(OrderQueryDTO query, LoginUser user) {
        if (!StringUtils.hasText(query.getScope())) {
            query.setScope(user.isEngineer() ? "accept" : "create");
        }
        return page(query, user);
    }

    public OrderDetailVO detail(Long id, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        scopeService.assertCanAccess(order, user);
        return assembler.toDetail(order, user);
    }

    public List<OrderProcessVO> history(Long id, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        scopeService.assertCanAccess(order, user);
        return processMapper.selectByOrder(id).stream().map(assembler::toProcessVO).toList();
    }

    /**
     * 工单总览统计
     * <p>管理员看全量，工程师/普通用户按各自数据范围统计。
     */
    public OrderStatsVO stats(LoginUser user) {
        OrderStatsVO vo = new OrderStatsVO();
        vo.setTotal(countWithScope(null, user));
        vo.setPendingAudit(countWithScope(OrderStatus.PENDING_AUDIT.getCode(), user));
        vo.setPendingDispatch(countWithScope(OrderStatus.PENDING_DISPATCH.getCode(), user));
        vo.setPendingAccept(countWithScope(OrderStatus.PENDING_ACCEPT.getCode(), user));
        vo.setProcessing(countWithScope(OrderStatus.PROCESSING.getCode(), user));
        vo.setPendingVerify(countWithScope(OrderStatus.PENDING_VERIFY.getCode(), user));
        vo.setCompleted(countWithScope(OrderStatus.COMPLETED.getCode(), user));
        vo.setRejected(countWithScope(OrderStatus.REJECTED.getCode(), user));
        vo.setCancelled(countWithScope(OrderStatus.CANCELLED.getCode(), user));
        vo.setReturned(countWithScope(OrderStatus.RETURNED.getCode(), user));
        vo.setClosed(vo.getRejected() + vo.getCancelled());

        if (user.isAdmin() || user.isManager()) {
            vo.setTodayCount(orderMapper.countToday());
            vo.setAvgScore(Math.round(evaluationMapper.selectAvgScore() * 10) / 10.0);
        } else {
            LambdaQueryWrapper<MaintenanceOrder> todayWrapper = new LambdaQueryWrapper<>();
            todayWrapper.ge(MaintenanceOrder::getCreateTime, LocalDate.now().atStartOfDay());
            scopeService.applyScope(todayWrapper, user);
            vo.setTodayCount(orderMapper.selectCount(todayWrapper));
            vo.setAvgScore(0);
        }
        // SLA 口径：待接单看响应期限，处理中/待验收看处理期限，四类角色都按各自数据范围统计
        vo.setOverdueCount(countOverdue(user));
        vo.setSlaWarningCount(countSlaWarning(user));
        vo.setAutoReassignCount(countAutoReassign(user));
        return vo;
    }

    /** 工程师工作台：待接单 / 处理中 / 待验收 */
    public Map<String, Object> workbench(LoginUser user) {
        if (user == null || !user.isEngineer()) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只有运维工程师可以查看看板");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pendingAccept", listByEngineer(user, OrderStatus.PENDING_ACCEPT.getCode()));
        result.put("processing", listByEngineer(user, OrderStatus.PROCESSING.getCode()));
        result.put("pendingVerify", listByEngineer(user, OrderStatus.PENDING_VERIFY.getCode()));
        result.put("pendingAcceptCount", orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                .eq(MaintenanceOrder::getEngineerId, user.getUserId())
                .eq(MaintenanceOrder::getStatus, OrderStatus.PENDING_ACCEPT.getCode())));
        result.put("processingCount", orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                .eq(MaintenanceOrder::getEngineerId, user.getUserId())
                .eq(MaintenanceOrder::getStatus, OrderStatus.PROCESSING.getCode())));
        result.put("pendingVerifyCount", orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                .eq(MaintenanceOrder::getEngineerId, user.getUserId())
                .eq(MaintenanceOrder::getStatus, OrderStatus.PENDING_VERIFY.getCode())));
        return result;
    }

    private List<OrderVO> listByEngineer(LoginUser user, Integer status) {
        LambdaQueryWrapper<MaintenanceOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MaintenanceOrder::getEngineerId, user.getUserId())
                .eq(MaintenanceOrder::getStatus, status)
                .orderByAsc(MaintenanceOrder::getPriority)
                .orderByAsc(MaintenanceOrder::getCreateTime);
        List<MaintenanceOrder> orders = orderMapper.selectList(wrapper);
        return assembler.toVOList(orders, user);
    }

    /** 可选工程师（含实时待处理工单数） */
    public List<EngineerOptionVO> engineerOptions() {
        List<EngineerOptionVO> engineers = new ArrayList<>(staffMapper.selectEngineerUsers());
        Map<Long, Long> workload = new HashMap<>();
        for (var row : orderMapper.selectEngineerWorkload()) {
            if (row.getEngineerId() != null) {
                workload.put(row.getEngineerId(), row.getPendingCount() == null ? 0L : row.getPendingCount());
            }
        }
        engineers.forEach(e -> e.setPendingCount(workload.getOrDefault(e.getEngineerId(), 0L)));
        engineers.sort(Comparator.comparingLong(e -> e.getPendingCount() == null ? 0 : e.getPendingCount()));
        return engineers;
    }

    public List<FaultTypeVO> faultTypes() {
        List<FaultType> types = faultTypeMapper.selectList(new LambdaQueryWrapper<FaultType>()
                .eq(FaultType::getStatus, 1)
                .orderByAsc(FaultType::getSort));
        return types.stream().map(t -> {
            FaultTypeVO vo = new FaultTypeVO();
            vo.setId(t.getId());
            vo.setTypeCode(t.getTypeCode());
            vo.setTypeName(t.getTypeName());
            vo.setIcon(t.getIcon());
            vo.setDescription(t.getDescription());
            vo.setSort(t.getSort());
            return vo;
        }).toList();
    }

    public List<OrderDeviceOptionVO> deviceOptions(String keyword) {
        return deviceMapper.selectOrderDeviceOptions(StringUtils.hasText(keyword) ? keyword.trim() : null);
    }

    // ==================== 业务动作 ====================

    /** 用户提交报修 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(OrderCreateDTO dto, LoginUser user) {
        FaultType type = faultTypeMapper.selectById(dto.getFaultTypeId());
        if (type == null || !Objects.equals(type.getStatus(), 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "故障类型不存在或已停用");
        }
        NetworkDevice device = deviceMapper.selectById(dto.getDeviceId());
        if (device == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "关联设备不存在或已被删除");
        }
        if (dto.getFaultTime() != null && dto.getFaultTime().isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "故障发生时间不能晚于当前时间");
        }

        LocalDateTime now = LocalDateTime.now();
        MaintenanceOrder order = new MaintenanceOrder();
        order.setOrderNo(generateOrderNo());
        order.setTitle(dto.getTitle().trim());
        order.setFaultTypeId(dto.getFaultTypeId());
        order.setFaultDesc(dto.getFaultDesc().trim());
        order.setFaultTime(dto.getFaultTime());
        order.setFaultImages(normalizeImages(dto.getFaultImages()));
        // 位置由设备档案推导，不接受前端传入，避免工单位置与设备位置不一致
        order.setDeviceId(device.getId());
        order.setBuildingId(device.getBuildingId());
        order.setFloorId(device.getFloorId());
        order.setRoomId(device.getRoomId());
        order.setPriority(OrderPriority.NORMAL.getCode());
        order.setStatus(OrderStatus.PENDING_AUDIT.getCode());
        order.setSource(1);
        order.setReporterId(user.getUserId());
        order.setReporterName(user.getRealName());
        order.setReporterPhone(StringUtils.hasText(dto.getReporterPhone()) ? dto.getReporterPhone() : user.getPhone());
        order.setEvaluated(0);
        // 报修默认按普通优先级计算处理期限；审核派单时若调整优先级会重新计算
        order.setExpectTime(slaConfigService.expectTimeFrom(
                slaConfigService.getConfig(), order.getPriority(), now));
        order.setSlaNotifyStage(0);
        order.setReassignCount(0);
        order.setCreateTime(now);
        order.setUpdateTime(now);
        order.setDeleted(0);
        orderMapper.insert(order);

        writeProcess(order.getId(), 1, user, "提交报修：" + order.getTitle(), null,
                OrderStatus.PENDING_AUDIT.getCode(), now);
        return order.getId();
    }

    /** 修改报修信息（仅待审核、仅本人） */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, OrderUpdateDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanEdit(order, user);

        FaultType type = faultTypeMapper.selectById(dto.getFaultTypeId());
        if (type == null || !Objects.equals(type.getStatus(), 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "故障类型不存在或已停用");
        }
        NetworkDevice device = deviceMapper.selectById(dto.getDeviceId());
        if (device == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "关联设备不存在或已被删除");
        }

        LambdaUpdateWrapper<MaintenanceOrder> update = new LambdaUpdateWrapper<>();
        update.eq(MaintenanceOrder::getId, id)
                .eq(MaintenanceOrder::getStatus, OrderStatus.PENDING_AUDIT.getCode())
                .set(MaintenanceOrder::getTitle, dto.getTitle().trim())
                .set(MaintenanceOrder::getFaultTypeId, dto.getFaultTypeId())
                .set(MaintenanceOrder::getFaultDesc, dto.getFaultDesc().trim())
                .set(MaintenanceOrder::getFaultTime, dto.getFaultTime())
                .set(MaintenanceOrder::getFaultImages, normalizeImages(dto.getFaultImages()))
                .set(MaintenanceOrder::getDeviceId, device.getId())
                .set(MaintenanceOrder::getBuildingId, device.getBuildingId())
                .set(MaintenanceOrder::getFloorId, device.getFloorId())
                .set(MaintenanceOrder::getRoomId, device.getRoomId())
                .set(MaintenanceOrder::getReporterPhone, dto.getReporterPhone())
                .set(MaintenanceOrder::getUpdateTime, LocalDateTime.now());
        if (orderMapper.update(null, update) == 0) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单状态已被其他操作变更，请刷新后重试");
        }
    }

    /** 用户撤销：待审核 / 待派单 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, String reason, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanCancel(order, user);
        String content = StringUtils.hasText(reason) ? "报修人撤销工单：" + reason : "报修人撤销工单";
        stateMachine.transit(order, OrderAction.CANCEL, user, content, null);
    }

    /** 管理员审核 */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, OrderAuditDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanAudit(order, user);
        boolean pass = Boolean.TRUE.equals(dto.getPass());
        if (!pass && !StringUtils.hasText(dto.getRemark())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "驳回工单必须填写驳回原因");
        }
        LocalDateTime now = LocalDateTime.now();
        OrderAction action = pass ? OrderAction.AUDIT_PASS : OrderAction.AUDIT_REJECT;
        String content = pass
                ? (StringUtils.hasText(dto.getRemark()) ? "审核通过：" + dto.getRemark() : "审核通过")
                : "审核驳回：" + dto.getRemark();
        stateMachine.transit(order, action, user, content, update -> update
                .set(MaintenanceOrder::getAuditUserId, user.getUserId())
                .set(MaintenanceOrder::getAuditTime, now)
                .set(MaintenanceOrder::getAuditRemark, dto.getRemark()));
    }

    /** 管理员派单 / 退回后重新派单 */
    @Transactional(rollbackFor = Exception.class)
    public void dispatch(Long id, OrderDispatchDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanDispatch(order, user);

        SysUser engineer = userMapper.selectById(dto.getEngineerId());
        if (engineer == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "所选工程师不存在");
        }
        if (!Objects.equals(engineer.getStatus(), 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "工程师账号已被禁用，不能派单");
        }
        if (userMapper.countEngineerRole(engineer.getId()) == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "所选用户不是运维工程师，不能派单");
        }
        if (!OrderPriority.isValid(dto.getPriority())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "优先级取值不正确");
        }
        LocalDateTime now = LocalDateTime.now();
        if (dto.getExpectTime() != null && dto.getExpectTime().isBefore(now)) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "处理期限不能早于当前时间");
        }
        // SLA：响应期限按优先级固定计算；处理期限允许管理员手动指定，未指定时按优先级自动计算
        OrderSlaConfigVO sla = slaConfigService.getConfig();
        LocalDateTime respondDeadline = now.plusMinutes(sla.respondMinutesOf(dto.getPriority()));
        LocalDateTime expectTime = dto.getExpectTime() != null
                ? dto.getExpectTime()
                : slaConfigService.expectTimeFrom(sla, dto.getPriority(), now);

        // 同一工单只允许存在一条有效派单
        boolean redispatch = Objects.equals(order.getStatus(), OrderStatus.RETURNED.getCode());
        OrderDispatch dispatch = new OrderDispatch();
        dispatch.setOrderId(id);
        dispatch.setDispatcherId(user.getUserId());
        dispatch.setDispatcherName(user.getRealName());
        dispatch.setEngineerId(engineer.getId());
        dispatch.setEngineerName(engineer.getRealName());
        dispatch.setDispatchType(redispatch ? 2 : 1);
        dispatch.setDispatchRemark(dto.getRemark());
        dispatch.setAcceptStatus(0);
        dispatch.setCreateTime(now);

        OrderAction action = redispatch ? OrderAction.REDISPATCH : OrderAction.DISPATCH;
        String content = (redispatch ? "重新派单给 " : "派单给 ") + engineer.getRealName()
                + "，优先级「" + OrderPriority.labelOf(dto.getPriority()) + "」"
                + (StringUtils.hasText(dto.getRemark()) ? "：" + dto.getRemark() : "");
        stateMachine.transit(order, action, user, content, update -> update
                .set(MaintenanceOrder::getDispatchUserId, user.getUserId())
                .set(MaintenanceOrder::getDispatchTime, now)
                .set(MaintenanceOrder::getEngineerId, engineer.getId())
                .set(MaintenanceOrder::getEngineerName, engineer.getRealName())
                .set(MaintenanceOrder::getPriority, dto.getPriority())
                .set(MaintenanceOrder::getRespondDeadline, respondDeadline)
                .set(MaintenanceOrder::getExpectTime, expectTime)
                .set(MaintenanceOrder::getSlaNotifyStage, 0));

        // 状态流转成功后再落派单记录：并发派单时失败的请求会在 transit 处抛异常回滚整笔事务，
        // 不会出现「失败方把成功方的有效派单作废」的脏数据
        dispatchMapper.invalidatePending(id);
        dispatchMapper.insert(dispatch);
    }

    /** 自动改派结果，供 SLA 扫描回写通知内容 */
    public record ReassignResult(Long engineerId, String engineerName, Long previousEngineerId) {
    }

    /**
     * SLA 超时自动改派
     * <p>
     * 由 {@link OrderSlaService} 在满足阈值时调用：
     * 待派单自动指派，待接单/处理中改派给「在线且未完结工单最少」的其他工程师，
     * 走状态机流转并写 order_process / order_dispatch 留痕。
     * 返回 null 表示未执行（状态不符、无可用工程师、无管理员账号）。
     */
    @Transactional(rollbackFor = Exception.class)
    public ReassignResult autoReassign(Long orderId, OrderSlaConfigVO cfg) {
        MaintenanceOrder order = requireOrder(orderId);
        Integer status = order.getStatus();
        boolean pendingDispatch = Objects.equals(status, OrderStatus.PENDING_DISPATCH.getCode());
        boolean pendingAccept = Objects.equals(status, OrderStatus.PENDING_ACCEPT.getCode());
        boolean processing = Objects.equals(status, OrderStatus.PROCESSING.getCode());
        if (!pendingDispatch && !pendingAccept && !processing) {
            return null;
        }

        EngineerOptionVO next = pickReassignEngineer(order.getEngineerId());
        if (next == null) {
            log.warn("[SLA] 工单 {} 无可改派的工程师，跳过自动改派", order.getOrderNo());
            return null;
        }
        LoginUser system = systemOperator();
        if (system == null) {
            log.warn("[SLA] 未找到启用状态的管理员账号，工单 {} 跳过自动改派", order.getOrderNo());
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        int priority = order.getPriority() == null ? 3 : order.getPriority();
        LocalDateTime respondDeadline = now.plusMinutes(cfg.respondMinutesOf(priority));
        // 改派后重新计时：新工程师从当前时刻获得完整的处理窗口，
        // 否则月级历史期限会让工单「刚改派就再次逾期」，下一轮扫描又立即改派
        LocalDateTime expectTime = now.plusHours(cfg.resolveHoursOf(priority));
        int reassignCount = (order.getReassignCount() == null ? 0 : order.getReassignCount()) + 1;
        Long previousEngineerId = order.getEngineerId();
        String content = pendingDispatch
                ? "超时未派单，系统自动派单给 " + next.getEngineerName()
                : "超时未" + (pendingAccept ? "接单" : "完成处理") + "，系统自动改派给 "
                        + next.getEngineerName() + "（第 " + reassignCount + " 次改派）";

        OrderAction action = pendingDispatch ? OrderAction.DISPATCH : OrderAction.REASSIGN;
        stateMachine.transit(order, action, system, content, update -> update
                .set(MaintenanceOrder::getDispatchUserId, system.getUserId())
                .set(MaintenanceOrder::getDispatchTime, now)
                .set(MaintenanceOrder::getEngineerId, next.getEngineerId())
                .set(MaintenanceOrder::getEngineerName, next.getEngineerName())
                .set(MaintenanceOrder::getAcceptTime, null)
                .set(MaintenanceOrder::getRespondDeadline, respondDeadline)
                .set(MaintenanceOrder::getExpectTime, expectTime)
                .set(MaintenanceOrder::getSlaNotifyStage, 0)
                .set(MaintenanceOrder::getReassignCount, reassignCount)
                .set(MaintenanceOrder::getLastReassignTime, now));

        OrderDispatch dispatch = new OrderDispatch();
        dispatch.setOrderId(orderId);
        dispatch.setDispatcherId(system.getUserId());
        dispatch.setDispatcherName(system.getRealName());
        dispatch.setEngineerId(next.getEngineerId());
        dispatch.setEngineerName(next.getEngineerName());
        dispatch.setDispatchType(pendingDispatch ? 1 : 3);
        dispatch.setDispatchRemark(pendingDispatch
                ? "SLA 超时未派单，系统自动派单"
                : "SLA 超时自动改派（第 " + reassignCount + " 次）");
        dispatch.setAcceptStatus(0);
        dispatch.setCreateTime(now);
        dispatchMapper.invalidatePending(orderId);
        dispatchMapper.insert(dispatch);
        log.info("[SLA] 工单 {} 自动改派：{} → {}", order.getOrderNo(), previousEngineerId, next.getEngineerId());
        return new ReassignResult(next.getEngineerId(), next.getEngineerName(), previousEngineerId);
    }

    /** 改派候选人：启用账号 + 工程师角色，优先在线，其次未完结工单最少 */
    private EngineerOptionVO pickReassignEngineer(Long currentEngineerId) {
        List<EngineerOptionVO> engineers = new ArrayList<>(staffMapper.selectEngineerUsers());
        if (engineers.isEmpty()) return null;
        Map<Long, Long> workload = new HashMap<>();
        for (var row : orderMapper.selectEngineerWorkload()) {
            if (row.getEngineerId() != null) {
                workload.put(row.getEngineerId(), row.getPendingCount() == null ? 0L : row.getPendingCount());
            }
        }
        engineers.forEach(e -> e.setPendingCount(workload.getOrDefault(e.getEngineerId(), 0L)));
        List<EngineerOptionVO> candidates = engineers.stream()
                .filter(e -> !Objects.equals(e.getEngineerId(), currentEngineerId))
                // 排除离职(0)/休假(3)，避免把工单自动改派给不在岗人员
                .filter(e -> e.getWorkStatus() == null
                        || (e.getWorkStatus() != 0 && e.getWorkStatus() != 3))
                .toList();
        if (candidates.isEmpty()) return null;
        List<EngineerOptionVO> online = candidates.stream()
                .filter(e -> wsHandler.isOnline(e.getEngineerId()))
                .toList();
        List<EngineerOptionVO> pool = online.isEmpty() ? candidates : online;
        return pool.stream()
                .min(Comparator.comparingLong(e -> e.getPendingCount() == null ? 0 : e.getPendingCount()))
                .orElse(null);
    }

    /** 系统操作人：取启用状态的管理员账号，保证 order_process 留痕可追溯到具体账号 */
    private LoginUser systemOperator() {
        SysUser admin = userMapper.selectFirstAdmin();
        if (admin == null) return null;
        SysRole role = new SysRole();
        role.setRoleCode("ADMIN");
        role.setRoleName("系统管理员");
        return new LoginUser(admin, List.of(role), List.of());
    }

    /** 工程师接单 */
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long id, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanAccept(order, user);

        LocalDateTime now = LocalDateTime.now();
        stateMachine.transit(order, OrderAction.ACCEPT, user, "工程师接单，开始处理",
                update -> update.set(MaintenanceOrder::getAcceptTime, now)
                        // 响应 SLA 已完成，通知阶段归零，后续按处理期限重新分级
                        .set(MaintenanceOrder::getSlaNotifyStage, 0));

        // 状态流转成功后再回写派单记录，保证并发接单时只有成功方改动派单状态
        OrderDispatch pending = dispatchMapper.selectPendingByOrder(id);
        if (pending != null) {
            dispatchMapper.updateAccept(pending.getId(), 1, null);
        }
    }

    /** 工程师退回工单 */
    @Transactional(rollbackFor = Exception.class)
    public void engineerReturn(Long id, OrderReturnDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanAccept(order, user);

        stateMachine.transit(order, OrderAction.ENGINEER_RETURN, user,
                "工程师退回：" + dto.getReason(), null);

        OrderDispatch pending = dispatchMapper.selectPendingByOrder(id);
        if (pending != null) {
            dispatchMapper.updateAccept(pending.getId(), 2, dto.getReason());
        }
    }

    /** 工程师提交维修结果 */
    @Transactional(rollbackFor = Exception.class)
    public void submitResult(Long id, OrderProcessDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanSubmit(order, user);

        LocalDateTime now = LocalDateTime.now();
        stateMachine.transit(order, OrderAction.SUBMIT_RESULT, user, "提交维修结果，等待报修人验收",
                update -> update
                        .set(MaintenanceOrder::getFaultCause, dto.getFaultCause())
                        .set(MaintenanceOrder::getDiagnoseDesc, dto.getDiagnoseDesc())
                        .set(MaintenanceOrder::getRepairAction, dto.getRepairAction())
                        .set(MaintenanceOrder::getReplaceParts, dto.getReplaceParts())
                        .set(MaintenanceOrder::getRepairDuration, dto.getRepairDuration())
                        .set(MaintenanceOrder::getFinishDesc, dto.getFinishDesc())
                        .set(MaintenanceOrder::getFinishImages, normalizeImages(dto.getFinishImages()))
                        .set(MaintenanceOrder::getFinishTime, now));
    }

    /** 用户验收 */
    @Transactional(rollbackFor = Exception.class)
    public void verify(Long id, OrderVerifyDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanVerify(order, user);
        boolean pass = Boolean.TRUE.equals(dto.getPass());
        if (!pass && !StringUtils.hasText(dto.getRemark())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "验收不通过必须填写原因");
        }
        LocalDateTime now = LocalDateTime.now();
        OrderAction action = pass ? OrderAction.VERIFY_PASS : OrderAction.VERIFY_REJECT;
        String content = pass
                ? (StringUtils.hasText(dto.getRemark()) ? "验收通过：" + dto.getRemark() : "验收通过")
                : "验收不通过，退回重新处理：" + dto.getRemark();
        stateMachine.transit(order, action, user, content, update -> update
                .set(MaintenanceOrder::getVerifyTime, now)
                .set(MaintenanceOrder::getVerifyRemark, dto.getRemark()));
    }

    /** 用户评价（每单一次） */
    @Transactional(rollbackFor = Exception.class)
    public void evaluate(Long id, OrderEvaluateDTO dto, LoginUser user) {
        MaintenanceOrder order = requireOrder(id);
        permission.assertCanEvaluate(order, user);

        LocalDateTime now = LocalDateTime.now();
        // 条件更新：evaluated = 0 才允许改为 1，并发下只有一个请求能成功
        LambdaUpdateWrapper<MaintenanceOrder> update = new LambdaUpdateWrapper<>();
        update.eq(MaintenanceOrder::getId, id)
                .eq(MaintenanceOrder::getEvaluated, 0)
                .set(MaintenanceOrder::getEvaluated, 1)
                .set(MaintenanceOrder::getUpdateTime, now);
        if (orderMapper.update(null, update) == 0) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(), "该工单已评价，不能重复评价");
        }

        OrderEvaluation evaluation = new OrderEvaluation();
        evaluation.setOrderId(id);
        evaluation.setUserId(user.getUserId());
        evaluation.setUserName(user.getRealName());
        evaluation.setScore(dto.getScore());
        evaluation.setQualityScore(dto.getQualityScore());
        evaluation.setSpeedScore(dto.getSpeedScore());
        evaluation.setAttitudeScore(dto.getAttitudeScore());
        evaluation.setContent(dto.getContent());
        evaluation.setCreateTime(now);
        try {
            evaluationMapper.insert(evaluation);
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底：极端并发下第二笔插入会撞 uk_order_id
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(), "该工单已评价，不能重复评价");
        }

        // 评价不改变状态，但仍留痕：oldStatus 与 newStatus 都记 60，保证流转链首尾相接
        writeProcess(id, 9, user, "提交评价：" + dto.getScore() + " 星",
                OrderStatus.COMPLETED.getCode(), OrderStatus.COMPLETED.getCode(), now);
    }

    // ==================== 内部方法 ====================

    private MaintenanceOrder requireOrder(Long id) {
        MaintenanceOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "工单不存在");
        }
        return order;
    }

    private long countWithScope(Integer status, LoginUser user) {
        LambdaQueryWrapper<MaintenanceOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, MaintenanceOrder::getStatus, status);
        scopeService.applyScope(wrapper, user);
        return orderMapper.selectCount(wrapper);
    }

    /** 已逾期：待接单超过响应期限，或处理中/待验收超过处理期限 */
    private long countOverdue(LoginUser user) {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<MaintenanceOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w
                .and(x -> x.eq(MaintenanceOrder::getStatus, OrderStatus.PENDING_ACCEPT.getCode())
                        .isNotNull(MaintenanceOrder::getRespondDeadline)
                        .lt(MaintenanceOrder::getRespondDeadline, now))
                .or(y -> y.in(MaintenanceOrder::getStatus,
                                OrderStatus.PROCESSING.getCode(),
                                OrderStatus.PENDING_VERIFY.getCode())
                        .isNotNull(MaintenanceOrder::getExpectTime)
                        .lt(MaintenanceOrder::getExpectTime, now)));
        scopeService.applyScope(wrapper, user);
        return orderMapper.selectCount(wrapper);
    }

    /** 即将逾期：距期限不足预警提前量 */
    private long countSlaWarning(LoginUser user) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime limit = now.plusMinutes(slaConfigService.getConfig().getWarnMinutes());
        LambdaQueryWrapper<MaintenanceOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w
                .and(x -> x.eq(MaintenanceOrder::getStatus, OrderStatus.PENDING_ACCEPT.getCode())
                        .isNotNull(MaintenanceOrder::getRespondDeadline)
                        .ge(MaintenanceOrder::getRespondDeadline, now)
                        .le(MaintenanceOrder::getRespondDeadline, limit))
                .or(y -> y.in(MaintenanceOrder::getStatus,
                                OrderStatus.PROCESSING.getCode(),
                                OrderStatus.PENDING_VERIFY.getCode())
                        .isNotNull(MaintenanceOrder::getExpectTime)
                        .ge(MaintenanceOrder::getExpectTime, now)
                        .le(MaintenanceOrder::getExpectTime, limit)));
        scopeService.applyScope(wrapper, user);
        return orderMapper.selectCount(wrapper);
    }

    /** 自动改派过的工单数（累计口径，不按当前状态过滤） */
    private long countAutoReassign(LoginUser user) {
        LambdaQueryWrapper<MaintenanceOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.gt(MaintenanceOrder::getReassignCount, 0);
        scopeService.applyScope(wrapper, user);
        return orderMapper.selectCount(wrapper);
    }

    private LambdaQueryWrapper<MaintenanceOrder> buildWrapper(OrderQueryDTO query, LoginUser user) {
        LambdaQueryWrapper<MaintenanceOrder> wrapper = new LambdaQueryWrapper<>();

        if (query.getStatus() != null) {
            wrapper.eq(MaintenanceOrder::getStatus, query.getStatus());
        }
        if (StringUtils.hasText(query.getStatuses())) {
            List<Integer> statuses = Arrays.stream(query.getStatuses().split(","))
                    .map(String::trim).filter(StringUtils::hasText)
                    .map(s -> {
                        try {
                            return Integer.valueOf(s);
                        } catch (NumberFormatException e) {
                            return null;
                        }
                    })
                    .filter(Objects::nonNull).toList();
            if (!statuses.isEmpty()) {
                wrapper.in(MaintenanceOrder::getStatus, statuses);
            }
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MaintenanceOrder::getOrderNo, kw)
                    .or().like(MaintenanceOrder::getTitle, kw)
                    .or().like(MaintenanceOrder::getReporterName, kw)
                    .or().like(MaintenanceOrder::getEngineerName, kw));
        }
        if (query.getPriority() != null) {
            wrapper.eq(MaintenanceOrder::getPriority, query.getPriority());
        }
        if (query.getFaultTypeId() != null) {
            wrapper.eq(MaintenanceOrder::getFaultTypeId, query.getFaultTypeId());
        }
        if (query.getBuildingId() != null) {
            wrapper.eq(MaintenanceOrder::getBuildingId, query.getBuildingId());
        }
        if (query.getEngineerId() != null) {
            wrapper.eq(MaintenanceOrder::getEngineerId, query.getEngineerId());
        }
        if (StringUtils.hasText(query.getStartDate())) {
            wrapper.ge(MaintenanceOrder::getCreateTime, LocalDate.parse(query.getStartDate()).atStartOfDay());
        }
        if (StringUtils.hasText(query.getEndDate())) {
            wrapper.le(MaintenanceOrder::getCreateTime,
                    LocalDate.parse(query.getEndDate()).atTime(23, 59, 59));
        }
        if (Boolean.TRUE.equals(query.getOverdue())) {
            LocalDateTime now = LocalDateTime.now();
            wrapper.and(w -> w
                    .and(x -> x.eq(MaintenanceOrder::getStatus, OrderStatus.PENDING_ACCEPT.getCode())
                            .isNotNull(MaintenanceOrder::getRespondDeadline)
                            .lt(MaintenanceOrder::getRespondDeadline, now))
                    .or(y -> y.in(MaintenanceOrder::getStatus,
                                    OrderStatus.PROCESSING.getCode(),
                                    OrderStatus.PENDING_VERIFY.getCode())
                            .isNotNull(MaintenanceOrder::getExpectTime)
                            .lt(MaintenanceOrder::getExpectTime, now)));
        }

        // 数据范围：先按角色圈定可见集合
        scopeService.applyScope(wrapper, user);

        // 再按「我的」维度收窄，收窄条件只会取交集，不会越权扩大
        if ("create".equals(query.getScope())) {
            wrapper.eq(MaintenanceOrder::getReporterId, user.getUserId());
        } else if ("accept".equals(query.getScope())) {
            wrapper.eq(MaintenanceOrder::getEngineerId, user.getUserId());
        }
        return wrapper;
    }

    private String generateOrderNo() {
        String datePart = LocalDate.now().format(DATE_FMT);
        for (int attempt = 0; attempt < 5; attempt++) {
            String max = orderMapper.selectMaxOrderNo(datePart);
            int seq = 1;
            if (StringUtils.hasText(max) && max.length() > datePart.length() + 2) {
                try {
                    seq = Integer.parseInt(max.substring(datePart.length() + 2)) + 1;
                } catch (NumberFormatException ignored) {
                    seq = 1;
                }
            }
            String candidate = "WO" + datePart + String.format("%03d", seq);
            Long exists = orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                    .eq(MaintenanceOrder::getOrderNo, candidate));
            if (exists == null || exists == 0) {
                return candidate;
            }
        }
        return "WO" + datePart + System.currentTimeMillis() % 10000;
    }

    /** 图片字段统一成「逗号分隔、去空、去重」，杜绝空串占位 */
    private String normalizeImages(String images) {
        if (!StringUtils.hasText(images)) {
            return null;
        }
        return Arrays.stream(images.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.joining(","));
    }

    private void writeProcess(Long orderId, int processType, LoginUser user, String content,
                              Integer oldStatus, Integer newStatus, LocalDateTime now) {
        LocalDateTime lastTime = processMapper.selectLastTime(orderId);
        OrderProcess process = new OrderProcess();
        process.setOrderId(orderId);
        process.setProcessType(processType);
        process.setOperatorId(user.getUserId());
        process.setOperatorName(user.getRealName());
        process.setOperatorRole(user.isAdmin() ? "ADMIN" : user.isManager() ? "MANAGER"
                : user.isEngineer() ? "ENGINEER" : "USER");
        process.setContent(content);
        process.setOldStatus(oldStatus);
        process.setNewStatus(newStatus);
        process.setCostMinutes(lastTime == null ? null
                : (int) Math.max(0, java.time.Duration.between(lastTime, now).toMinutes()));
        process.setCreateTime(now);
        processMapper.insert(process);
    }
}
