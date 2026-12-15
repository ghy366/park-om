package com.park.om.service;

import com.park.om.common.enums.OrderPriority;
import com.park.om.common.enums.OrderStatus;
import com.park.om.entity.FaultType;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.entity.NetworkDevice;
import com.park.om.entity.OrderDispatch;
import com.park.om.entity.OrderEvaluation;
import com.park.om.entity.OrderProcess;
import com.park.om.entity.ParkBuilding;
import com.park.om.entity.ParkFloor;
import com.park.om.entity.ParkRoom;
import com.park.om.mapper.FaultTypeMapper;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.mapper.OrderDispatchMapper;
import com.park.om.mapper.OrderEvaluationMapper;
import com.park.om.mapper.OrderProcessMapper;
import com.park.om.mapper.ParkBuildingMapper;
import com.park.om.mapper.ParkFloorMapper;
import com.park.om.mapper.ParkRoomMapper;
import com.park.om.security.LoginUser;
import com.park.om.vo.OrderDetailVO;
import com.park.om.vo.OrderDispatchVO;
import com.park.om.vo.OrderEvaluationVO;
import com.park.om.vo.OrderProcessVO;
import com.park.om.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 工单 VO 组装
 * <p>
 * 列表与详情需要故障类型名、设备名、楼宇名等字典数据，全部按批查询后在内存拼装，
 * 避免逐行查询造成 N+1。
 */
@Component
@RequiredArgsConstructor
public class OrderAssembler {

    private final FaultTypeMapper faultTypeMapper;
    private final NetworkDeviceMapper deviceMapper;
    private final ParkBuildingMapper buildingMapper;
    private final ParkFloorMapper floorMapper;
    private final ParkRoomMapper roomMapper;
    private final OrderProcessMapper processMapper;
    private final OrderDispatchMapper dispatchMapper;
    private final OrderEvaluationMapper evaluationMapper;
    private final OrderPermission orderPermission;

    /** 批量组装列表项 */
    public List<OrderVO> toVOList(List<MaintenanceOrder> orders) {
        return toVOList(orders, null);
    }

