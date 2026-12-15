<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        网络设备管理
        <span class="title-desc">设备档案、位置与运行状态管理</span>
      </span>
      <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openCreate">新增设备</el-button>
    </div>

    <!-- 状态统计 -->
    <div class="stat-grid">
      <div class="stat-card" :class="{ active: query.status === null }" @click="filterByStatus(null)">
        <div class="stat-icon total"><el-icon><Cpu /></el-icon></div>
        <div class="stat-body">
          <div class="stat-label">设备总数</div>
          <div class="stat-value">{{ stats.total }}<em>台</em></div>
        </div>
      </div>
      <div class="stat-card" :class="{ active: query.status === 1 }" @click="filterByStatus(1)">
        <div class="stat-icon online"><el-icon><CircleCheck /></el-icon></div>
        <div class="stat-body">
          <div class="stat-label">在线设备</div>
          <div class="stat-value">{{ stats.online }}<em>台</em></div>
        </div>
        <span class="stat-rate">{{ stats.onlineRate }}%</span>
      </div>
      <div class="stat-card" :class="{ active: query.status === 0 }" @click="filterByStatus(0)">
        <div class="stat-icon offline"><el-icon><CircleClose /></el-icon></div>
        <div class="stat-body">
          <div class="stat-label">离线设备</div>
          <div class="stat-value">{{ stats.offline }}<em>台</em></div>
        </div>
      </div>
      <div class="stat-card" :class="{ active: query.status === 2 }" @click="filterByStatus(2)">
        <div class="stat-icon fault"><el-icon><WarningFilled /></el-icon></div>
        <div class="stat-body">
          <div class="stat-label">故障设备</div>
          <div class="stat-value">{{ stats.fault }}<em>台</em></div>
        </div>
      </div>
      <div class="stat-card" :class="{ active: query.status === 3 }" @click="filterByStatus(3)">
        <div class="stat-icon maintain"><el-icon><Tools /></el-icon></div>
        <div class="stat-body">
          <div class="stat-label">维护中</div>
          <div class="stat-value">{{ stats.maintenance }}<em>台</em></div>
        </div>
      </div>
    </div>

    <!-- 查询条件 -->
    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        placeholder="设备编号 / 名称 / 厂商 / 型号"
        :prefix-icon="Search"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-input
        v-model="query.ip"
        placeholder="IP 地址"
        clearable
        class="ip-input"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.deviceTypeId" placeholder="全部类型" clearable @change="handleSearch">
        <el-option v-for="t in typeOptions" :key="t.id" :label="t.label" :value="t.id" />
      </el-select>
      <el-select v-model="query.buildingId" placeholder="全部楼宇" clearable @change="handleSearch">
        <el-option v-for="b in buildingOptions" :key="b.id" :label="b.label" :value="b.id" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable @change="handleSearch">
        <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <div class="filter-actions">
        <el-button @click="handleReset">重置</el-button>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      </div>
    </div>

    <!-- 设备列表 -->
    <div class="table-card">
      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">共 {{ total }} 台设备</span>
          <el-tag v-if="query.status !== null" size="small" closable @close="filterByStatus(null)">
            状态：{{ statusLabel(query.status) }}
          </el-tag>
        </div>
        <div class="toolbar-right">
          <el-button :icon="Refresh" circle @click="loadAll" />
        </div>
      </div>

      <el-table :data="list" v-loading="loading" row-key="id" stripe empty-text="没有符合条件的设备">
        <el-table-column label="设备" min-width="220">
          <template #default="{ row }">
            <div class="device-cell">
              <div class="device-icon" :class="'s-' + row.status">
                <el-icon><component :is="typeIcon(row.typeCode)" /></el-icon>
              </div>
              <div class="device-cell-text">
                <div class="d-name">{{ row.deviceName }}</div>
                <div class="d-code mono">{{ row.deviceCode }}</div>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="类型" width="108">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.typeName }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column label="IP / MAC" min-width="170">
          <template #default="{ row }">
            <div class="mono net-line">{{ row.ipAddress || '—' }}</div>
            <div class="sub-line mono">{{ row.macAddress || '—' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="所属位置" min-width="210">
          <template #default="{ row }">
            <div class="loc-line">{{ row.buildingName || '—' }} / {{ row.floorName || '—' }}</div>
            <div class="sub-line">{{ row.roomName || '未归属机房' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small" effect="dark">{{ row.statusName }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column label="最后检测" width="156">
          <template #default="{ row }">
            <div class="sub-line">{{ row.lastCheckTime || '—' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="212" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canDetail" link type="primary" @click="goDetail(row)">详情</el-button>
            <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canStatus" link type="warning" @click="openStatus(row)">状态</el-button>
            <el-button v-if="canDelete" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="load"
          @size-change="handleSearch"
        />
      </div>
    </div>

    <!-- 新增 / 编辑设备 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑设备' : '新增设备'"
      width="760px"
      top="6vh"
      @closed="formRef?.clearValidate()"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="96px">
        <div class="form-section">基础信息</div>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="设备编号" prop="deviceCode">
              <el-input v-model="form.deviceCode" placeholder="如 SW-D-F1-01" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备名称" prop="deviceName">
              <el-input v-model="form.deviceName" placeholder="如 D栋1层接入交换机" maxlength="80" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="设备类型" prop="deviceTypeId">
              <el-select v-model="form.deviceTypeId" placeholder="请选择设备类型" style="width: 100%">
                <el-option v-for="t in typeOptions" :key="t.id" :label="t.label" :value="t.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备状态" prop="status">
              <el-select v-model="form.status" style="width: 100%">
                <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="厂商" prop="brand">
              <el-input v-model="form.brand" placeholder="如 华为" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="型号" prop="model">
              <el-input v-model="form.model" placeholder="如 S5735-L24T4S" maxlength="80" />
            </el-form-item>
          </el-col>
        </el-row>

        <div class="form-section">网络信息</div>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="IP 地址" prop="ipAddress">
              <el-input v-model="form.ipAddress" placeholder="如 10.10.1.100" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="MAC 地址" prop="macAddress">
              <el-input v-model="form.macAddress" placeholder="00-1A-2B-3C-4D-5E" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="固件版本" prop="firmware">
              <el-input v-model="form.firmware" placeholder="如 V200R021C00" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="端口数" prop="portCount">
              <el-input-number v-model="form.portCount" :min="1" :max="1024" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <div class="form-section">位置信息</div>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="所属楼宇" prop="buildingId">
              <el-select v-model="form.buildingId" placeholder="请选择楼宇" style="width: 100%" @change="onBuildingChange">
                <el-option v-for="b in buildingOptions" :key="b.id" :label="b.label" :value="b.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属楼层" prop="floorId">
              <el-select v-model="form.floorId" placeholder="请先选择楼宇" style="width: 100%" @change="onFloorChange">
                <el-option v-for="f in floorOptions" :key="f.id" :label="f.label" :value="f.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="所属机房" prop="roomId">
              <el-select v-model="form.roomId" placeholder="可不选，表示未归属机房" clearable style="width: 100%">
                <el-option v-for="r in roomOptions" :key="r.id" :label="r.label" :value="r.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="安装位置" prop="installPosition">
              <el-input v-model="form.installPosition" placeholder="如 机柜 D1-02 U18" maxlength="100" />
            </el-form-item>
          </el-col>
        </el-row>

        <div class="form-section">其他信息</div>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="采购日期" prop="purchaseDate">
              <el-date-picker v-model="form.purchaseDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保修到期" prop="warrantyDate">
              <el-date-picker v-model="form.warrantyDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 状态变更 -->
    <el-dialog v-model="statusDialog" title="变更设备状态" width="460px">
      <div class="status-target">
        <span class="mono">{{ statusTarget?.deviceCode }}</span>
        <span>{{ statusTarget?.deviceName }}</span>
        <el-tag :type="statusTagType(statusTarget?.status)" size="small">{{ statusTarget?.statusName }}</el-tag>
      </div>
      <el-form label-width="82px">
        <el-form-item label="目标状态">
          <el-radio-group v-model="statusForm.status">
            <el-radio-button v-for="s in statusOptions" :key="s.value" :value="s.value">{{ s.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="变更原因">
          <el-input v-model="statusForm.reason" type="textarea" :rows="3" maxlength="200" show-word-limit
                    placeholder="如：端口无光，判定设备离线；割接维护等" />
        </el-form-item>
      </el-form>
      <div class="status-tip">状态变更会写入设备状态历史，可在设备详情「运行状态」中查看。</div>
      <template #footer>
        <el-button @click="statusDialog = false">取消</el-button>
        <el-button type="primary" :loading="statusSaving" @click="submitStatus">确定变更</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  CircleCheck,
  CircleClose,
  Cpu,
  Plus,
  Refresh,
  Search,
  Tools,
  WarningFilled
} from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import {
  createDevice,
  deleteDevice,
  deviceStats,
  deviceTypeOptions,
  pageDevices,
  updateDevice,
  updateDeviceStatus
} from '@/api/device'
import { buildingOptions as fetchBuildings, floorOptions as fetchFloors, roomOptions as fetchRooms } from '@/api/park'

const router = useRouter()
const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPermission('park:device:add'))
const canEdit = computed(() => userStore.hasPermission('park:device:edit'))
const canDelete = computed(() => userStore.hasPermission('park:device:delete'))
const canStatus = computed(() => userStore.hasPermission('park:device:status'))
const canDetail = computed(() => userStore.hasPermission('park:device:detail'))

const statusOptions = [
  { value: 1, label: '在线' },
  { value: 0, label: '离线' },
  { value: 2, label: '故障' },
  { value: 3, label: '维护中' }
]

function statusLabel(status) {
  return statusOptions.find((s) => s.value === status)?.label || '未知'
}

function statusTagType(status) {
  return { 0: 'info', 1: 'success', 2: 'danger', 3: 'warning' }[status] || 'info'
}

function typeIcon(typeCode) {
  return {
    SWITCH: 'Connection',
    ROUTER: 'Share',
    AP: 'Wifi',
    FIREWALL: 'Lock',
    SERVER: 'Cpu'
  }[typeCode] || 'Monitor'
}

const stats = ref({ total: 0, online: 0, offline: 0, fault: 0, maintenance: 0, onlineRate: 0 })
const list = ref([])
const total = ref(0)
const loading = ref(false)
const typeOptions = ref([])
const buildingOptions = ref([])
const floorOptions = ref([])
const roomOptions = ref([])

const query = reactive({
  page: 1,
  size: 10,
  keyword: '',
  ip: '',
  deviceTypeId: null,
  buildingId: null,
  status: null
})

async function loadStats() {
  try {
    const res = await deviceStats()
    stats.value = res.data
  } catch (e) {
    stats.value = { total: 0, online: 0, offline: 0, fault: 0, maintenance: 0, onlineRate: 0 }
  }
}

async function load() {
  loading.value = true
  try {
    const res = await pageDevices({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      ip: query.ip || undefined,
      deviceTypeId: query.deviceTypeId || undefined,
      buildingId: query.buildingId || undefined,
      status: query.status ?? undefined
    })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function loadAll() {
  loadStats()
  load()
}

function handleSearch() {
  query.page = 1
  loadAll()
}

function handleReset() {
  query.keyword = ''
  query.ip = ''
  query.deviceTypeId = null
  query.buildingId = null
  query.status = null
  handleSearch()
}

function filterByStatus(status) {
  query.status = status
  query.page = 1
  loadAll()
}

function goDetail(row) {
  router.push(`/device/detail/${row.id}`)
}

/* ---------------- 新增 / 编辑 ---------------- */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const isEdit = computed(() => !!form.id)

const defaultForm = () => ({
  id: null,
  deviceCode: '',
  deviceName: '',
  deviceTypeId: null,
  brand: '',
  model: '',
  ipAddress: '',
  macAddress: '',
  buildingId: null,
  floorId: null,
  roomId: null,
  installPosition: '',
  status: 1,
  firmware: '',
  portCount: null,
  purchaseDate: null,
  warrantyDate: null,
  remark: ''
})

const form = reactive(defaultForm())

const formRules = {
  deviceCode: [
    { required: true, message: '请输入设备编号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9-]{2,32}$/, message: '只能包含字母、数字和中划线，2-32 位', trigger: 'blur' }
  ],
  deviceName: [{ required: true, message: '请输入设备名称', trigger: 'blur' }],
  deviceTypeId: [{ required: true, message: '请选择设备类型', trigger: 'change' }],
  ipAddress: [
    { required: true, message: '请输入 IP 地址', trigger: 'blur' },
    {
      pattern: /^((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\.){3}(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)$/,
      message: 'IP 地址格式不正确',
      trigger: 'blur'
    }
  ],
  macAddress: [
    { pattern: /^$|^([0-9A-Fa-f]{2}[-:]){5}[0-9A-Fa-f]{2}$/, message: 'MAC 格式如 00-1A-2B-3C-4D-5E', trigger: 'blur' }
  ],
  buildingId: [{ required: true, message: '请选择所属楼宇', trigger: 'change' }],
  floorId: [{ required: true, message: '请选择所属楼层', trigger: 'change' }],
  status: [{ required: true, message: '请选择设备状态', trigger: 'change' }]
}

async function onBuildingChange(buildingId) {
  form.floorId = null
  form.roomId = null
  floorOptions.value = []
  roomOptions.value = []
  if (buildingId) {
    const res = await fetchFloors(buildingId)
    floorOptions.value = res.data || []
  }
}

async function onFloorChange(floorId) {
  form.roomId = null
  roomOptions.value = []
  if (floorId) {
    const res = await fetchRooms({ floorId })
    roomOptions.value = res.data || []
  }
}

function openCreate() {
  Object.assign(form, defaultForm())
  floorOptions.value = []
  roomOptions.value = []
  dialogVisible.value = true
}

async function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    deviceCode: row.deviceCode,
    deviceName: row.deviceName,
    deviceTypeId: row.deviceTypeId,
    brand: row.brand || '',
    model: row.model || '',
    ipAddress: row.ipAddress || '',
    macAddress: row.macAddress || '',
    buildingId: row.buildingId,
    floorId: row.floorId,
    roomId: row.roomId,
    installPosition: row.installPosition || '',
    status: row.status,
    firmware: row.firmware || '',
    portCount: row.portCount,
    purchaseDate: row.purchaseDate || null,
    warrantyDate: row.warrantyDate || null,
    remark: row.remark || ''
  })
  if (row.buildingId) {
    const fRes = await fetchFloors(row.buildingId)
    floorOptions.value = fRes.data || []
  }
  if (row.floorId) {
    const rRes = await fetchRooms({ floorId: row.floorId })
    roomOptions.value = rRes.data || []
  }
  dialogVisible.value = true
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        deviceCode: form.deviceCode,
        deviceName: form.deviceName,
        deviceTypeId: form.deviceTypeId,
        brand: form.brand,
        model: form.model,
        ipAddress: form.ipAddress,
        macAddress: form.macAddress,
        buildingId: form.buildingId,
        floorId: form.floorId,
        roomId: form.roomId,
        installPosition: form.installPosition,
        status: form.status,
        firmware: form.firmware,
        portCount: form.portCount,
        purchaseDate: form.purchaseDate,
        warrantyDate: form.warrantyDate,
        remark: form.remark
      }
      if (isEdit.value) {
        await updateDevice(form.id, payload)
        ElMessage.success('设备信息已保存')
      } else {
        await createDevice(payload)
        ElMessage.success('设备新增成功')
      }
      dialogVisible.value = false
      loadAll()
    } finally {
      saving.value = false
    }
  })
}

/* ---------------- 状态变更 ---------------- */
const statusDialog = ref(false)
const statusSaving = ref(false)
const statusTarget = ref(null)
const statusForm = reactive({ status: 1, reason: '' })

function openStatus(row) {
  statusTarget.value = row
  statusForm.status = row.status === 1 ? 0 : 1
  statusForm.reason = ''
  statusDialog.value = true
}

async function submitStatus() {
  if (!statusTarget.value) return
  if (statusForm.status === statusTarget.value.status) {
    ElMessage.warning('目标状态与当前状态相同')
    return
  }
  statusSaving.value = true
  try {
    await updateDeviceStatus(statusTarget.value.id, {
      status: statusForm.status,
      reason: statusForm.reason
    })
    ElMessage.success('设备状态已更新')
    statusDialog.value = false
    loadAll()
  } finally {
    statusSaving.value = false
  }
}

/* ---------------- 删除 ---------------- */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `删除设备「${row.deviceName}（${row.deviceCode}）」？删除后档案不可在列表中查看，历史工单仍保留。`,
      '删除设备',
      { type: 'error', confirmButtonText: '确定删除' }
    )
  } catch (e) {
    return
  }
  await deleteDevice(row.id)
  ElMessage.success('设备已删除')
  loadAll()
}

