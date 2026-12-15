<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        园区资源
        <span class="title-desc">园区 / 楼宇 / 楼层 / 机房 / 设备 全链路视图</span>
      </span>
      <div class="title-actions">
        <el-button v-if="canAddBuilding" type="primary" :icon="Plus" @click="openBuildingCreate">新增楼宇</el-button>
      </div>
    </div>

    <div class="resource-layout">
      <!-- 左侧资源树 -->
      <div class="tree-card">
        <div class="tree-head">
          <span class="tree-title">资源结构</span>
          <el-button link :icon="Refresh" :loading="treeLoading" @click="loadTree(node?.id)" />
        </div>
        <el-input
          v-model="treeFilter"
          placeholder="搜索楼宇 / 楼层 / 机房 / 设备"
          :prefix-icon="Search"
          clearable
          size="small"
          class="tree-filter"
        />
        <div class="tree-scroll" v-loading="treeLoading">
          <el-tree
            v-if="tree"
            ref="treeRef"
            :data="[tree]"
            node-key="id"
            :props="treeProps"
            :filter-node-method="filterNode"
            default-expand-all
            highlight-current
            :expand-on-click-node="false"
            @node-click="handleNodeClick"
          >
            <template #default="{ data }">
              <div class="tree-node" :class="'t-' + data.type">
                <el-icon class="node-icon"><component :is="nodeIcon(data.type)" /></el-icon>
                <span class="node-name" :title="data.name">{{ data.name }}</span>
                <span v-if="data.type !== 'device'" class="node-count">{{ data.deviceCount }}</span>
              </div>
            </template>
          </el-tree>
          <el-empty v-else-if="!treeLoading" description="暂无资源数据" :image-size="64" />
        </div>
        <div class="tree-foot">
          <span class="legend"><i class="dot online"></i>正常</span>
          <span class="legend"><i class="dot fault"></i>异常</span>
          <span class="legend">数字为设备台数</span>
        </div>
      </div>

      <!-- 右侧详情 -->
      <div class="detail-card" v-loading="detailLoading">
        <template v-if="node">
          <div class="detail-head">
            <div class="detail-title">
              <div class="head-icon"><el-icon><component :is="nodeIcon(node.type)" /></el-icon></div>
              <div>
                <div class="d-name">{{ node.name }}</div>
                <div class="d-meta">
                  <span class="type-chip">{{ typeLabel(node.type) }}</span>
                  <span v-if="node.code" class="mono">{{ node.code }}</span>
                  <span v-if="node.extra" class="text-secondary">{{ node.extra }}</span>
                </div>
              </div>
            </div>
            <div class="detail-actions">
              <template v-if="node.type === 'park'">
                <el-button v-if="canEditPark" type="primary" plain :icon="Edit" @click="openParkEdit">编辑园区信息</el-button>
              </template>
              <template v-else-if="node.type === 'building' && building">
                <el-button v-if="canAddFloor" :icon="Plus" @click="openFloorCreate">新增楼层</el-button>
                <el-button v-if="canEditBuilding" :icon="Edit" @click="openBuildingEdit">编辑</el-button>
                <el-button v-if="canDeleteBuilding" type="danger" plain :icon="Delete" @click="handleDeleteBuilding">删除</el-button>
              </template>
              <template v-else-if="node.type === 'floor' && floor">
                <el-button v-if="canAddRoom" :icon="Plus" @click="openRoomCreate">新增机房</el-button>
                <el-button v-if="canEditFloor" :icon="Edit" @click="openFloorEdit">编辑</el-button>
                <el-button v-if="canDeleteFloor" type="danger" plain :icon="Delete" @click="handleDeleteFloor">删除</el-button>
              </template>
              <template v-else-if="node.type === 'room' && room">
                <el-button v-if="canEditRoom" :icon="Edit" @click="openRoomEdit">编辑</el-button>
                <el-button v-if="canDeleteRoom" type="danger" plain :icon="Delete" @click="handleDeleteRoom">删除</el-button>
              </template>
              <template v-else-if="node.type === 'device'">
                <el-button v-if="canViewDevice" type="primary" :icon="View" @click="goDeviceDetail">设备详情</el-button>
              </template>
            </div>
          </div>

          <!-- 园区 -->
          <template v-if="node.type === 'park' && parkInfo">
            <div class="stat-row">
              <div class="stat-item"><div class="s-label">楼宇</div><div class="s-value">{{ parkInfo.buildingCount }}<em>栋</em></div></div>
              <div class="stat-item"><div class="s-label">楼层</div><div class="s-value">{{ parkInfo.floorCount }}<em>层</em></div></div>
              <div class="stat-item"><div class="s-label">机房</div><div class="s-value">{{ parkInfo.roomCount }}<em>间</em></div></div>
              <div class="stat-item"><div class="s-label">网络设备</div><div class="s-value">{{ parkInfo.deviceCount }}<em>台</em></div></div>
              <div class="stat-item"><div class="s-label">设备在线率</div><div class="s-value">{{ parkInfo.onlineRate }}<em>%</em></div></div>
            </div>
            <el-descriptions :column="3" border size="small" class="detail-desc">
              <el-descriptions-item label="园区编号"><span class="mono">{{ parkInfo.parkCode }}</span></el-descriptions-item>
              <el-descriptions-item label="园区地址">{{ parkInfo.address || '—' }}</el-descriptions-item>
              <el-descriptions-item label="占地面积">{{ parkInfo.area ? parkInfo.area + ' ㎡' : '—' }}</el-descriptions-item>
              <el-descriptions-item label="园区负责人">{{ parkInfo.managerName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="联系电话"><span class="mono">{{ parkInfo.managerPhone || '—' }}</span></el-descriptions-item>
              <el-descriptions-item label="在线设备">{{ parkInfo.onlineCount }} / {{ parkInfo.deviceCount }} 台</el-descriptions-item>
            </el-descriptions>
            <div class="text-block">
              <div class="block-label">园区简介</div>
              <p>{{ parkInfo.description || '暂无简介' }}</p>
            </div>
          </template>

          <!-- 楼宇 -->
          <template v-else-if="node.type === 'building' && building">
            <div class="stat-row">
              <div class="stat-item"><div class="s-label">楼层</div><div class="s-value">{{ building.floorCount }}<em>层</em></div></div>
              <div class="stat-item"><div class="s-label">机房</div><div class="s-value">{{ building.roomCount }}<em>间</em></div></div>
              <div class="stat-item"><div class="s-label">设备</div><div class="s-value">{{ building.deviceCount }}<em>台</em></div></div>
              <div class="stat-item"><div class="s-label">在线</div><div class="s-value">{{ building.onlineCount }}<em>台</em></div></div>
              <div class="stat-item"><div class="s-label">状态</div><div class="s-value small">{{ building.status === 1 ? '正常' : '停用' }}</div></div>
            </div>
            <el-descriptions :column="3" border size="small" class="detail-desc">
              <el-descriptions-item label="楼宇编号"><span class="mono">{{ building.buildingCode }}</span></el-descriptions-item>
              <el-descriptions-item label="楼宇类型">{{ building.buildingType }}</el-descriptions-item>
              <el-descriptions-item label="楼层数">{{ building.floorsCount }} 层</el-descriptions-item>
              <el-descriptions-item label="楼宇地址">{{ building.address || '—' }}</el-descriptions-item>
              <el-descriptions-item label="负责人">{{ building.managerName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="联系电话"><span class="mono">{{ building.managerPhone || '—' }}</span></el-descriptions-item>
            </el-descriptions>
            <div class="text-block" v-if="building.description">
              <div class="block-label">楼宇说明</div>
              <p>{{ building.description }}</p>
            </div>

            <div class="sub-title">楼层列表<span class="sub-count">共 {{ floors.length }} 层</span></div>
            <el-table :data="floors" size="small" stripe empty-text="该楼宇下暂无楼层">
              <el-table-column prop="floorName" label="楼层" min-width="120" />
              <el-table-column label="楼层号" width="90" align="center">
                <template #default="{ row }"><span class="mono">{{ row.floorNo }}</span></template>
              </el-table-column>
              <el-table-column prop="usageType" label="用途" width="90">
                <template #default="{ row }">{{ row.usageType || '—' }}</template>
              </el-table-column>
              <el-table-column label="面积" width="110">
                <template #default="{ row }">{{ row.area ? row.area + ' ㎡' : '—' }}</template>
              </el-table-column>
              <el-table-column prop="roomCount" label="机房" width="80" align="center" />
              <el-table-column prop="deviceCount" label="设备" width="80" align="center" />
              <el-table-column label="操作" width="100" align="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="selectNode('f-' + row.id)">查看</el-button>
                </template>
              </el-table-column>
            </el-table>
          </template>

          <!-- 楼层 -->
          <template v-else-if="node.type === 'floor' && floor">
            <div class="stat-row">
              <div class="stat-item"><div class="s-label">机房</div><div class="s-value">{{ floor.roomCount }}<em>间</em></div></div>
              <div class="stat-item"><div class="s-label">设备</div><div class="s-value">{{ floor.deviceCount }}<em>台</em></div></div>
              <div class="stat-item"><div class="s-label">楼层号</div><div class="s-value small">{{ floor.floorNo }}</div></div>
              <div class="stat-item"><div class="s-label">用途</div><div class="s-value small">{{ floor.usageType || '未标注' }}</div></div>
              <div class="stat-item"><div class="s-label">面积</div><div class="s-value small">{{ floor.area ? floor.area + ' ㎡' : '—' }}</div></div>
            </div>
            <el-descriptions :column="3" border size="small" class="detail-desc">
              <el-descriptions-item label="所属楼宇">{{ floor.buildingName }}</el-descriptions-item>
              <el-descriptions-item label="楼层名称">{{ floor.floorName }}</el-descriptions-item>
              <el-descriptions-item label="楼层号">{{ floor.floorNo }}</el-descriptions-item>
            </el-descriptions>
            <div class="text-block" v-if="floor.description">
              <div class="block-label">楼层说明</div>
              <p>{{ floor.description }}</p>
            </div>

            <div class="sub-title">机房列表<span class="sub-count">共 {{ rooms.length }} 间</span></div>
            <el-table :data="rooms" size="small" stripe empty-text="该楼层下暂无机房">
              <el-table-column prop="roomCode" label="机房编号" min-width="120">
                <template #default="{ row }"><span class="mono">{{ row.roomCode }}</span></template>
              </el-table-column>
              <el-table-column prop="roomName" label="机房名称" min-width="130" />
              <el-table-column prop="roomType" label="类型" width="100" />
              <el-table-column prop="location" label="位置" min-width="150">
                <template #default="{ row }">{{ row.location || '—' }}</template>
              </el-table-column>
              <el-table-column prop="managerName" label="负责人" width="90">
                <template #default="{ row }">{{ row.managerName || '—' }}</template>
              </el-table-column>
              <el-table-column prop="deviceCount" label="设备" width="80" align="center" />
              <el-table-column label="操作" width="100" align="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="selectNode('r-' + row.id)">查看</el-button>
                </template>
              </el-table-column>
            </el-table>
          </template>

          <!-- 机房 -->
          <template v-else-if="node.type === 'room' && room">
            <div class="stat-row">
              <div class="stat-item"><div class="s-label">设备</div><div class="s-value">{{ room.deviceCount }}<em>台</em></div></div>
              <div class="stat-item"><div class="s-label">温度</div><div class="s-value small">{{ room.temperature != null ? room.temperature + ' ℃' : '—' }}</div></div>
              <div class="stat-item"><div class="s-label">湿度</div><div class="s-value small">{{ room.humidity != null ? room.humidity + ' %' : '—' }}</div></div>
              <div class="stat-item"><div class="s-label">面积</div><div class="s-value small">{{ room.area ? room.area + ' ㎡' : '—' }}</div></div>
              <div class="stat-item"><div class="s-label">状态</div><div class="s-value small">{{ room.status === 1 ? '正常' : '停用' }}</div></div>
            </div>
            <el-descriptions :column="3" border size="small" class="detail-desc">
              <el-descriptions-item label="机房编号"><span class="mono">{{ room.roomCode }}</span></el-descriptions-item>
              <el-descriptions-item label="机房类型">{{ room.roomType }}</el-descriptions-item>
              <el-descriptions-item label="所属楼宇">{{ room.buildingName }}</el-descriptions-item>
              <el-descriptions-item label="所属楼层">{{ room.floorName }}</el-descriptions-item>
              <el-descriptions-item label="机房位置">{{ room.location || '—' }}</el-descriptions-item>
              <el-descriptions-item label="负责人">{{ room.managerName || '—' }} {{ room.managerPhone || '' }}</el-descriptions-item>
            </el-descriptions>
            <div class="text-block" v-if="room.remark">
              <div class="block-label">备注</div>
              <p>{{ room.remark }}</p>
            </div>

            <div class="sub-title">机房内设备<span class="sub-count">共 {{ roomDevices.length }} 台</span></div>
            <el-table :data="roomDevices" size="small" stripe empty-text="该机房内暂无设备">
              <el-table-column prop="deviceCode" label="设备编号" min-width="130">
                <template #default="{ row }"><span class="mono">{{ row.deviceCode }}</span></template>
              </el-table-column>
              <el-table-column prop="deviceName" label="设备名称" min-width="170" />
              <el-table-column prop="typeName" label="类型" width="100" />
              <el-table-column label="IP 地址" width="130">
                <template #default="{ row }"><span class="mono">{{ row.ipAddress || '—' }}</span></template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="statusTagType(row.status)" size="small">{{ row.statusName }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="100" align="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="selectNode('d-' + row.id)">查看</el-button>
                </template>
              </el-table-column>
            </el-table>
          </template>

          <!-- 设备 -->
          <template v-else-if="node.type === 'device' && device">
            <div class="stat-row">
              <div class="stat-item"><div class="s-label">运行状态</div><div class="s-value small">{{ device.statusName }}</div></div>
              <div class="stat-item"><div class="s-label">设备类型</div><div class="s-value small">{{ device.typeName }}</div></div>
              <div class="stat-item"><div class="s-label">端口数</div><div class="s-value small">{{ device.portCount || '—' }}</div></div>
              <div class="stat-item"><div class="s-label">固件版本</div><div class="s-value small">{{ device.firmware || '—' }}</div></div>
              <div class="stat-item"><div class="s-label">最后检测</div><div class="s-value mini">{{ device.lastCheckTime || '—' }}</div></div>
            </div>
            <el-descriptions :column="3" border size="small" class="detail-desc">
              <el-descriptions-item label="设备编号"><span class="mono">{{ device.deviceCode }}</span></el-descriptions-item>
              <el-descriptions-item label="设备名称">{{ device.deviceName }}</el-descriptions-item>
              <el-descriptions-item label="厂商 / 型号">{{ device.brand || '—' }} {{ device.model || '' }}</el-descriptions-item>
              <el-descriptions-item label="IP 地址"><span class="mono">{{ device.ipAddress }}</span></el-descriptions-item>
              <el-descriptions-item label="MAC 地址"><span class="mono">{{ device.macAddress || '—' }}</span></el-descriptions-item>
              <el-descriptions-item label="所属位置">{{ device.buildingName }} / {{ device.floorName }} / {{ device.roomName || '—' }}</el-descriptions-item>
            </el-descriptions>
            <div class="text-block" v-if="device.remark">
              <div class="block-label">备注</div>
              <p>{{ device.remark }}</p>
            </div>
          </template>

          <el-empty v-else description="资源详情加载失败" :image-size="80" />
        </template>
        <el-empty v-else description="请选择左侧资源节点查看详情" :image-size="90" />
      </div>
    </div>

    <!-- 园区信息编辑 -->
    <el-dialog v-model="parkDialog" title="编辑园区信息" width="560px">
      <el-form ref="parkFormRef" :model="parkForm" :rules="parkRules" label-width="92px">
        <el-form-item label="园区名称" prop="parkName">
          <el-input v-model="parkForm.parkName" maxlength="80" />
        </el-form-item>
        <el-form-item label="园区地址" prop="address">
          <el-input v-model="parkForm.address" maxlength="200" />
        </el-form-item>
        <el-form-item label="占地面积" prop="area">
          <el-input-number v-model="parkForm.area" :min="0" :precision="2" :step="1000" controls-position="right" style="width: 200px" />
          <span class="unit">㎡</span>
        </el-form-item>
        <el-form-item label="负责人" prop="managerName">
          <el-input v-model="parkForm.managerName" maxlength="50" />
        </el-form-item>
        <el-form-item label="联系电话" prop="managerPhone">
          <el-input v-model="parkForm.managerPhone" maxlength="11" />
        </el-form-item>
        <el-form-item label="园区简介" prop="description">
          <el-input v-model="parkForm.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="parkDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitPark">保存</el-button>
      </template>
    </el-dialog>

    <!-- 楼宇 -->
    <el-dialog v-model="buildingDialog" :title="buildingForm.id ? '编辑楼宇' : '新增楼宇'" width="580px">
      <el-form ref="buildingFormRef" :model="buildingForm" :rules="buildingRules" label-width="92px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="楼宇编号" prop="buildingCode">
              <el-input v-model="buildingForm.buildingCode" placeholder="如 D" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="楼宇名称" prop="buildingName">
              <el-input v-model="buildingForm.buildingName" placeholder="如 孵化楼D栋" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="楼宇类型" prop="buildingType">
              <el-select v-model="buildingForm.buildingType" style="width: 100%">
                <el-option v-for="t in buildingTypes" :key="t" :label="t" :value="t" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="buildingForm.status">
                <el-radio :value="1">正常</el-radio>
                <el-radio :value="0">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="楼宇地址" prop="address">
          <el-input v-model="buildingForm.address" maxlength="200" placeholder="如 智慧园区北区 4 号" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="负责人" prop="managerName">
              <el-input v-model="buildingForm.managerName" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="managerPhone">
              <el-input v-model="buildingForm.managerPhone" maxlength="11" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="楼宇说明" prop="description">
          <el-input v-model="buildingForm.description" type="textarea" :rows="2" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="buildingDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitBuilding">保存</el-button>
      </template>
    </el-dialog>

    <!-- 楼层 -->
    <el-dialog v-model="floorDialog" :title="floorForm.id ? '编辑楼层' : '新增楼层'" width="520px">
      <el-form ref="floorFormRef" :model="floorForm" :rules="floorRules" label-width="92px">
        <el-form-item label="所属楼宇">
          <el-input :model-value="floorBuildingName" disabled />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="楼层号" prop="floorNo">
              <el-input-number v-model="floorForm.floorNo" :min="-10" :max="200" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="楼层名称" prop="floorName">
              <el-input v-model="floorForm.floorName" placeholder="如 A栋7层" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="面积" prop="area">
              <el-input-number v-model="floorForm.area" :min="0" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用途" prop="usageType">
              <el-select v-model="floorForm.usageType" clearable style="width: 100%">
                <el-option v-for="t in usageTypes" :key="t" :label="t" :value="t" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="说明" prop="description">
          <el-input v-model="floorForm.description" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="floorDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitFloor">保存</el-button>
      </template>
    </el-dialog>

    <!-- 机房 -->
    <el-dialog v-model="roomDialog" :title="roomForm.id ? '编辑机房' : '新增机房'" width="580px">
      <el-form ref="roomFormRef" :model="roomForm" :rules="roomRules" label-width="92px">
        <el-form-item label="所属楼宇">
          <el-input :model-value="roomBuildingName" disabled />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="所属楼层" prop="floorId">
              <el-select v-model="roomForm.floorId" style="width: 100%">
                <el-option v-for="f in roomFloorOptions" :key="f.id" :label="f.label" :value="f.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="机房编号" prop="roomCode">
              <el-input v-model="roomForm.roomCode" maxlength="32" placeholder="如 D-F1-01" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="机房名称" prop="roomName">
              <el-input v-model="roomForm.roomName" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="机房类型" prop="roomType">
              <el-select v-model="roomForm.roomType" style="width: 100%">
                <el-option v-for="t in roomTypes" :key="t" :label="t" :value="t" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="机房位置" prop="location">
          <el-input v-model="roomForm.location" maxlength="120" placeholder="如 A栋2层 201 室东侧" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="负责人" prop="managerName">
              <el-input v-model="roomForm.managerName" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="managerPhone">
              <el-input v-model="roomForm.managerPhone" maxlength="11" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="面积" prop="area">
              <el-input-number v-model="roomForm.area" :min="0" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="温度" prop="temperature">
              <el-input-number v-model="roomForm.temperature" :min="-20" :max="80" :precision="1" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="湿度" prop="humidity">
              <el-input-number v-model="roomForm.humidity" :min="0" :max="100" :precision="1" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="roomForm.status">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="roomForm.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roomDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRoom">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Delete,
  Edit,
  Plus,
  Refresh,
  Search,
  View
} from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import {
  createBuilding,
  createFloor,
  createRoom,
  deleteBuilding,
  deleteFloor,
  deleteRoom,
  floorOptions,
  getBuilding,
  getFloor,
  getParkInfo,
  getResourceTree,
  getRoom,
  pageFloors,
  pageRooms,
  updateBuilding,
  updateFloor,
  updateParkInfo,
  updateRoom
} from '@/api/park'
import { pageDevices, getDevice } from '@/api/device'

const router = useRouter()
const userStore = useUserStore()

const canEditPark = computed(() => userStore.hasPermission('park:info:edit'))
const canAddBuilding = computed(() => userStore.hasPermission('park:building:add'))
const canEditBuilding = computed(() => userStore.hasPermission('park:building:edit'))
const canDeleteBuilding = computed(() => userStore.hasPermission('park:building:delete'))
const canAddFloor = computed(() => userStore.hasPermission('park:floor:add'))
const canEditFloor = computed(() => userStore.hasPermission('park:floor:edit'))
const canDeleteFloor = computed(() => userStore.hasPermission('park:floor:delete'))
const canAddRoom = computed(() => userStore.hasPermission('park:room:add'))
const canEditRoom = computed(() => userStore.hasPermission('park:room:edit'))
const canDeleteRoom = computed(() => userStore.hasPermission('park:room:delete'))
const canViewDevice = computed(() => userStore.hasPermission('park:device:detail'))

const buildingTypes = ['办公', '研发', '教学', '宿舍', '综合']
const usageTypes = ['办公', '实验', '机房', '会议', '公共']
const roomTypes = ['核心机房', '楼层机房', '弱电间', '配线间']

const tree = ref(null)
const treeRef = ref()
const treeFilter = ref('')
const treeLoading = ref(false)
const treeProps = { label: 'name', children: 'children' }

const node = ref(null)
const detailLoading = ref(false)
const parkInfo = ref(null)
const building = ref(null)
const floors = ref([])
const floor = ref(null)
const rooms = ref([])
const room = ref(null)
const roomDevices = ref([])
const device = ref(null)

const saving = ref(false)

watch(treeFilter, (val) => {
  treeRef.value?.filter(val)
})

function filterNode(value, data) {
  if (!value) return true
  return (data.name || '').includes(value) || (data.code || '').includes(value)
}

function nodeIcon(type) {
  return {
    park: 'OfficeBuilding',
    building: 'House',
    floor: 'Grid',
    room: 'Box',
    device: 'Monitor'
  }[type] || 'Location'
}

function typeLabel(type) {
  return { park: '园区', building: '楼宇', floor: '楼层', room: '机房', device: '设备' }[type] || ''
}

function statusTagType(status) {
  return { 0: 'info', 1: 'success', 2: 'danger', 3: 'warning' }[status] || 'info'
}

async function loadTree(keepId) {
  treeLoading.value = true
  try {
    const res = await getResourceTree()
    tree.value = res.data
    await nextTick()
    if (keepId) {
      treeRef.value?.setCurrentKey(keepId)
    } else if (tree.value) {
      treeRef.value?.setCurrentKey('park')
      await handleNodeClick(tree.value)
    }
  } finally {
    treeLoading.value = false
  }
}

function selectNode(id) {
  const target = findNode(tree.value, id)
  if (target) {
    handleNodeClick(target)
    treeRef.value?.setCurrentKey(id)
  }
}

function findNode(current, id) {
  if (!current) return null
  if (current.id === id) return current
  for (const child of current.children || []) {
    const hit = findNode(child, id)
    if (hit) return hit
  }
  return null
}

function parseId(nodeId) {
  return nodeId.startsWith('park') ? null : Number(nodeId.split('-')[1])
}

async function handleNodeClick(data) {
  node.value = data
  detailLoading.value = true
  try {
    const id = parseId(data.id)
    if (data.type === 'park') {
      const res = await getParkInfo()
      parkInfo.value = res.data
    } else if (data.type === 'building') {
      building.value = (await getBuilding(id)).data
      const res = await pageFloors({ page: 1, size: 100, buildingId: id })
      floors.value = res.data.records || []
    } else if (data.type === 'floor') {
      floor.value = (await getFloor(id)).data
      const res = await pageRooms({ page: 1, size: 100, floorId: id })
      rooms.value = res.data.records || []
    } else if (data.type === 'room') {
      room.value = (await getRoom(id)).data
      const res = await pageDevices({ page: 1, size: 100, roomId: id })
      roomDevices.value = res.data.records || []
    } else if (data.type === 'device') {
      const res = await getDevice(id)
      device.value = res.data
    }
  } catch (e) {
    // 错误提示由请求拦截器统一处理
  } finally {
    detailLoading.value = false
  }
}

/* ---------------- 园区信息编辑 ---------------- */
const parkDialog = ref(false)
const parkFormRef = ref()
const parkForm = reactive({
  parkName: '',
  address: '',
  area: null,
  managerName: '',
  managerPhone: '',
  description: ''
})

const parkRules = {
  parkName: [{ required: true, message: '请输入园区名称', trigger: 'blur' }],
  managerPhone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

function openParkEdit() {
  Object.assign(parkForm, {
    parkName: parkInfo.value?.parkName || '',
    address: parkInfo.value?.address || '',
    area: parkInfo.value?.area ?? null,
    managerName: parkInfo.value?.managerName || '',
    managerPhone: parkInfo.value?.managerPhone || '',
    description: parkInfo.value?.description || ''
  })
  parkDialog.value = true
}

async function submitPark() {
  await parkFormRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      await updateParkInfo({ ...parkForm })
      ElMessage.success('园区信息已保存')
      parkDialog.value = false
      await loadTree('park')
      parkInfo.value = (await getParkInfo()).data
    } finally {
      saving.value = false
    }
  })
}

/* ---------------- 楼宇 ---------------- */
const buildingDialog = ref(false)
const buildingFormRef = ref()
const buildingForm = reactive({
  id: null,
  buildingCode: '',
  buildingName: '',
  buildingType: '办公',
  address: '',
  managerName: '',
  managerPhone: '',
  description: '',
  status: 1
})

const buildingRules = {
  buildingCode: [
    { required: true, message: '请输入楼宇编号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9-]{1,32}$/, message: '只能包含字母、数字和中划线', trigger: 'blur' }
  ],
  buildingName: [{ required: true, message: '请输入楼宇名称', trigger: 'blur' }],
  buildingType: [{ required: true, message: '请选择楼宇类型', trigger: 'change' }],
  managerPhone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

function openBuildingCreate() {
  Object.assign(buildingForm, {
    id: null,
    buildingCode: '',
    buildingName: '',
    buildingType: '办公',
    address: '',
    managerName: '',
    managerPhone: '',
    description: '',
    status: 1
  })
  buildingDialog.value = true
}

function openBuildingEdit() {
  const b = building.value
  Object.assign(buildingForm, {
    id: b.id,
    buildingCode: b.buildingCode,
    buildingName: b.buildingName,
    buildingType: b.buildingType,
    address: b.address || '',
    managerName: b.managerName || '',
    managerPhone: b.managerPhone || '',
    description: b.description || '',
    status: b.status
  })
  buildingDialog.value = true
}

async function submitBuilding() {
  await buildingFormRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        buildingCode: buildingForm.buildingCode,
        buildingName: buildingForm.buildingName,
        buildingType: buildingForm.buildingType,
        address: buildingForm.address,
        managerName: buildingForm.managerName,
        managerPhone: buildingForm.managerPhone,
        description: buildingForm.description,
        status: buildingForm.status
      }
      if (buildingForm.id) {
        await updateBuilding(buildingForm.id, payload)
        ElMessage.success('楼宇已更新')
        buildingDialog.value = false
        await loadTree('b-' + buildingForm.id)
        building.value = (await getBuilding(buildingForm.id)).data
      } else {
        const res = await createBuilding(payload)
        ElMessage.success('楼宇新增成功')
        buildingDialog.value = false
        await loadTree('b-' + res.data)
        const res2 = await getBuilding(res.data)
        building.value = res2.data
        await handleNodeClick({ id: 'b-' + res.data, type: 'building', name: res2.data.buildingName })
      }
    } finally {
      saving.value = false
    }
  })
}