    /** 批量组装列表项，并计算当前用户可执行动作 */
    public List<OrderVO> toVOList(List<MaintenanceOrder> orders, LoginUser user) {
        if (orders == null || orders.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, String> typeNames = loadFaultTypeNames(orders);
        Map<Long, NetworkDevice> devices = loadDevices(orders);
        Map<Long, String> buildingNames = loadBuildingNames(orders);

        LocalDateTime now = LocalDateTime.now();
        List<OrderVO> list = new ArrayList<>(orders.size());
        for (MaintenanceOrder order : orders) {
            OrderVO vo = new OrderVO();
            BeanUtils.copyProperties(order, vo, "faultImages", "finishImages");
            vo.setStatusLabel(OrderStatus.labelOf(order.getStatus()));
            vo.setPriorityLabel(OrderPriority.labelOf(order.getPriority()));
            vo.setFaultTypeName(typeNames.get(order.getFaultTypeId()));
            vo.setBuildingName(buildingNames.get(order.getBuildingId()));

            NetworkDevice device = order.getDeviceId() == null ? null : devices.get(order.getDeviceId());
            if (device != null) {
                vo.setDeviceName(device.getDeviceName());
                vo.setDeviceCode(device.getDeviceCode());
                vo.setDeviceIp(device.getIpAddress());
            }
            vo.setOverdue(isOverdue(order, now));
            vo.setActions(resolveActions(order, user));
            list.add(vo);
        }
        return list;
    }

    /** 组装详情（含流转、派单、评价与可执行动作） */
    public OrderDetailVO toDetail(MaintenanceOrder order, LoginUser user) {
        OrderDetailVO vo = new OrderDetailVO();
        BeanUtils.copyProperties(order, vo, "faultImages", "finishImages");
        vo.setStatusLabel(OrderStatus.labelOf(order.getStatus()));
        vo.setPriorityLabel(OrderPriority.labelOf(order.getPriority()));
        vo.setOverdue(isOverdue(order, LocalDateTime.now()));

        FaultType type = order.getFaultTypeId() == null ? null : faultTypeMapper.selectById(order.getFaultTypeId());
        if (type != null) {
            vo.setFaultTypeName(type.getTypeName());
        }
        if (order.getBuildingId() != null) {
            ParkBuilding building = buildingMapper.selectById(order.getBuildingId());
            vo.setBuildingName(building == null ? null : building.getBuildingName());
        }
        if (order.getFloorId() != null) {
            ParkFloor floor = floorMapper.selectById(order.getFloorId());
            vo.setFloorName(floor == null ? null : floor.getFloorName());
        }
        if (order.getRoomId() != null) {
            ParkRoom room = roomMapper.selectById(order.getRoomId());
            vo.setRoomName(room == null ? null : room.getRoomName());
        }
        if (order.getDeviceId() != null) {
            NetworkDevice device = deviceMapper.selectById(order.getDeviceId());
            if (device != null) {
                vo.setDeviceName(device.getDeviceName());
                vo.setDeviceCode(device.getDeviceCode());
                vo.setDeviceIp(device.getIpAddress());
            }
        }

        vo.setFaultImageList(splitImages(order.getFaultImages()));
        vo.setFinishImageList(splitImages(order.getFinishImages()));

        List<OrderProcess> processes = processMapper.selectByOrder(order.getId());
        vo.setProcesses(processes.stream().map(this::toProcessVO).toList());

        List<OrderDispatch> dispatches = dispatchMapper.selectByOrder(order.getId());
        vo.setDispatches(dispatches.stream().map(this::toDispatchVO).toList());

        OrderEvaluation evaluation = evaluationMapper.selectByOrder(order.getId());
        if (evaluation != null) {
            OrderEvaluationVO evalVO = new OrderEvaluationVO();
            BeanUtils.copyProperties(evaluation, evalVO);
            vo.setEvaluation(evalVO);
        }

        vo.setActions(resolveActions(order, user));
        return vo;
    }

    public OrderProcessVO toProcessVO(OrderProcess process) {
        OrderProcessVO vo = new OrderProcessVO();
        BeanUtils.copyProperties(process, vo);
        vo.setProcessTypeLabel(processTypeLabel(process.getProcessType()));
        vo.setOldStatusLabel(process.getOldStatus() == null ? null : OrderStatus.labelOf(process.getOldStatus()));
        vo.setNewStatusLabel(process.getNewStatus() == null ? null : OrderStatus.labelOf(process.getNewStatus()));
        vo.setOperatorRoleLabel(roleLabel(process.getOperatorRole()));
        return vo;
    }

    public OrderDispatchVO toDispatchVO(OrderDispatch dispatch) {
        OrderDispatchVO vo = new OrderDispatchVO();
        BeanUtils.copyProperties(dispatch, vo);
        vo.setDispatchTypeLabel(switch (dispatch.getDispatchType() == null ? 1 : dispatch.getDispatchType()) {
            case 2 -> "转派";
            case 3 -> "自动改派";
            default -> "首次派单";
        });
        vo.setAcceptStatusLabel(switch (dispatch.getAcceptStatus() == null ? 0 : dispatch.getAcceptStatus()) {
            case 1 -> "已接单";
            case 2 -> "已拒绝";
            default -> "待接单";
        });
        return vo;
    }

    /** 当前用户可执行的动作，供前端渲染按钮（后端仍会独立校验） */
    public List<String> resolveActions(MaintenanceOrder order, LoginUser user) {
        List<String> actions = new ArrayList<>();
        if (user == null) {
            return actions;
        }
        if (orderPermission.canEdit(order, user)) {
            actions.add("edit");
        }
        if (orderPermission.canCancel(order, user)) {
            actions.add("cancel");
        }
        if (orderPermission.canAudit(order, user)) {
            actions.add("audit");
        }
        if (orderPermission.canDispatch(order, user)) {
            actions.add("dispatch");
        }
        if (orderPermission.canAccept(order, user)) {
            actions.add("accept");
            actions.add("return");
        }
        if (orderPermission.canSubmit(order, user)) {
            actions.add("submit");
        }
        if (orderPermission.canVerify(order, user)) {
            actions.add("verify");
        }
        if (orderPermission.canEvaluate(order, user)) {
            actions.add("evaluate");
        }
        return actions;
    }

    /** 逾期判断与 SLA 口径保持一致：待接单看响应期限，处理中/待验收看处理期限 */
    private boolean isOverdue(MaintenanceOrder order, LocalDateTime now) {
        Integer status = order.getStatus();
        if (Objects.equals(status, OrderStatus.PENDING_ACCEPT.getCode())) {
            return order.getRespondDeadline() != null && now.isAfter(order.getRespondDeadline());
        }
        boolean unfinished = Objects.equals(status, OrderStatus.PROCESSING.getCode())
                || Objects.equals(status, OrderStatus.PENDING_VERIFY.getCode());
        return unfinished && order.getExpectTime() != null && now.isAfter(order.getExpectTime());
    }

    /** 图片字段是逗号分隔字符串，转成列表供前端逐个预览 */
    private List<String> splitImages(String images) {
        if (images == null || images.isBlank()) {
            return Collections.emptyList();
        }
        return List.of(images.split(",")).stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private Map<Long, String> loadFaultTypeNames(List<MaintenanceOrder> orders) {
        Set<Long> ids = orders.stream().map(MaintenanceOrder::getFaultTypeId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return faultTypeMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(FaultType::getId, FaultType::getTypeName, (a, b) -> a));
    }

    private Map<Long, NetworkDevice> loadDevices(List<MaintenanceOrder> orders) {
        Set<Long> ids = orders.stream().map(MaintenanceOrder::getDeviceId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return deviceMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(NetworkDevice::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, String> loadBuildingNames(List<MaintenanceOrder> orders) {
        Set<Long> ids = orders.stream().map(MaintenanceOrder::getBuildingId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return buildingMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(ParkBuilding::getId, ParkBuilding::getBuildingName, (a, b) -> a));
    }

    private String processTypeLabel(Integer type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case 1 -> "提交报修";
            case 2 -> "审核通过";
            case 3 -> "审核驳回";
            case 4 -> "派单";
            case 5 -> "工程师接单";
            case 6 -> "维修处理";
            case 7 -> "提交维修结果";
            case 8 -> "用户验收";
            case 9 -> "工单评价";
            case 10 -> "退回";
            case 11 -> "撤销工单";
            default -> "其他操作";
        };
    }

    private String roleLabel(String role) {
        if (role == null) {
            return "";
        }
        return switch (role) {
            case "ADMIN" -> "系统管理员";
            case "MANAGER" -> "园区管理员";
            case "ENGINEER" -> "运维工程师";
            case "USER" -> "普通用户";
            default -> role;
        };
    }
}
