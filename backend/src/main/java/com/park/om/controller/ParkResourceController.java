package com.park.om.controller;

import com.park.om.common.PageResult;
import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.BuildingDTO;
import com.park.om.dto.BuildingQueryDTO;
import com.park.om.dto.FloorDTO;
import com.park.om.dto.FloorQueryDTO;
import com.park.om.dto.ParkInfoDTO;
import com.park.om.dto.RoomDTO;
import com.park.om.dto.RoomQueryDTO;
import com.park.om.service.ParkResourceService;
import com.park.om.vo.BuildingVO;
import com.park.om.vo.FloorVO;
import com.park.om.vo.OptionVO;
import com.park.om.vo.ParkInfoVO;
import com.park.om.vo.ResourceTreeVO;
import com.park.om.vo.RoomVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 园区资源管理：园区档案、楼宇、楼层、机房、资源树
 */
@Tag(name = "园区资源管理", description = "园区信息、楼宇、楼层、机房与资源树")
@RestController
@RequestMapping("/park")
@RequiredArgsConstructor
public class ParkResourceController {

    private final ParkResourceService resourceService;

    /* ---------------- 园区信息 ---------------- */

    @Operation(summary = "园区基本信息（含资源统计）")
    @GetMapping("/info")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:info:edit')")
    public Result<ParkInfoVO> info() {
        return Result.success(resourceService.getParkInfo());
    }

    @Operation(summary = "编辑园区基本信息")
    @PutMapping("/info")
    @PreAuthorize("hasAuthority('park:info:edit')")
    @OpLog(module = "园区资源", operation = "编辑园区信息")
    public Result<Void> updateInfo(@Valid @RequestBody ParkInfoDTO dto) {
        resourceService.updateParkInfo(dto);
        return Result.success("保存成功", null);
    }

    @Operation(summary = "园区资源树（园区→楼宇→楼层→机房→设备）")
    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('park:building:list')")
    public Result<ResourceTreeVO> tree() {
        return Result.success(resourceService.tree());
    }

    /* ---------------- 楼宇 ---------------- */

    @Operation(summary = "楼宇分页查询")
    @GetMapping("/buildings")
    @PreAuthorize("hasAuthority('park:building:list')")
    public Result<PageResult<BuildingVO>> pageBuildings(@Valid BuildingQueryDTO query) {
        return Result.success(resourceService.pageBuildings(query));
    }

    @Operation(summary = "楼宇下拉选项")
    @GetMapping("/buildings/options")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:device:list','park:engineer:list')")
    public Result<List<OptionVO>> buildingOptions() {
        return Result.success(resourceService.buildingOptions());
    }

    @Operation(summary = "楼宇详情")
    @GetMapping("/buildings/{id}")
    @PreAuthorize("hasAuthority('park:building:list')")
    public Result<BuildingVO> buildingDetail(@PathVariable Long id) {
        return Result.success(resourceService.getBuilding(id));
    }

    @Operation(summary = "新增楼宇")
    @PostMapping("/buildings")
    @PreAuthorize("hasAuthority('park:building:add')")
    @OpLog(module = "园区资源", operation = "新增楼宇")
    public Result<Long> createBuilding(@Valid @RequestBody BuildingDTO dto) {
        return Result.success("新增成功", resourceService.createBuilding(dto));
    }

    @Operation(summary = "编辑楼宇")
    @PutMapping("/buildings/{id}")
    @PreAuthorize("hasAuthority('park:building:edit')")
    @OpLog(module = "园区资源", operation = "编辑楼宇")
    public Result<Void> updateBuilding(@PathVariable Long id, @Valid @RequestBody BuildingDTO dto) {
        resourceService.updateBuilding(id, dto);
        return Result.success("保存成功", null);
    }

    @Operation(summary = "删除楼宇（有下级资源时禁止）")
    @DeleteMapping("/buildings/{id}")
    @PreAuthorize("hasAuthority('park:building:delete')")
    @OpLog(module = "园区资源", operation = "删除楼宇")
    public Result<Void> deleteBuilding(@PathVariable Long id) {
        resourceService.deleteBuilding(id);
        return Result.success("删除成功", null);
    }