async function handleDeleteBuilding() {
  try {
    await ElMessageBox.confirm(
      `删除楼宇「${building.value.buildingName}」？仅当该楼宇下无楼层、机房与设备时才允许删除。`,
      '删除楼宇',
      { type: 'warning', confirmButtonText: '确定删除' }
    )
  } catch (e) {
    return
  }
  await deleteBuilding(building.value.id)
  ElMessage.success('楼宇已删除')
  building.value = null
  node.value = null
  await loadTree()
  building.value = null
}

/* ---------------- 楼层 ---------------- */
const floorDialog = ref(false)
const floorFormRef = ref()
const floorBuildingName = ref('')
const floorForm = reactive({
  id: null,
  buildingId: null,
  floorNo: 1,
  floorName: '',
  area: null,
  usageType: '办公',
  description: ''
})

const floorRules = {
  floorNo: [{ required: true, message: '请输入楼层号', trigger: 'blur' }],
  floorName: [{ required: true, message: '请输入楼层名称', trigger: 'blur' }]
}

function openFloorCreate() {
  const maxNo = floors.value.reduce((max, f) => Math.max(max, f.floorNo), 0)
  Object.assign(floorForm, {
    id: null,
    buildingId: building.value.id,
    floorNo: maxNo + 1,
    floorName: `${building.value.buildingName.replace(/[（(].*$/, '')}${maxNo + 1}层`,
    area: null,
    usageType: '办公',
    description: ''
  })
  floorBuildingName.value = building.value.buildingName
  floorDialog.value = true
}