onMounted(async () => {
  const [typeRes, buildingRes] = await Promise.all([
    deviceTypeOptions().catch(() => ({ data: [] })),
    fetchBuildings().catch(() => ({ data: [] }))
  ])
  typeOptions.value = typeRes.data || []
  buildingOptions.value = buildingRes.data || []
  loadAll()
})
</script>

<style scoped lang="scss">
.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

.stat-card {
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: var(--park-radius-lg);
  box-shadow: var(--park-shadow);
  padding: 14px 16px;
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
  transition: all 0.18s;
  position: relative;

  &:hover {
    border-color: #bcd3ff;
    transform: translateY(-1px);
  }

  &.active {
    border-color: var(--park-primary);
    box-shadow: 0 0 0 2px rgba(30, 111, 255, 0.08);
  }
}

.stat-icon {
  width: 38px;
  height: 38px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  flex: none;

  &.total {
    background: #eef3fb;
    color: #4c6b96;
  }

  &.online {
    background: #e8f8ef;
    color: var(--park-success);
  }

  &.offline {
    background: #f1f3f7;
    color: #7b8798;
  }

  &.fault {
    background: #feecea;
    color: var(--park-danger);
  }

  &.maintain {
    background: #fff5e6;
    color: var(--park-warning);
  }
}

