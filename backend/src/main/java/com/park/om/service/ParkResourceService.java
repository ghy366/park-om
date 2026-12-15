package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.DeviceStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.BuildingDTO;
import com.park.om.dto.BuildingQueryDTO;
import com.park.om.dto.FloorDTO;
import com.park.om.dto.FloorQueryDTO;
import com.park.om.dto.ParkInfoDTO;
import com.park.om.dto.RoomDTO;
import com.park.om.dto.RoomQueryDTO;
import com.park.om.entity.NetworkDevice;
import com.park.om.entity.ParkBuilding;
import com.park.om.entity.ParkFloor;
import com.park.om.entity.ParkInfo;
import com.park.om.entity.ParkRoom;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.mapper.ParkBuildingMapper;
import com.park.om.mapper.ParkFloorMapper;
import com.park.om.mapper.ParkInfoMapper;
import com.park.om.mapper.ParkRoomMapper;
import com.park.om.vo.BuildingVO;
import com.park.om.vo.FloorVO;
import com.park.om.vo.OptionVO;
import com.park.om.vo.ParkInfoVO;
import com.park.om.vo.ResourceTreeVO;
import com.park.om.vo.RoomVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 园区资源服务：园区档案、楼宇、楼层、机房、资源树
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParkResourceService {

    private static final Long PARK_INFO_ID = 1L;

    private final ParkInfoMapper parkInfoMapper;
    private final ParkBuildingMapper buildingMapper;
    private final ParkFloorMapper floorMapper;
    private final ParkRoomMapper roomMapper;
    private final NetworkDeviceMapper deviceMapper;

    /* ============================================================
     * 园区基本信息
     * ============================================================ */

    public ParkInfoVO getParkInfo() {
        ParkInfo info = parkInfoMapper.selectById(PARK_INFO_ID);
        if (info == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "园区信息尚未初始化，请先执行 init 脚本");
        }
        long buildingCount = buildingMapper.selectCount(null);
        long floorCount = floorMapper.selectCount(null);
        long roomCount = roomMapper.selectCount(null);
        long deviceCount = deviceMapper.selectCount(null);
        long onlineCount = deviceMapper.selectCount(
                new LambdaQueryWrapper<NetworkDevice>().eq(NetworkDevice::getStatus, DeviceStatus.ONLINE.getCode()));

        ParkInfoVO vo = new ParkInfoVO();
        vo.setId(info.getId());
        vo.setParkCode(info.getParkCode());
        vo.setParkName(info.getParkName());
        vo.setAddress(info.getAddress());
        vo.setArea(info.getArea());
        vo.setManagerName(info.getManagerName());
        vo.setManagerPhone(info.getManagerPhone());
        vo.setDescription(info.getDescription());
        vo.setUpdateTime(info.getUpdateTime());
        vo.setBuildingCount(buildingCount);
        vo.setFloorCount(floorCount);
        vo.setRoomCount(roomCount);
        vo.setDeviceCount(deviceCount);
        vo.setOnlineCount(onlineCount);
        vo.setOnlineRate(rate(onlineCount, deviceCount));
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateParkInfo(ParkInfoDTO dto) {
        ParkInfo info = parkInfoMapper.selectById(PARK_INFO_ID);
        if (info == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "园区信息尚未初始化");
        }
        ParkInfo update = new ParkInfo();
        update.setId(PARK_INFO_ID);
        update.setParkName(dto.getParkName().trim());
        update.setAddress(trimToNull(dto.getAddress()));
        update.setArea(dto.getArea());
        update.setManagerName(trimToNull(dto.getManagerName()));
        update.setManagerPhone(trimToNull(dto.getManagerPhone()));
        update.setDescription(trimToNull(dto.getDescription()));
        parkInfoMapper.updateById(update);
    }

    /* ============================================================
     * 楼宇
     * ============================================================ */

    public PageResult<BuildingVO> pageBuildings(BuildingQueryDTO dto) {
        LambdaQueryWrapper<ParkBuilding> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(ParkBuilding::getBuildingCode, kw)
                    .or().like(ParkBuilding::getBuildingName, kw)
                    .or().like(ParkBuilding::getManagerName, kw));
        }
        wrapper.eq(StringUtils.hasText(dto.getBuildingType()), ParkBuilding::getBuildingType, dto.getBuildingType());
        wrapper.eq(dto.getStatus() != null, ParkBuilding::getStatus, dto.getStatus());
        wrapper.orderByAsc(ParkBuilding::getBuildingCode);

        Page<ParkBuilding> page = buildingMapper.selectPage(
                new Page<>(dto.getPage(), Math.min(dto.getSize(), 100)), wrapper);
        return PageResult.of(page, toBuildingVOList(page.getRecords()));
    }

    public BuildingVO getBuilding(Long id) {
        ParkBuilding building = requireBuilding(id);
        return toBuildingVOList(List.of(building)).get(0);
    }

    public List<OptionVO> buildingOptions() {
        return buildingMapper.selectList(new LambdaQueryWrapper<ParkBuilding>()
                        .eq(ParkBuilding::getStatus, 1)
                        .orderByAsc(ParkBuilding::getBuildingCode))
                .stream()
                .map(b -> new OptionVO(b.getId(), b.getBuildingName(), b.getBuildingCode(), null))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createBuilding(BuildingDTO dto) {
        String code = dto.getBuildingCode().trim().toUpperCase();
        ParkBuilding exist = buildingMapper.selectByCodeIncludeDeleted(code);
        if (exist != null && !isDeleted(exist.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "楼宇编号 " + code + " 已存在");
        }
        ParkBuilding entity = new ParkBuilding();
        entity.setBuildingCode(code);
        applyBuilding(entity, dto);
        entity.setFloorsCount(0);
        if (exist != null) {
            // 复用此前删除的同编号档案，避免唯一索引冲突
            entity.setId(exist.getId());
            buildingMapper.restoreById(exist.getId());
            buildingMapper.updateById(entity);
            return exist.getId();
        }
        buildingMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateBuilding(Long id, BuildingDTO dto) {
        requireBuilding(id);
        String code = dto.getBuildingCode().trim().toUpperCase();
        ParkBuilding sameCode = buildingMapper.selectByCodeIncludeDeleted(code);
        if (sameCode != null && !sameCode.getId().equals(id)) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "楼宇编号 " + code + " 已被其他楼宇占用");
        }
        ParkBuilding entity = new ParkBuilding();
        entity.setId(id);
        entity.setBuildingCode(code);
        applyBuilding(entity, dto);
        buildingMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBuilding(Long id) {
        requireBuilding(id);
        long floors = buildingMapper.countFloors(id);
        long rooms = buildingMapper.countRooms(id);
        long devices = buildingMapper.countDevices(id);
        if (floors > 0 || rooms > 0 || devices > 0) {
            throw new BusinessException(String.format(
                    "该楼宇下仍有 %d 个楼层、%d 个机房、%d 台设备，请先清理下级资源后再删除", floors, rooms, devices));
        }
        buildingMapper.deleteById(id);
    }

    /* ============================================================
     * 楼层
     * ============================================================ */

    public PageResult<FloorVO> pageFloors(FloorQueryDTO dto) {
        LambdaQueryWrapper<ParkFloor> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(dto.getBuildingId() != null, ParkFloor::getBuildingId, dto.getBuildingId());
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(ParkFloor::getFloorName, kw).or().like(ParkFloor::getUsageType, kw));
        }
        wrapper.orderByAsc(ParkFloor::getBuildingId).orderByAsc(ParkFloor::getFloorNo);

        Page<ParkFloor> page = floorMapper.selectPage(
                new Page<>(dto.getPage(), Math.min(dto.getSize(), 100)), wrapper);
        return PageResult.of(page, toFloorVOList(page.getRecords()));
    }

    public FloorVO getFloor(Long id) {
        ParkFloor floor = requireFloor(id);
        return toFloorVOList(List.of(floor)).get(0);
    }

    public List<OptionVO> floorOptions(Long buildingId) {        return floorMapper.selectList(new LambdaQueryWrapper<ParkFloor>()
                        .eq(buildingId != null, ParkFloor::getBuildingId, buildingId)
                        .orderByAsc(ParkFloor::getBuildingId)
                        .orderByAsc(ParkFloor::getFloorNo))
                .stream()
                .map(f -> new OptionVO(f.getId(), f.getFloorName(), String.valueOf(f.getFloorNo()), f.getBuildingId()))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createFloor(FloorDTO dto) {
        requireBuilding(dto.getBuildingId());
        ParkFloor exist = floorMapper.selectByBuildingAndFloorNoIncludeDeleted(dto.getBuildingId(), dto.getFloorNo());
        if (exist != null && !isDeleted(exist.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(),
                    "该楼宇已存在 " + dto.getFloorNo() + " 层，请勿重复添加");
        }
        ParkFloor entity = new ParkFloor();
        entity.setBuildingId(dto.getBuildingId());
        entity.setFloorNo(dto.getFloorNo());
        applyFloor(entity, dto);
        if (exist != null) {
            entity.setId(exist.getId());
            floorMapper.restoreById(exist.getId());
            floorMapper.updateById(entity);
            buildingMapper.refreshFloorsCount(dto.getBuildingId());
            return exist.getId();
        }
        floorMapper.insert(entity);
        buildingMapper.refreshFloorsCount(dto.getBuildingId());
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateFloor(Long id, FloorDTO dto) {
        ParkFloor old = requireFloor(id);
        requireBuilding(dto.getBuildingId());
        ParkFloor same = floorMapper.selectByBuildingAndFloorNoIncludeDeleted(dto.getBuildingId(), dto.getFloorNo());
        if (same != null && !same.getId().equals(id)) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(),
                    "该楼宇已存在 " + dto.getFloorNo() + " 层");
        }
        if (!old.getBuildingId().equals(dto.getBuildingId())) {
            long rooms = floorMapper.countRooms(id);
            long devices = floorMapper.countDevices(id);
            if (rooms > 0 || devices > 0) {
                throw new BusinessException("该楼层下已有 " + rooms + " 个机房、" + devices + " 台设备，不允许变更所属楼宇");
            }
        }
        ParkFloor entity = new ParkFloor();
        entity.setId(id);
        entity.setBuildingId(dto.getBuildingId());
        entity.setFloorNo(dto.getFloorNo());
        applyFloor(entity, dto);
        floorMapper.updateById(entity);
        buildingMapper.refreshFloorsCount(old.getBuildingId());
        if (!old.getBuildingId().equals(dto.getBuildingId())) {
            buildingMapper.refreshFloorsCount(dto.getBuildingId());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteFloor(Long id) {
        ParkFloor floor = requireFloor(id);
        long rooms = floorMapper.countRooms(id);
        long devices = floorMapper.countDevices(id);
        if (rooms > 0 || devices > 0) {
            throw new BusinessException(String.format(
                    "该楼层下仍有 %d 个机房、%d 台设备，请先清理后再删除", rooms, devices));
        }
        floorMapper.deleteById(id);
        buildingMapper.refreshFloorsCount(floor.getBuildingId());
    }

    /* ============================================================
     * 机房
     * ============================================================ */

    public PageResult<RoomVO> pageRooms(RoomQueryDTO dto) {
        LambdaQueryWrapper<ParkRoom> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(dto.getBuildingId() != null, ParkRoom::getBuildingId, dto.getBuildingId());
        wrapper.eq(dto.getFloorId() != null, ParkRoom::getFloorId, dto.getFloorId());
        wrapper.eq(StringUtils.hasText(dto.getRoomType()), ParkRoom::getRoomType, dto.getRoomType());
        wrapper.eq(dto.getStatus() != null, ParkRoom::getStatus, dto.getStatus());
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(ParkRoom::getRoomCode, kw)
                    .or().like(ParkRoom::getRoomName, kw)
                    .or().like(ParkRoom::getManagerName, kw));
        }
        wrapper.orderByAsc(ParkRoom::getBuildingId).orderByAsc(ParkRoom::getFloorId).orderByAsc(ParkRoom::getRoomCode);

        Page<ParkRoom> page = roomMapper.selectPage(
                new Page<>(dto.getPage(), Math.min(dto.getSize(), 100)), wrapper);
        return PageResult.of(page, toRoomVOList(page.getRecords()));
    }

    public RoomVO getRoom(Long id) {
        ParkRoom room = requireRoom(id);
        return toRoomVOList(List.of(room)).get(0);
    }

    public List<OptionVO> roomOptions(Long buildingId, Long floorId) {
        return roomMapper.selectList(new LambdaQueryWrapper<ParkRoom>()
                        .eq(buildingId != null, ParkRoom::getBuildingId, buildingId)
                        .eq(floorId != null, ParkRoom::getFloorId, floorId)
                        .orderByAsc(ParkRoom::getFloorId)
                        .orderByAsc(ParkRoom::getRoomCode))
                .stream()
                .map(r -> {
                    OptionVO vo = new OptionVO(r.getId(), r.getRoomName(), r.getRoomCode(), r.getFloorId());
                    vo.setExtra(r.getRoomType());
                    return vo;
                })
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createRoom(RoomDTO dto) {
        checkRoomLocation(dto.getBuildingId(), dto.getFloorId());
        String code = dto.getRoomCode().trim().toUpperCase();
        ParkRoom exist = roomMapper.selectByCodeIncludeDeleted(code);
        if (exist != null && !isDeleted(exist.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "机房编号 " + code + " 已存在");
        }
        ParkRoom entity = new ParkRoom();
        entity.setRoomCode(code);
        applyRoom(entity, dto);
        if (exist != null) {
            entity.setId(exist.getId());
            roomMapper.restoreById(exist.getId());
            roomMapper.updateById(entity);
            return exist.getId();
        }
        roomMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRoom(Long id, RoomDTO dto) {
        requireRoom(id);
        checkRoomLocation(dto.getBuildingId(), dto.getFloorId());
        String code = dto.getRoomCode().trim().toUpperCase();
        ParkRoom same = roomMapper.selectByCodeIncludeDeleted(code);
        if (same != null && !same.getId().equals(id)) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "机房编号 " + code + " 已被占用");
        }
        ParkRoom entity = new ParkRoom();
        entity.setId(id);
        entity.setRoomCode(code);
        applyRoom(entity, dto);
        roomMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRoom(Long id) {
        requireRoom(id);
        long devices = roomMapper.countDevices(id);
        if (devices > 0) {
            throw new BusinessException("该机房内仍有 " + devices + " 台设备，请先迁出设备后再删除");
        }
        roomMapper.deleteById(id);
    }

    /* ============================================================
     * 资源树：园区 → 楼宇 → 楼层 → 机房 → 设备
     * ============================================================ */

    public ResourceTreeVO tree() {
        ParkInfoVO info = getParkInfo();
        List<ParkBuilding> buildings = buildingMapper.selectList(
                new LambdaQueryWrapper<ParkBuilding>().orderByAsc(ParkBuilding::getBuildingCode));
        List<ParkFloor> floors = floorMapper.selectList(
                new LambdaQueryWrapper<ParkFloor>().orderByAsc(ParkFloor::getBuildingId).orderByAsc(ParkFloor::getFloorNo));
        List<ParkRoom> rooms = roomMapper.selectList(
                new LambdaQueryWrapper<ParkRoom>().orderByAsc(ParkRoom::getFloorId).orderByAsc(ParkRoom::getRoomCode));
        List<NetworkDevice> devices = deviceMapper.selectList(new LambdaQueryWrapper<NetworkDevice>()
                .select(NetworkDevice::getId, NetworkDevice::getDeviceCode, NetworkDevice::getDeviceName,
                        NetworkDevice::getStatus, NetworkDevice::getIpAddress,
                        NetworkDevice::getBuildingId, NetworkDevice::getFloorId, NetworkDevice::getRoomId)
                .orderByAsc(NetworkDevice::getDeviceCode));

        Map<Long, List<NetworkDevice>> devicesByRoom = devices.stream()
                .filter(d -> d.getRoomId() != null)
                .collect(Collectors.groupingBy(NetworkDevice::getRoomId));
        Map<Long, List<ParkRoom>> roomsByFloor = rooms.stream()
                .collect(Collectors.groupingBy(ParkRoom::getFloorId));
        Map<Long, List<ParkFloor>> floorsByBuilding = floors.stream()
                .collect(Collectors.groupingBy(ParkFloor::getBuildingId));
        Map<Long, Long> deviceCountByBuilding = devices.stream()
                .filter(d -> d.getBuildingId() != null)
                .collect(Collectors.groupingBy(NetworkDevice::getBuildingId, Collectors.counting()));
        Map<Long, Long> deviceCountByFloor = devices.stream()
                .filter(d -> d.getFloorId() != null)
                .collect(Collectors.groupingBy(NetworkDevice::getFloorId, Collectors.counting()));

        ResourceTreeVO root = new ResourceTreeVO();
        root.setId("park");
        root.setType("park");
        root.setName(info.getParkName());
        root.setCode(info.getParkCode());
        root.setExtra(info.getAddress());
        root.setDeviceCount(info.getDeviceCount());

        List<ResourceTreeVO> buildingNodes = new ArrayList<>();
        for (ParkBuilding building : buildings) {
            ResourceTreeVO bNode = new ResourceTreeVO();
            bNode.setId("b-" + building.getId());
            bNode.setType("building");
            bNode.setName(building.getBuildingName());
            bNode.setCode(building.getBuildingCode());
            bNode.setDeviceCount(deviceCountByBuilding.getOrDefault(building.getId(), 0L));

            List<ParkFloor> buildingFloors = floorsByBuilding.getOrDefault(building.getId(), List.of());
            bNode.setExtra(building.getBuildingType() + " · " + buildingFloors.size() + " 层 · "
                    + bNode.getDeviceCount() + " 台设备");

            List<ResourceTreeVO> floorNodes = new ArrayList<>();
            for (ParkFloor floor : buildingFloors) {
                ResourceTreeVO fNode = new ResourceTreeVO();
                fNode.setId("f-" + floor.getId());
                fNode.setType("floor");
                fNode.setName(floor.getFloorName());
                fNode.setCode(String.valueOf(floor.getFloorNo()));

                List<ParkRoom> floorRooms = roomsByFloor.getOrDefault(floor.getId(), List.of());
                long floorDevices = deviceCountByFloor.getOrDefault(floor.getId(), 0L);
                fNode.setDeviceCount(floorDevices);
                fNode.setExtra((floor.getUsageType() == null ? "未标注用途" : floor.getUsageType())
                        + " · " + floorRooms.size() + " 个机房");

                List<ResourceTreeVO> roomNodes = new ArrayList<>();
                for (ParkRoom room : floorRooms) {
                    ResourceTreeVO rNode = new ResourceTreeVO();
                    rNode.setId("r-" + room.getId());
                    rNode.setType("room");
                    rNode.setName(room.getRoomName());
                    rNode.setCode(room.getRoomCode());

                    List<NetworkDevice> roomDevices = devicesByRoom.getOrDefault(room.getId(), List.of());
                    rNode.setDeviceCount(roomDevices.size());
                    rNode.setExtra(room.getRoomType() + " · " + roomDevices.size() + " 台设备");

                    List<ResourceTreeVO> deviceNodes = new ArrayList<>();
                    for (NetworkDevice device : roomDevices) {
                        ResourceTreeVO dNode = new ResourceTreeVO();
                        dNode.setId("d-" + device.getId());
                        dNode.setType("device");
                        dNode.setName(device.getDeviceName());
                        dNode.setCode(device.getDeviceCode());
                        dNode.setDeviceCount(1);
                        dNode.setExtra(DeviceStatus.labelOf(device.getStatus())
                                + (device.getIpAddress() == null ? "" : " · " + device.getIpAddress()));
                        deviceNodes.add(dNode);
                    }
                    deviceNodes.sort(Comparator.comparing(ResourceTreeVO::getCode,
                            Comparator.nullsLast(String::compareTo)));
                    rNode.setChildren(deviceNodes);
                    roomNodes.add(rNode);
                }
                fNode.setChildren(roomNodes);
                floorNodes.add(fNode);
            }
            bNode.setChildren(floorNodes);
            buildingNodes.add(bNode);
        }
        root.setChildren(buildingNodes);
        return root;
    }

    /* ============================================================
     * 内部方法
     * ============================================================ */

    private ParkBuilding requireBuilding(Long id) {
        ParkBuilding building = buildingMapper.selectById(id);
        if (building == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "楼宇不存在或已被删除");
        }
        return building;
    }

    private ParkFloor requireFloor(Long id) {
        ParkFloor floor = floorMapper.selectById(id);
        if (floor == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "楼层不存在或已被删除");
        }
        return floor;
    }

    private ParkRoom requireRoom(Long id) {
        ParkRoom room = roomMapper.selectById(id);
        if (room == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "机房不存在或已被删除");
        }
        return room;
    }

    private void checkRoomLocation(Long buildingId, Long floorId) {
        requireBuilding(buildingId);
        ParkFloor floor = requireFloor(floorId);
        if (!floor.getBuildingId().equals(buildingId)) {
            throw new BusinessException("所选楼层不属于该楼宇，请重新选择");
        }
    }

    private void applyBuilding(ParkBuilding entity, BuildingDTO dto) {
        entity.setBuildingName(dto.getBuildingName().trim());
        entity.setBuildingType(dto.getBuildingType());
        entity.setAddress(trimToNull(dto.getAddress()));
        entity.setManagerName(trimToNull(dto.getManagerName()));
        entity.setManagerPhone(trimToNull(dto.getManagerPhone()));
        entity.setDescription(trimToNull(dto.getDescription()));
        entity.setStatus(dto.getStatus());
    }

    private void applyFloor(ParkFloor entity, FloorDTO dto) {
        entity.setFloorName(dto.getFloorName().trim());
        entity.setArea(dto.getArea());
        entity.setUsageType(trimToNull(dto.getUsageType()));
        entity.setDescription(trimToNull(dto.getDescription()));
    }

    private void applyRoom(ParkRoom entity, RoomDTO dto) {
        entity.setBuildingId(dto.getBuildingId());
        entity.setFloorId(dto.getFloorId());
        entity.setRoomName(dto.getRoomName().trim());
        entity.setRoomType(dto.getRoomType());
        entity.setLocation(trimToNull(dto.getLocation()));
        entity.setManagerName(trimToNull(dto.getManagerName()));
        entity.setManagerPhone(trimToNull(dto.getManagerPhone()));
        entity.setArea(dto.getArea());
        entity.setTemperature(dto.getTemperature());
        entity.setHumidity(dto.getHumidity());
        entity.setStatus(dto.getStatus());
        entity.setRemark(trimToNull(dto.getRemark()));
    }

    private List<BuildingVO> toBuildingVOList(List<ParkBuilding> buildings) {
        if (buildings.isEmpty()) {
            return List.of();
        }
        List<Long> ids = buildings.stream().map(ParkBuilding::getId).toList();

        Map<Long, Long> floorCounts = groupCount(floorMapper.selectMaps(new QueryWrapper<ParkFloor>()
                .select("building_id AS gid", "COUNT(*) AS cnt")
                .in("building_id", ids).groupBy("building_id")), "gid", "cnt");
        Map<Long, Long> roomCounts = groupCount(roomMapper.selectMaps(new QueryWrapper<ParkRoom>()
                .select("building_id AS gid", "COUNT(*) AS cnt")
                .in("building_id", ids).groupBy("building_id")), "gid", "cnt");

        Map<Long, long[]> deviceStats = new HashMap<>();
        deviceMapper.selectMaps(new QueryWrapper<NetworkDevice>()
                        .select("building_id AS gid", "COUNT(*) AS cnt", "COALESCE(SUM(status = 1), 0) AS online")
                        .in("building_id", ids).groupBy("building_id"))
                .forEach(m -> deviceStats.put(asLong(m.get("gid")),
                        new long[]{asLong(m.get("cnt")), asLong(m.get("online"))}));

        List<BuildingVO> result = new ArrayList<>(buildings.size());
        for (ParkBuilding b : buildings) {
            BuildingVO vo = new BuildingVO();
            vo.setId(b.getId());
            vo.setBuildingCode(b.getBuildingCode());
            vo.setBuildingName(b.getBuildingName());
            vo.setBuildingType(b.getBuildingType());
            vo.setFloorsCount(b.getFloorsCount());
            vo.setAddress(b.getAddress());
            vo.setManagerName(b.getManagerName());
            vo.setManagerPhone(b.getManagerPhone());
            vo.setDescription(b.getDescription());
            vo.setStatus(b.getStatus());
            vo.setCreateTime(b.getCreateTime());
            vo.setFloorCount(floorCounts.getOrDefault(b.getId(), 0L));
            vo.setRoomCount(roomCounts.getOrDefault(b.getId(), 0L));
            long[] stats = deviceStats.getOrDefault(b.getId(), new long[]{0L, 0L});
            vo.setDeviceCount(stats[0]);
            vo.setOnlineCount(stats[1]);
            result.add(vo);
        }
        return result;
    }

    private List<FloorVO> toFloorVOList(List<ParkFloor> floors) {
        if (floors.isEmpty()) {
            return List.of();
        }
        List<Long> buildingIds = floors.stream().map(ParkFloor::getBuildingId).distinct().toList();
        List<Long> floorIds = floors.stream().map(ParkFloor::getId).toList();

        Map<Long, String> buildingNames = buildingMapper.selectBatchIds(buildingIds).stream()
                .collect(Collectors.toMap(ParkBuilding::getId, ParkBuilding::getBuildingName));
        Map<Long, Long> roomCounts = groupCount(roomMapper.selectMaps(new QueryWrapper<ParkRoom>()
                .select("floor_id AS gid", "COUNT(*) AS cnt")
                .in("floor_id", floorIds).groupBy("floor_id")), "gid", "cnt");
        Map<Long, Long> deviceCounts = groupCount(deviceMapper.selectMaps(new QueryWrapper<NetworkDevice>()
                .select("floor_id AS gid", "COUNT(*) AS cnt")
                .in("floor_id", floorIds).groupBy("floor_id")), "gid", "cnt");

        List<FloorVO> result = new ArrayList<>(floors.size());
        for (ParkFloor f : floors) {
            FloorVO vo = new FloorVO();
            vo.setId(f.getId());
            vo.setBuildingId(f.getBuildingId());
            vo.setBuildingName(buildingNames.get(f.getBuildingId()));
            vo.setFloorNo(f.getFloorNo());
            vo.setFloorName(f.getFloorName());
            vo.setArea(f.getArea());
            vo.setUsageType(f.getUsageType());
            vo.setDescription(f.getDescription());
            vo.setRoomCount(roomCounts.getOrDefault(f.getId(), 0L));
            vo.setDeviceCount(deviceCounts.getOrDefault(f.getId(), 0L));
            vo.setCreateTime(f.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    private List<RoomVO> toRoomVOList(List<ParkRoom> rooms) {
        if (rooms.isEmpty()) {
            return List.of();
        }
        List<Long> roomIds = rooms.stream().map(ParkRoom::getId).toList();
        List<Long> buildingIds = rooms.stream().map(ParkRoom::getBuildingId).distinct().toList();
        List<Long> floorIds = rooms.stream().map(ParkRoom::getFloorId).distinct().toList();

        Map<Long, String> buildingNames = buildingMapper.selectBatchIds(buildingIds).stream()
                .collect(Collectors.toMap(ParkBuilding::getId, ParkBuilding::getBuildingName));
        Map<Long, String> floorNames = floorMapper.selectBatchIds(floorIds).stream()
                .collect(Collectors.toMap(ParkFloor::getId, ParkFloor::getFloorName));
        Map<Long, Long> deviceCounts = groupCount(deviceMapper.selectMaps(new QueryWrapper<NetworkDevice>()
                .select("room_id AS gid", "COUNT(*) AS cnt")
                .in("room_id", roomIds).groupBy("room_id")), "gid", "cnt");

        List<RoomVO> result = new ArrayList<>(rooms.size());
        for (ParkRoom r : rooms) {
            RoomVO vo = new RoomVO();
            vo.setId(r.getId());
            vo.setBuildingId(r.getBuildingId());
            vo.setBuildingName(buildingNames.get(r.getBuildingId()));
            vo.setFloorId(r.getFloorId());
            vo.setFloorName(floorNames.get(r.getFloorId()));
            vo.setRoomCode(r.getRoomCode());
            vo.setRoomName(r.getRoomName());
            vo.setRoomType(r.getRoomType());
            vo.setLocation(r.getLocation());
            vo.setManagerName(r.getManagerName());
            vo.setManagerPhone(r.getManagerPhone());
            vo.setArea(r.getArea());
            vo.setTemperature(r.getTemperature());
            vo.setHumidity(r.getHumidity());
            vo.setStatus(r.getStatus());
            vo.setRemark(r.getRemark());
            vo.setDeviceCount(deviceCounts.getOrDefault(r.getId(), 0L));
            vo.setCreateTime(r.getCreateTime());
            result.add(vo);
        }
        return result;
    }

    private Map<Long, Long> groupCount(List<Map<String, Object>> rows, String idKey, String countKey) {
        Map<Long, Long> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            map.put(asLong(row.get(idKey)), asLong(row.get(countKey)));
        }
        return map;
    }

    private static long asLong(Object value) {
        if (value == null) {
            return 0L;
        }
        return value instanceof Number number ? number.longValue() : Long.parseLong(value.toString());
    }

    private static boolean isDeleted(Integer deleted) {
        return deleted != null && deleted == 1;
    }

    private static BigDecimal rate(long online, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(online * 100.0 / total).setScale(1, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