function openFloorEdit() {
  const f = floor.value
  Object.assign(floorForm, {
    id: f.id,
    buildingId: f.buildingId,
    floorNo: f.floorNo,
    floorName: f.floorName,
    area: f.area ?? null,
    usageType: f.usageType || '',
    description: f.description || ''
  })
  floorBuildingName.value = f.buildingName
  floorDialog.value = true
}

async function submitFloor() {
  await floorFormRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        buildingId: floorForm.buildingId,
        floorNo: floorForm.floorNo,
        floorName: floorForm.floorName,
        area: floorForm.area,
        usageType: floorForm.usageType,
        description: floorForm.description
      }
      if (floorForm.id) {
        await updateFloor(floorForm.id, payload)
        ElMessage.success('楼层已更新')
        floorDialog.value = false
        await loadTree('f-' + floorForm.id)
        floor.value = (await getFloor(floorForm.id)).data
      } else {
        const res = await createFloor(payload)
        ElMessage.success('楼层新增成功')
        floorDialog.value = false
        const newId = res.data
        await loadTree('f-' + newId)
        const created = (await getFloor(newId)).data
        node.value = { id: 'f-' + newId, type: 'floor', name: created.floorName }
        await handleNodeClick(node.value)
      }
    } finally {
      saving.value = false
    }
  })
}