.stat-body {
  min-width: 0;
}

.stat-label {
  font-size: 12px;
  color: var(--park-text-secondary);
  line-height: 1.2;
}

.stat-value {
  font-size: 22px;
  font-weight: 600;
  color: var(--park-text);
  font-family: 'DIN Alternate', 'Roboto Mono', monospace;
  line-height: 1.25;
  margin-top: 3px;

  em {
    font-style: normal;
    font-size: 11px;
    color: var(--park-text-placeholder);
    margin-left: 3px;
    font-weight: 400;
  }
}

.stat-rate {
  position: absolute;
  right: 12px;
  top: 12px;
  font-size: 11px;
  color: var(--park-success);
  background: #e8f8ef;
  border-radius: 8px;
  padding: 1px 6px;
}

.ip-input {
  width: 150px !important;
}

.device-cell {
  display: flex;
  align-items: center;
  gap: 9px;
}

.device-icon {
  width: 30px;
  height: 30px;
  border-radius: 7px;
  background: #eef3fb;
  color: #4c6b96;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  flex: none;

  &.s-0 {
    background: #f1f3f7;
    color: #7b8798;
  }

  &.s-1 {
    background: #e8f8ef;
    color: var(--park-success);
  }

  &.s-2 {
    background: #feecea;
    color: var(--park-danger);
  }

  &.s-3 {
    background: #fff5e6;
    color: var(--park-warning);
  }
}

.device-cell-text {
  line-height: 1.35;
  min-width: 0;
}

.d-name {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--park-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.d-code {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.net-line {
  font-size: 12.5px;
  color: #2b3a52;
  line-height: 1.45;
}

.sub-line {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
  line-height: 1.45;
}

.loc-line {
  font-size: 12.5px;
  color: #2b3a52;
  line-height: 1.45;
}

.form-section {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--park-primary);
  margin: 4px 0 12px;
  padding-left: 8px;
  border-left: 3px solid var(--park-primary);
  line-height: 1.1;
}

.status-target {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: #f7f9fd;
  border-radius: 7px;
  margin-bottom: 16px;
  font-size: 13px;
  color: var(--park-text);
}

.status-tip {
  font-size: 12px;
  color: var(--park-text-placeholder);
  line-height: 1.6;
  background: #f7f9fd;
  padding: 8px 12px;
  border-radius: 6px;
}

@media (max-width: 1400px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