    /* ---------------- 楼层 ---------------- */

    @Operation(summary = "楼层分页查询")
    @GetMapping("/floors")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:floor:list')")
    public Result<PageResult<FloorVO>> pageFloors(@Valid FloorQueryDTO query) {
        return Result.success(resourceService.pageFloors(query));
    }

    @Operation(summary = "楼层下拉选项")
    @GetMapping("/floors/options")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:floor:list','park:device:list')")
    public Result<List<OptionVO>> floorOptions(@RequestParam(required = false) Long buildingId) {
        return Result.success(resourceService.floorOptions(buildingId));
    }

    @Operation(summary = "楼层详情")
    @GetMapping("/floors/{id}")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:floor:list')")
    public Result<FloorVO> floorDetail(@PathVariable Long id) {
        return Result.success(resourceService.getFloor(id));
    }

    @Operation(summary = "新增楼层")
    @PostMapping("/floors")
    @PreAuthorize("hasAuthority('park:floor:add')")
    @OpLog(module = "园区资源", operation = "新增楼层")
    public Result<Long> createFloor(@Valid @RequestBody FloorDTO dto) {
        return Result.success("新增成功", resourceService.createFloor(dto));
    }

    @Operation(summary = "编辑楼层")
    @PutMapping("/floors/{id}")
    @PreAuthorize("hasAuthority('park:floor:edit')")
    @OpLog(module = "园区资源", operation = "编辑楼层")
    public Result<Void> updateFloor(@PathVariable Long id, @Valid @RequestBody FloorDTO dto) {
        resourceService.updateFloor(id, dto);
        return Result.success("保存成功", null);
    }

    @Operation(summary = "删除楼层（有下级资源时禁止）")
    @DeleteMapping("/floors/{id}")
    @PreAuthorize("hasAuthority('park:floor:delete')")
    @OpLog(module = "园区资源", operation = "删除楼层")
    public Result<Void> deleteFloor(@PathVariable Long id) {
        resourceService.deleteFloor(id);
        return Result.success("删除成功", null);
    }

    /* ---------------- 机房 ---------------- */

    @Operation(summary = "机房分页查询")
    @GetMapping("/rooms")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:room:list')")
    public Result<PageResult<RoomVO>> pageRooms(@Valid RoomQueryDTO query) {
        return Result.success(resourceService.pageRooms(query));
    }

    @Operation(summary = "机房下拉选项")
    @GetMapping("/rooms/options")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:room:list','park:device:list')")
    public Result<List<OptionVO>> roomOptions(@RequestParam(required = false) Long buildingId,
                                              @RequestParam(required = false) Long floorId) {
        return Result.success(resourceService.roomOptions(buildingId, floorId));
    }

    @Operation(summary = "机房详情")
    @GetMapping("/rooms/{id}")
    @PreAuthorize("hasAnyAuthority('park:building:list','park:room:list')")
    public Result<RoomVO> roomDetail(@PathVariable Long id) {
        return Result.success(resourceService.getRoom(id));
    }

    @Operation(summary = "新增机房")
    @PostMapping("/rooms")
    @PreAuthorize("hasAuthority('park:room:add')")
    @OpLog(module = "园区资源", operation = "新增机房")
    public Result<Long> createRoom(@Valid @RequestBody RoomDTO dto) {
        return Result.success("新增成功", resourceService.createRoom(dto));
    }

    @Operation(summary = "编辑机房")
    @PutMapping("/rooms/{id}")
    @PreAuthorize("hasAuthority('park:room:edit')")
    @OpLog(module = "园区资源", operation = "编辑机房")
    public Result<Void> updateRoom(@PathVariable Long id, @Valid @RequestBody RoomDTO dto) {
        resourceService.updateRoom(id, dto);
        return Result.success("保存成功", null);
    }

    @Operation(summary = "删除机房（有设备时禁止）")
    @DeleteMapping("/rooms/{id}")
    @PreAuthorize("hasAuthority('park:room:delete')")
    @OpLog(module = "园区资源", operation = "删除机房")
    public Result<Void> deleteRoom(@PathVariable Long id) {
        resourceService.deleteRoom(id);
        return Result.success("删除成功", null);
    }
}