async function handleDeleteFloor() {
  try {
    await ElMessageBox.confirm(
      `删除楼层「${floor.value.floorName}」？仅当该楼层下无机房与设备时才允许删除。`,
      '删除楼层',
      { type: 'warning', confirmButtonText: '确定删除' }
    )
  } catch (e) {
    return
  }
  await deleteFloor(floor.value.id)
  ElMessage.success('楼层已删除')
  const buildingId = floor.value.buildingId
  floor.value = null
  await loadTree('b-' + buildingId)
  await handleNodeClick({ id: 'b-' + buildingId, type: 'building', name: '' })
}

/* ---------------- 机房 ---------------- */
const roomDialog = ref(false)
const roomFormRef = ref()
const roomBuildingName = ref('')
const roomFloorOptions = ref([])
const roomForm = reactive({
  id: null,
  buildingId: null,
  floorId: null,
  roomCode: '',
  roomName: '',
  roomType: '楼层机房',
  location: '',
  managerName: '',
  managerPhone: '',
  area: null,
  temperature: null,
  humidity: null,
  status: 1,
  remark: ''
})

const roomRules = {
  floorId: [{ required: true, message: '请选择所属楼层', trigger: 'change' }],
  roomCode: [
    { required: true, message: '请输入机房编号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9-]{1,32}$/, message: '只能包含字母、数字和中划线', trigger: 'blur' }
  ],
  roomName: [{ required: true, message: '请输入机房名称', trigger: 'blur' }],
  roomType: [{ required: true, message: '请选择机房类型', trigger: 'change' }],
  managerPhone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

async function loadRoomFloorOptions(buildingId) {
  const res = await floorOptions(buildingId)
  roomFloorOptions.value = res.data || []
}

async function openRoomCreate() {
  const f = floor.value
  await loadRoomFloorOptions(f.buildingId)
  Object.assign(roomForm, {
    id: null,
    buildingId: f.buildingId,
    floorId: f.id,
    roomCode: '',
    roomName: '',
    roomType: '楼层机房',
    location: '',
    managerName: '',
    managerPhone: '',
    area: null,
    temperature: null,
    humidity: null,
    status: 1,
    remark: ''
  })
  roomBuildingName.value = f.buildingName
  roomDialog.value = true
}

async function openRoomEdit() {
  const r = room.value
  await loadRoomFloorOptions(r.buildingId)
  Object.assign(roomForm, {
    id: r.id,
    buildingId: r.buildingId,
    floorId: r.floorId,
    roomCode: r.roomCode,
    roomName: r.roomName,
    roomType: r.roomType,
    location: r.location || '',
    managerName: r.managerName || '',
    managerPhone: r.managerPhone || '',
    area: r.area ?? null,
    temperature: r.temperature ?? null,
    humidity: r.humidity ?? null,
    status: r.status,
    remark: r.remark || ''
  })
  roomBuildingName.value = r.buildingName
  roomDialog.value = true
}

async function submitRoom() {
  await roomFormRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        buildingId: roomForm.buildingId,
        floorId: roomForm.floorId,
        roomCode: roomForm.roomCode,
        roomName: roomForm.roomName,
        roomType: roomForm.roomType,
        location: roomForm.location,
        managerName: roomForm.managerName,
        managerPhone: roomForm.managerPhone,
        area: roomForm.area,
        temperature: roomForm.temperature,
        humidity: roomForm.humidity,
        status: roomForm.status,
        remark: roomForm.remark
      }
      if (roomForm.id) {
        await updateRoom(roomForm.id, payload)
        ElMessage.success('机房已更新')
        roomDialog.value = false
        await loadTree('r-' + roomForm.id)
        room.value = (await getRoom(roomForm.id)).data
      } else {
        const res = await createRoom(payload)
        ElMessage.success('机房新增成功')
        roomDialog.value = false
        const newId = res.data
        await loadTree('r-' + newId)
        const created = (await getRoom(newId)).data
        node.value = { id: 'r-' + newId, type: 'room', name: created.roomName }
        await handleNodeClick(node.value)
      }
    } finally {
      saving.value = false
    }
  })
}

