package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.DeviceStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.DeviceDTO;
import com.park.om.dto.DeviceQueryDTO;
import com.park.om.dto.DeviceStatusDTO;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.DeviceStatusLog;
import com.park.om.entity.DeviceType;
import com.park.om.entity.NetworkDevice;
import com.park.om.entity.ParkBuilding;
import com.park.om.entity.ParkFloor;
import com.park.om.entity.ParkRoom;
import com.park.om.mapper.DeviceAlarmMapper;
import com.park.om.mapper.DeviceStatusLogMapper;
import com.park.om.mapper.DeviceTypeMapper;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.mapper.ParkBuildingMapper;
import com.park.om.mapper.ParkFloorMapper;
import com.park.om.mapper.ParkRoomMapper;
import com.park.om.security.LoginUser;
import com.park.om.security.SecurityUtils;
import com.park.om.vo.DeviceAlarmVO;
import com.park.om.vo.DeviceDetailVO;
import com.park.om.vo.DeviceOrderVO;
import com.park.om.vo.DeviceStatsVO;
import com.park.om.vo.DeviceStatusLogVO;
import com.park.om.vo.DeviceVO;
import com.park.om.vo.OptionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 网络设备服务：档案 CRUD、状态管理、详情聚合
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceService {

    private static final Map<Integer, String> ORDER_STATUS = Map.of(
            10, "待审核", 20, "待派单", 30, "待接单", 40, "处理中",
            50, "待验收", 60, "已完成", 70, "已驳回", 80, "已取消", 90, "已退回");

    private static final Map<Integer, String> PRIORITY = Map.of(1, "紧急", 2, "高", 3, "普通", 4, "低");

    private static final Map<Integer, String> ALARM_TYPE = Map.of(
            1, "设备离线", 2, "CPU 异常", 3, "端口异常", 4, "网络中断", 5, "流量异常", 6, "硬件故障");

    private static final Map<Integer, String> ALARM_LEVEL = Map.of(1, "严重", 2, "重要", 3, "一般", 4, "提示");

    private static final Map<Integer, String> ALARM_STATUS = Map.of(0, "未处理", 1, "处理中", 2, "已处理", 3, "已忽略");

    private final NetworkDeviceMapper deviceMapper;
    private final DeviceTypeMapper typeMapper;
    private final DeviceStatusLogMapper statusLogMapper;
    private final DeviceAlarmMapper alarmMapper;
    private final ParkBuildingMapper buildingMapper;
    private final ParkFloorMapper floorMapper;
    private final ParkRoomMapper roomMapper;

    /* ============================================================
     * 查询
     * ============================================================ */

    public PageResult<DeviceVO> page(DeviceQueryDTO dto) {
        LambdaQueryWrapper<NetworkDevice> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(NetworkDevice::getDeviceCode, kw)
                    .or().like(NetworkDevice::getDeviceName, kw)
                    .or().like(NetworkDevice::getBrand, kw)
                    .or().like(NetworkDevice::getModel, kw));
        }
        wrapper.like(StringUtils.hasText(dto.getIp()), NetworkDevice::getIpAddress,
                dto.getIp() == null ? null : dto.getIp().trim());
        wrapper.eq(dto.getDeviceTypeId() != null, NetworkDevice::getDeviceTypeId, dto.getDeviceTypeId());
        wrapper.eq(dto.getStatus() != null, NetworkDevice::getStatus, dto.getStatus());
        wrapper.eq(dto.getBuildingId() != null, NetworkDevice::getBuildingId, dto.getBuildingId());
        wrapper.eq(dto.getFloorId() != null, NetworkDevice::getFloorId, dto.getFloorId());
        wrapper.eq(dto.getRoomId() != null, NetworkDevice::getRoomId, dto.getRoomId());
        wrapper.orderByAsc(NetworkDevice::getDeviceCode);

        Page<NetworkDevice> page = deviceMapper.selectPage(
                new Page<>(dto.getPage(), Math.min(dto.getSize(), 100)), wrapper);
        return PageResult.of(page, toVOList(page.getRecords()));
    }

    public DeviceDetailVO detail(Long id) {
        NetworkDevice device = requireDevice(id);
        DeviceDetailVO detail = new DeviceDetailVO();
        BeanUtils.copyProperties(toVOList(List.of(device)).get(0), detail);

        List<DeviceOrderVO> orders = listOrders(id);
        detail.setOrders(orders);
        detail.setRepairHistory(orders.stream()
                .filter(o -> o.getStatus() != null && o.getStatus() == 60 && StringUtils.hasText(o.getFinishDesc()))
                .toList());
        detail.setAlarms(listAlarms(id));
        detail.setStatusLogs(listStatusLogs(id));
        return detail;
    }

    public DeviceVO basic(Long id) {
        return toVOList(List.of(requireDevice(id))).get(0);
    }

    public List<DeviceOrderVO> listOrders(Long deviceId) {
        requireDevice(deviceId);
        List<DeviceOrderVO> orders = deviceMapper.selectOrdersByDevice(deviceId);
        orders.forEach(o -> {
            o.setStatusName(ORDER_STATUS.getOrDefault(o.getStatus(), "未知"));
            o.setPriorityName(PRIORITY.getOrDefault(o.getPriority(), "未设置"));
        });
        return orders;
    }

    public List<DeviceAlarmVO> listAlarms(Long deviceId) {
        requireDevice(deviceId);
        return alarmMapper.selectByDevice(deviceId).stream().map(this::toAlarmVO).toList();
    }

    public List<DeviceStatusLogVO> listStatusLogs(Long deviceId) {
        requireDevice(deviceId);
        List<DeviceStatusLog> logs = statusLogMapper.selectList(new LambdaQueryWrapper<DeviceStatusLog>()
                .eq(DeviceStatusLog::getDeviceId, deviceId)
                .orderByDesc(DeviceStatusLog::getChangeTime)
                .orderByDesc(DeviceStatusLog::getId)
                .last("LIMIT 30"));
        return logs.stream().map(this::toStatusLogVO).toList();
    }

    public DeviceStatsVO stats() {
        Map<String, Object> row = deviceMapper.selectStatusStats();
        DeviceStatsVO vo = new DeviceStatsVO();
        vo.setTotal(asLong(row == null ? null : row.get("total")));
        vo.setOnline(asLong(row == null ? null : row.get("online")));
        vo.setOffline(asLong(row == null ? null : row.get("offline")));
        vo.setFault(asLong(row == null ? null : row.get("fault")));
        vo.setMaintenance(asLong(row == null ? null : row.get("maintenance")));
        vo.setOnlineRate(vo.getTotal() <= 0 ? BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(vo.getOnline() * 100.0 / vo.getTotal()).setScale(1, RoundingMode.HALF_UP));
        vo.setTypeStats(deviceMapper.countByType());
        vo.setBuildingStats(deviceMapper.countByBuilding());
        return vo;
    }

    public List<OptionVO> typeOptions() {
        return typeMapper.selectList(new LambdaQueryWrapper<DeviceType>()
                        .eq(DeviceType::getStatus, 1)
                        .orderByAsc(DeviceType::getSort))
                .stream()
                .map(t -> new OptionVO(t.getId(), t.getTypeName(), t.getTypeCode(), null))
                .toList();
    }

    /* ============================================================
     * 写操作
     * ============================================================ */

    @Transactional(rollbackFor = Exception.class)
    public Long create(DeviceDTO dto) {
        String code = dto.getDeviceCode().trim().toUpperCase();
        NetworkDevice exist = deviceMapper.selectByCodeIncludeDeleted(code);
        if (exist != null) {
            String tip = exist.getDeleted() != null && exist.getDeleted() == 1
                    ? "设备编号 " + code + " 已被历史档案占用（含已删除设备），请更换编号"
                    : "设备编号 " + code + " 已存在";
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), tip);
        }
        DeviceType type = checkType(dto.getDeviceTypeId());
        checkLocation(dto.getBuildingId(), dto.getFloorId(), dto.getRoomId());
        checkIpUnique(dto.getIpAddress(), null);
        checkMacUnique(dto.getMacAddress(), null);

        NetworkDevice entity = new NetworkDevice();
        entity.setDeviceCode(code);
        applyDevice(entity, dto, type);
        entity.setLastCheckTime(LocalDateTime.now());
        deviceMapper.insert(entity);

        writeStatusLog(entity, null, entity.getStatus(), "新增设备建档，初始状态" + DeviceStatus.labelOf(entity.getStatus()), 1);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DeviceDTO dto) {
        NetworkDevice old = requireDevice(id);
        String code = dto.getDeviceCode().trim().toUpperCase();
        NetworkDevice sameCode = deviceMapper.selectByCodeIncludeDeleted(code);
        if (sameCode != null && !sameCode.getId().equals(id)) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "设备编号 " + code + " 已被其他设备占用");
        }
        DeviceType type = checkType(dto.getDeviceTypeId());
        checkLocation(dto.getBuildingId(), dto.getFloorId(), dto.getRoomId());
        checkIpUnique(dto.getIpAddress(), id);
        checkMacUnique(dto.getMacAddress(), id);

        NetworkDevice entity = new NetworkDevice();
        entity.setId(id);
        entity.setDeviceCode(code);
        applyDevice(entity, dto, type);
        boolean statusChanged = !old.getStatus().equals(dto.getStatus());
        if (statusChanged) {
            entity.setLastCheckTime(LocalDateTime.now());
        }
        deviceMapper.updateById(entity);

        if (statusChanged) {
            NetworkDevice latest = deviceMapper.selectById(id);
            writeStatusLog(latest, old.getStatus(), dto.getStatus(), "编辑设备档案时调整状态", 1);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, DeviceStatusDTO dto) {
        NetworkDevice device = requireDevice(id);
        if (!DeviceStatus.isValid(dto.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "设备状态不正确");
        }
        if (device.getStatus().equals(dto.getStatus())) {
            throw new BusinessException("设备当前已是「" + DeviceStatus.labelOf(dto.getStatus()) + "」状态，无需重复变更");
        }
        Integer oldStatus = device.getStatus();
        NetworkDevice update = new NetworkDevice();
        update.setId(id);
        update.setStatus(dto.getStatus());
        update.setLastCheckTime(LocalDateTime.now());
        deviceMapper.updateById(update);

        String reason = StringUtils.hasText(dto.getReason())
                ? dto.getReason().trim()
                : "人工变更设备状态为" + DeviceStatus.labelOf(dto.getStatus());
        writeStatusLog(device, oldStatus, dto.getStatus(), reason, 1);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireDevice(id);
        long unfinished = deviceMapper.countUnfinishedOrders(id);
        if (unfinished > 0) {
            throw new BusinessException("该设备仍有 " + unfinished + " 个未完结工单，请先处理完成后再删除");
        }
        deviceMapper.deleteById(id);
    }

    /* ============================================================
     * 内部方法
     * ============================================================ */

    private NetworkDevice requireDevice(Long id) {
        NetworkDevice device = deviceMapper.selectById(id);
        if (device == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "设备不存在或已被删除");
        }
        return device;
    }

    private DeviceType checkType(Long typeId) {
        DeviceType type = typeMapper.selectById(typeId);
        if (type == null) {
            throw new BusinessException("设备类型不存在");
        }
        if (type.getStatus() != null && type.getStatus() == 0) {
            throw new BusinessException("设备类型「" + type.getTypeName() + "」已停用");
        }
        return type;
    }

    /**
     * 位置完整性：楼层必须属于楼宇，机房必须属于该楼层与楼宇
     */
    private void checkLocation(Long buildingId, Long floorId, Long roomId) {
        ParkBuilding building = buildingMapper.selectById(buildingId);
        if (building == null) {
            throw new BusinessException("所属楼宇不存在");
        }
        ParkFloor floor = floorMapper.selectById(floorId);
        if (floor == null) {
            throw new BusinessException("所属楼层不存在");
        }
        if (!floor.getBuildingId().equals(buildingId)) {
            throw new BusinessException("所属楼层与楼宇不匹配，请重新选择");
        }
        if (roomId != null) {
            ParkRoom room = roomMapper.selectById(roomId);
            if (room == null) {
                throw new BusinessException("所属机房不存在");
            }
            if (!room.getFloorId().equals(floorId) || !room.getBuildingId().equals(buildingId)) {
                throw new BusinessException("所属机房与楼层不匹配，请重新选择");
            }
        }
    }

    private void checkIpUnique(String ip, Long excludeId) {
        if (!StringUtils.hasText(ip)) {
            return;
        }
        if (deviceMapper.countByIp(ip.trim(), excludeId) > 0) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "IP 地址 " + ip.trim() + " 已被其他设备占用");
        }
    }

    private void checkMacUnique(String mac, Long excludeId) {
        if (!StringUtils.hasText(mac)) {
            return;
        }
        if (deviceMapper.countByMac(mac.trim(), excludeId) > 0) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "MAC 地址 " + mac.trim() + " 已被其他设备占用");
        }
    }

    private void applyDevice(NetworkDevice entity, DeviceDTO dto, DeviceType type) {
        entity.setDeviceName(dto.getDeviceName().trim());
        entity.setDeviceTypeId(type.getId());
        entity.setBrand(trimToNull(dto.getBrand()));
        entity.setModel(trimToNull(dto.getModel()));
        entity.setIpAddress(dto.getIpAddress().trim());
        entity.setMacAddress(StringUtils.hasText(dto.getMacAddress()) ? dto.getMacAddress().trim().toUpperCase() : null);
        entity.setBuildingId(dto.getBuildingId());
        entity.setFloorId(dto.getFloorId());
        entity.setRoomId(dto.getRoomId());
        entity.setInstallPosition(trimToNull(dto.getInstallPosition()));
        entity.setStatus(dto.getStatus());
        entity.setFirmware(trimToNull(dto.getFirmware()));
        entity.setPortCount(dto.getPortCount());
        entity.setPurchaseDate(dto.getPurchaseDate());
        entity.setWarrantyDate(dto.getWarrantyDate());
        entity.setRemark(trimToNull(dto.getRemark()));
    }

    private void writeStatusLog(NetworkDevice device, Integer oldStatus, Integer newStatus, String reason, int source) {
        DeviceStatusLog log = new DeviceStatusLog();
        log.setDeviceId(device.getId());
        log.setDeviceCode(device.getDeviceCode());
        log.setOldStatus(oldStatus);
        log.setNewStatus(newStatus);
        log.setChangeReason(reason);
        log.setSource(source);
        log.setChangeTime(LocalDateTime.now());
        try {
            LoginUser user = SecurityUtils.getLoginUser();
            log.setOperatorId(user.getUserId());
            log.setOperatorName(user.getRealName());
        } catch (Exception ignored) {
            log.setOperatorName("系统");
        }
        statusLogMapper.insert(log);
    }

    private List<DeviceVO> toVOList(List<NetworkDevice> devices) {
        if (devices.isEmpty()) {
            return List.of();
        }
        List<Long> typeIds = devices.stream().map(NetworkDevice::getDeviceTypeId).distinct().toList();
        Map<Long, DeviceType> typeMap = typeMapper.selectBatchIds(typeIds).stream()
                .collect(Collectors.toMap(DeviceType::getId, t -> t));

        Map<Long, String> buildingNames = nameMap(devices.stream()
                .map(NetworkDevice::getBuildingId).filter(java.util.Objects::nonNull).distinct().toList(),
                ids -> buildingMapper.selectBatchIds(ids).stream()
                        .collect(Collectors.toMap(ParkBuilding::getId, ParkBuilding::getBuildingName)));
        Map<Long, String> floorNames = nameMap(devices.stream()
                .map(NetworkDevice::getFloorId).filter(java.util.Objects::nonNull).distinct().toList(),
                ids -> floorMapper.selectBatchIds(ids).stream()
                        .collect(Collectors.toMap(ParkFloor::getId, ParkFloor::getFloorName)));
        Map<Long, String> roomNames = nameMap(devices.stream()
                .map(NetworkDevice::getRoomId).filter(java.util.Objects::nonNull).distinct().toList(),
                ids -> roomMapper.selectBatchIds(ids).stream()
                        .collect(Collectors.toMap(ParkRoom::getId, ParkRoom::getRoomName)));

        List<DeviceVO> result = new ArrayList<>(devices.size());
        for (NetworkDevice d : devices) {
            DeviceVO vo = new DeviceVO();
            vo.setId(d.getId());
            vo.setDeviceCode(d.getDeviceCode());
            vo.setDeviceName(d.getDeviceName());
            vo.setDeviceTypeId(d.getDeviceTypeId());
            DeviceType type = typeMap.get(d.getDeviceTypeId());
            if (type != null) {
                vo.setTypeName(type.getTypeName());
                vo.setTypeCode(type.getTypeCode());
            }
            vo.setBrand(d.getBrand());
            vo.setModel(d.getModel());
            vo.setIpAddress(d.getIpAddress());
            vo.setMacAddress(d.getMacAddress());
            vo.setBuildingId(d.getBuildingId());
            vo.setBuildingName(buildingNames.get(d.getBuildingId()));
            vo.setFloorId(d.getFloorId());
            vo.setFloorName(floorNames.get(d.getFloorId()));
            vo.setRoomId(d.getRoomId());
            vo.setRoomName(roomNames.get(d.getRoomId()));
            vo.setInstallPosition(d.getInstallPosition());
            vo.setStatus(d.getStatus());
            vo.setStatusName(DeviceStatus.labelOf(d.getStatus()));
            vo.setFirmware(d.getFirmware());
            vo.setPortCount(d.getPortCount());
            vo.setPurchaseDate(d.getPurchaseDate());
            vo.setWarrantyDate(d.getWarrantyDate());
            vo.setLastCheckTime(d.getLastCheckTime());
            vo.setRemark(d.getRemark());
            vo.setCreateTime(d.getCreateTime());
            vo.setUpdateTime(d.getUpdateTime());
            result.add(vo);
        }
        return result;
    }

    private Map<Long, String> nameMap(List<Long> ids, java.util.function.Function<List<Long>, Map<Long, String>> loader) {
        return ids.isEmpty() ? Map.of() : loader.apply(ids);
    }

    private DeviceAlarmVO toAlarmVO(DeviceAlarm alarm) {
        DeviceAlarmVO vo = new DeviceAlarmVO();
        vo.setId(alarm.getId());
        vo.setAlarmNo(alarm.getAlarmNo());
        vo.setAlarmType(alarm.getAlarmType());
        vo.setAlarmTypeName(ALARM_TYPE.getOrDefault(alarm.getAlarmType(), "其他"));
        vo.setAlarmLevel(alarm.getAlarmLevel());
        vo.setAlarmLevelName(ALARM_LEVEL.getOrDefault(alarm.getAlarmLevel(), "一般"));
        vo.setAlarmTitle(alarm.getAlarmTitle());
        vo.setAlarmContent(alarm.getAlarmContent());
        vo.setAlarmTime(alarm.getAlarmTime());
        vo.setStatus(alarm.getStatus());
        vo.setStatusName(ALARM_STATUS.getOrDefault(alarm.getStatus(), "未知"));
        vo.setHandlerName(alarm.getHandlerName());
        vo.setHandleTime(alarm.getHandleTime());
        vo.setHandleRemark(alarm.getHandleRemark());
        vo.setOrderId(alarm.getOrderId());
        return vo;
    }

    private DeviceStatusLogVO toStatusLogVO(DeviceStatusLog log) {
        DeviceStatusLogVO vo = new DeviceStatusLogVO();
        vo.setId(log.getId());
        vo.setOldStatus(log.getOldStatus());
        vo.setOldStatusName(log.getOldStatus() == null ? "—" : DeviceStatus.labelOf(log.getOldStatus()));
        vo.setNewStatus(log.getNewStatus());
        vo.setNewStatusName(DeviceStatus.labelOf(log.getNewStatus()));
        vo.setChangeReason(log.getChangeReason());
        vo.setSource(log.getSource());
        vo.setSourceName(switch (log.getSource() == null ? 1 : log.getSource()) {
            case 2 -> "告警联动";
            case 3 -> "系统检测";
            default -> "人工变更";
        });
        vo.setOperatorName(log.getOperatorName());
        vo.setChangeTime(log.getChangeTime());
        return vo;
    }

    private static long asLong(Object value) {
        if (value == null) {
            return 0L;
        }
        return value instanceof Number number ? number.longValue() : Long.parseLong(value.toString());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