async function handleDeleteRoom() {
  try {
    await ElMessageBox.confirm(
      `删除机房「${room.value.roomName}」？仅当机房内无设备时才允许删除。`,
      '删除机房',
      { type: 'warning', confirmButtonText: '确定删除' }
    )
  } catch (e) {
    return
  }
  await deleteRoom(room.value.id)
  ElMessage.success('机房已删除')
  const floorId = room.value.floorId
  room.value = null
  await loadTree('f-' + floorId)
  await handleNodeClick({ id: 'f-' + floorId, type: 'floor', name: '' })
}

function goDeviceDetail() {
  router.push(`/device/detail/${parseId(node.value.id)}`)
}

onMounted(() => {
  loadTree()
})
</script>

<style scoped lang="scss">
.title-actions {
  display: flex;
  gap: 8px;
}

.resource-layout {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

/* ---------- 左侧树 ---------- */
.tree-card {
  width: 320px;
  flex: none;
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: var(--park-radius-lg);
  box-shadow: var(--park-shadow);
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 150px);
  position: sticky;
  top: 16px;
}

.tree-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px 8px;
}

.tree-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--park-text);
}

.tree-filter {
  padding: 0 14px 10px;
  width: 100%;
}

.tree-scroll {
  flex: 1;
  overflow: auto;
  padding: 0 8px 8px;
  min-height: 220px;

  :deep(.el-tree-node__content) {
    height: 32px;
    border-radius: 5px;
  }

  :deep(.el-tree-node.is-current > .el-tree-node__content) {
    background: #eaf2ff;
    color: var(--park-primary);
  }
}

.tree-node {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 1;
  min-width: 0;
  padding-right: 4px;
  font-size: 13px;
}

.node-icon {
  font-size: 14px;
  color: #6b83a4;
  flex: none;
}

.t-park .node-icon {
  color: var(--park-primary);
}

.t-building .node-icon {
  color: #2f9bd6;
}

.t-floor .node-icon {
  color: #12b76a;
}

.t-room .node-icon {
  color: #f79009;
}

.t-device .node-icon {
  color: #8b93a7;
}

.node-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
}

.node-count {
  flex: none;
  min-width: 22px;
  padding: 0 5px;
  height: 17px;
  line-height: 17px;
  text-align: center;
  font-size: 11px;
  border-radius: 9px;
  background: #eef3fb;
  color: #6b83a4;
  font-family: 'Consolas', monospace;
}

.tree-foot {
  flex: none;
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 8px 14px;
  border-top: 1px solid var(--park-border);
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.legend {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  display: inline-block;

  &.online {
    background: var(--park-success);
  }

  &.fault {
    background: var(--park-danger);
  }
}

/* ---------- 右侧详情 ---------- */
.detail-card {
  flex: 1;
  min-width: 0;
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: var(--park-radius-lg);
  box-shadow: var(--park-shadow);
  padding: 16px 18px 20px;
  min-height: calc(100vh - 150px);
}

.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--park-border);
  margin-bottom: 16px;
}

.detail-title {
  display: flex;
  gap: 11px;
  align-items: center;
  min-width: 0;
}

.head-icon {
  width: 38px;
  height: 38px;
  border-radius: 9px;
  background: #eaf2ff;
  color: var(--park-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  flex: none;
}

.d-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--park-text);
  line-height: 1.3;
}

.d-meta {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-top: 4px;
  font-size: 12px;
  flex-wrap: wrap;
}

.type-chip {
  padding: 1px 7px;
  border-radius: 3px;
  background: #eef3fb;
  color: #4c6b96;
  font-size: 11px;
}

.detail-actions {
  display: flex;
  gap: 8px;
  flex: none;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 16px;
}

.stat-item {
  background: #f7f9fd;
  border: 1px solid #eef2f8;
  border-radius: 8px;
  padding: 10px 12px;
}

.s-label {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.s-value {
  margin-top: 4px;
  font-size: 20px;
  font-weight: 600;
  color: var(--park-text);
  font-family: 'DIN Alternate', 'Roboto Mono', monospace;

  em {
    font-style: normal;
    font-size: 11px;
    color: var(--park-text-placeholder);
    margin-left: 3px;
    font-weight: 400;
  }

  &.small {
    font-size: 15px;
    font-family: inherit;
    font-weight: 500;
  }

  &.mini {
    font-size: 12px;
    font-family: 'Consolas', monospace;
    font-weight: 400;
    color: #45536b;
  }
}

.detail-desc {
  margin-bottom: 14px;

  :deep(.el-descriptions__label) {
    color: var(--park-text-secondary);
    width: 92px;
  }
}

.text-block {
  background: #fbfcfe;
  border: 1px dashed #e3e9f2;
  border-radius: 7px;
  padding: 10px 12px;
  margin-bottom: 16px;

  .block-label {
    font-size: 12px;
    color: var(--park-text-placeholder);
    margin-bottom: 4px;
  }

  p {
    margin: 0;
    font-size: 13px;
    line-height: 1.7;
    color: #45536b;
  }
}

.sub-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--park-text);
  margin: 6px 0 8px;

  &::before {
    content: '';
    width: 3px;
    height: 12px;
    background: var(--park-primary);
    border-radius: 2px;
  }
}

.sub-count {
  font-size: 12px;
  font-weight: 400;
  color: var(--park-text-placeholder);
}

.unit {
  margin-left: 8px;
  font-size: 12px;
  color: var(--park-text-placeholder);
}

@media (max-width: 1280px) {
  .stat-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
