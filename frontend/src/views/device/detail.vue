<template>
  <div class="page-container" v-loading="loading">
    <div class="page-title">
      <span class="title-text">
        设备详情
        <span class="title-desc">{{ device?.deviceCode || '' }}</span>
      </span>
      <div class="title-actions">
        <el-button :icon="Back" @click="goBack">返回列表</el-button>
        <el-button v-if="canStatus && device" type="primary" plain :icon="Switch" @click="openStatus">变更状态</el-button>
      </div>
    </div>

    <template v-if="device">
      <!-- 头部概要 -->
      <div class="hero-card">
        <div class="hero-left">
          <div class="hero-icon" :class="'s-' + device.status">
            <el-icon><component :is="typeIcon(device.typeCode)" /></el-icon>
          </div>
          <div class="hero-text">
            <div class="hero-name">
              {{ device.deviceName }}
              <el-tag :type="statusTagType(device.status)" effect="dark" size="small">{{ device.statusName }}</el-tag>
            </div>
            <div class="hero-meta">
              <span class="mono">{{ device.deviceCode }}</span>
              <span class="sep">|</span>
              <span class="mono">{{ device.ipAddress }}</span>
              <span class="sep">|</span>
              <span>{{ device.typeName }}</span>
            </div>
            <div class="hero-loc">
              <el-icon><Location /></el-icon>
              {{ device.buildingName || '—' }} / {{ device.floorName || '—' }} / {{ device.roomName || '未归属机房' }}
              <span v-if="device.installPosition" class="text-secondary"> · {{ device.installPosition }}</span>
            </div>
          </div>
        </div>
        <div class="hero-stats">
          <div class="hs-item">
            <span class="hs-label">端口数</span>
            <span class="hs-value">{{ device.portCount || '—' }}</span>
          </div>
          <div class="hs-item">
            <span class="hs-label">关联工单</span>
            <span class="hs-value">{{ device.orders?.length || 0 }}</span>
          </div>
          <div class="hs-item">
            <span class="hs-label">未处理告警</span>
            <span class="hs-value" :class="{ danger: openAlarms > 0 }">{{ openAlarms }}</span>
          </div>
          <div class="hs-item wide">
            <span class="hs-label">最后检测</span>
            <span class="hs-value small mono">{{ device.lastCheckTime || '—' }}</span>
          </div>
        </div>
      </div>

      <!-- 标签页 -->
      <div class="tabs-card">
        <el-tabs v-model="activeTab">
          <el-tab-pane label="基本信息" name="base">
            <el-descriptions :column="2" border size="default">
              <el-descriptions-item label="设备编号"><span class="mono">{{ device.deviceCode }}</span></el-descriptions-item>
              <el-descriptions-item label="设备名称">{{ device.deviceName }}</el-descriptions-item>
              <el-descriptions-item label="设备类型">{{ device.typeName }}</el-descriptions-item>
              <el-descriptions-item label="运行状态">
                <el-tag :type="statusTagType(device.status)" size="small">{{ device.statusName }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="厂商">{{ device.brand || '—' }}</el-descriptions-item>
              <el-descriptions-item label="型号">{{ device.model || '—' }}</el-descriptions-item>
              <el-descriptions-item label="采购日期">{{ device.purchaseDate || '—' }}</el-descriptions-item>
              <el-descriptions-item label="保修到期">{{ device.warrantyDate || '—' }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ device.createTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="更新时间">{{ device.updateTime || '—' }}</el-descriptions-item>
              <el-descriptions-item label="备注" :span="2">{{ device.remark || '—' }}</el-descriptions-item>
            </el-descriptions>
          </el-tab-pane>

          <el-tab-pane label="网络信息" name="net">
            <div class="net-grid">
              <div class="net-box">
                <div class="net-label">IP 地址</div>
                <div class="net-value mono">{{ device.ipAddress || '—' }}</div>
              </div>
              <div class="net-box">
                <div class="net-label">MAC 地址</div>
                <div class="net-value mono">{{ device.macAddress || '—' }}</div>
              </div>
              <div class="net-box">
                <div class="net-label">固件版本</div>
                <div class="net-value mono">{{ device.firmware || '—' }}</div>
              </div>
              <div class="net-box">
                <div class="net-label">端口数量</div>
                <div class="net-value">{{ device.portCount || '—' }}</div>
              </div>
              <div class="net-box wide">
                <div class="net-label">所属位置</div>
                <div class="net-value small">
                  {{ device.buildingName || '—' }} / {{ device.floorName || '—' }} / {{ device.roomName || '未归属机房' }}
                </div>
              </div>
              <div class="net-box wide">
                <div class="net-label">安装位置</div>
                <div class="net-value small">{{ device.installPosition || '—' }}</div>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane label="运行状态" name="status">
            <div class="status-top">
              <div class="status-now" :class="'s-' + device.status">
                <div class="sn-label">当前状态</div>
                <div class="sn-value">{{ device.statusName }}</div>
                <div class="sn-time">最后检测 {{ device.lastCheckTime || '—' }}</div>
              </div>
              <div class="status-desc">
                <p>设备状态由运维人员人工变更或告警联动产生，所有变更均记录在下方时间轴中。</p>
                <p class="text-secondary">当前演示数据为模拟监控数据，未接入真实网络设备采集。</p>
              </div>
            </div>

            <div class="sub-title">状态变更历史<span class="sub-count">共 {{ device.statusLogs?.length || 0 }} 条</span></div>
            <el-timeline v-if="device.statusLogs && device.statusLogs.length" class="status-timeline">
              <el-timeline-item
                v-for="log in device.statusLogs"
                :key="log.id"
                :timestamp="log.changeTime"
                placement="top"
                :color="timelineColor(log.newStatus)"
              >
                <div class="timeline-title">
                  <span class="from">{{ log.oldStatusName }}</span>
                  <el-icon class="arrow"><Right /></el-icon>
                  <el-tag :type="statusTagType(log.newStatus)" size="small">{{ log.newStatusName }}</el-tag>
                  <span class="source">{{ log.sourceName }}</span>
                </div>
                <div class="timeline-desc">{{ log.changeReason || '—' }}</div>
                <div class="timeline-meta">操作人：{{ log.operatorName || '系统' }}</div>
              </el-timeline-item>
            </el-timeline>
            <el-empty v-else description="暂无状态变更记录" :image-size="70" />
          </el-tab-pane>

          <el-tab-pane :label="`关联工单 (${device.orders?.length || 0})`" name="orders">
            <el-table :data="device.orders || []" size="small" stripe empty-text="该设备暂无关联工单">
              <el-table-column prop="orderNo" label="工单编号" min-width="150">
                <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
              </el-table-column>
              <el-table-column prop="title" label="故障标题" min-width="220" show-overflow-tooltip />
              <el-table-column label="优先级" width="90">
                <template #default="{ row }">
                  <el-tag size="small" :type="priorityType(row.priority)">{{ row.priorityName }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag size="small" effect="plain">{{ row.statusName }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="engineerName" label="处理工程师" width="110">
                <template #default="{ row }">{{ row.engineerName || '未派单' }}</template>
              </el-table-column>
              <el-table-column prop="createTime" label="提交时间" width="160" />
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`故障记录 (${device.alarms?.length || 0})`" name="alarms">
            <el-table :data="device.alarms || []" size="small" stripe empty-text="该设备暂无告警记录">
              <el-table-column prop="alarmNo" label="告警编号" min-width="150">
                <template #default="{ row }"><span class="mono">{{ row.alarmNo }}</span></template>
              </el-table-column>
              <el-table-column prop="alarmTitle" label="告警标题" min-width="220" show-overflow-tooltip />
              <el-table-column prop="alarmTypeName" label="类型" width="110" />
              <el-table-column label="等级" width="90">
                <template #default="{ row }">
                  <el-tag size="small" :type="alarmLevelType(row.alarmLevel)">{{ row.alarmLevelName }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="处理状态" width="100">
                <template #default="{ row }">
                  <el-tag size="small" :type="alarmStatusType(row.status)" effect="plain">{{ row.statusName }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="alarmTime" label="告警时间" width="160" />
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`维修历史 (${device.repairHistory?.length || 0})`" name="repair">
            <el-table :data="device.repairHistory || []" size="small" stripe empty-text="该设备暂无已完成的维修记录">
              <el-table-column prop="orderNo" label="工单编号" min-width="150">
                <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
              </el-table-column>
              <el-table-column prop="title" label="故障标题" min-width="200" show-overflow-tooltip />
              <el-table-column prop="engineerName" label="维修工程师" width="115" />
              <el-table-column prop="finishTime" label="完成时间" width="160" />
              <el-table-column prop="finishDesc" label="维修说明" min-width="240" show-overflow-tooltip />
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </div>
    </template>

    <el-empty v-else-if="!loading" description="设备不存在或已被删除">
      <el-button type="primary" @click="goBack">返回设备列表</el-button>
    </el-empty>

    <!-- 状态变更 -->
    <el-dialog v-model="statusDialog" title="变更设备状态" width="460px">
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
      <template #footer>
        <el-button @click="statusDialog = false">取消</el-button>
        <el-button type="primary" :loading="statusSaving" @click="submitStatus">确定变更</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Back, Right, Switch } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { getDevice, updateDeviceStatus } from '@/api/device'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const canStatus = computed(() => userStore.hasPermission('park:device:status'))
const device = ref(null)
const loading = ref(false)
const activeTab = ref('base')

const statusOptions = [
  { value: 1, label: '在线' },
  { value: 0, label: '离线' },
  { value: 2, label: '故障' },
  { value: 3, label: '维护中' }
]

const openAlarms = computed(() =>
  (device.value?.alarms || []).filter((a) => a.status === 0 || a.status === 1).length
)

function statusTagType(status) {
  return { 0: 'info', 1: 'success', 2: 'danger', 3: 'warning' }[status] || 'info'
}

function timelineColor(status) {
  return { 0: '#98a5b8', 1: '#12b76a', 2: '#f04438', 3: '#f79009' }[status] || '#1e6fff'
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

function priorityType(priority) {
  return { 1: 'danger', 2: 'warning', 3: 'primary', 4: 'info' }[priority] || 'info'
}

function alarmLevelType(level) {
  return { 1: 'danger', 2: 'warning', 3: 'primary', 4: 'info' }[level] || 'info'
}

function alarmStatusType(status) {
  return { 0: 'danger', 1: 'warning', 2: 'success', 3: 'info' }[status] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res = await getDevice(route.params.id)
    device.value = res.data
  } catch (e) {
    device.value = null
  } finally {
    loading.value = false
  }
}

function goBack() {
  router.push('/device/list')
}

/* ---------------- 状态变更 ---------------- */
const statusDialog = ref(false)
const statusSaving = ref(false)
const statusForm = reactive({ status: 1, reason: '' })

function openStatus() {
  statusForm.status = device.value.status === 1 ? 0 : 1
  statusForm.reason = ''
  statusDialog.value = true
}

async function submitStatus() {
  if (statusForm.status === device.value.status) {
    ElMessage.warning('目标状态与当前状态相同')
    return
  }
  statusSaving.value = true
  try {
    await updateDeviceStatus(device.value.id, { status: statusForm.status, reason: statusForm.reason })
    ElMessage.success('设备状态已更新')
    statusDialog.value = false
    await load()
  } finally {
    statusSaving.value = false
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.title-actions {
  display: flex;
  gap: 8px;
}

/* ---------- 头部概要 ---------- */
.hero-card {
  background: linear-gradient(120deg, #0f2340 0%, #12325c 62%, #17427a 100%);
  border-radius: var(--park-radius-lg);
  padding: 18px 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 14px;
  color: #e8f1ff;
  box-shadow: 0 8px 22px rgba(12, 33, 62, 0.18);
}

.hero-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.hero-icon {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  background: rgba(74, 141, 255, 0.16);
  border: 1px solid rgba(74, 141, 255, 0.35);
  color: #7fb4ff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  flex: none;

  &.s-1 {
    color: #5ee2a0;
    border-color: rgba(18, 183, 106, 0.4);
    background: rgba(18, 183, 106, 0.12);
  }

  &.s-2 {
    color: #ff8a80;
    border-color: rgba(240, 68, 56, 0.42);
    background: rgba(240, 68, 56, 0.14);
  }

  &.s-3 {
    color: #ffc46b;
    border-color: rgba(247, 144, 9, 0.42);
    background: rgba(247, 144, 9, 0.14);
  }
}

.hero-text {
  min-width: 0;
}

.hero-name {
  font-size: 18px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 10px;
  line-height: 1.3;
}

.hero-meta {
  margin-top: 5px;
  font-size: 12.5px;
  color: #9db8dc;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;

  .sep {
    color: #3f5d85;
  }
}

.hero-loc {
  margin-top: 6px;
  font-size: 12.5px;
  color: #b9cee9;
  display: flex;
  align-items: center;
  gap: 5px;

  .text-secondary {
    color: #85a3c9 !important;
  }
}

.hero-stats {
  display: flex;
  gap: 22px;
  flex: none;
}

.hs-item {
  display: flex;
  flex-direction: column;
  gap: 5px;

  &.wide {
    min-width: 148px;
  }
}

.hs-label {
  font-size: 11.5px;
  color: #87a5cb;
}

.hs-value {
  font-size: 20px;
  font-weight: 600;
  /* 不用 DIN Alternate：其数字 6 收口接近闭合，小字号下易与 0 混淆 */
  font-family: 'Roboto Mono', 'Consolas', 'Courier New', monospace;
  color: #eaf3ff;
  line-height: 1.1;

  &.small {
    font-size: 13px;
    font-weight: 500;
    letter-spacing: 0.2px;
    color: #e6f0fd;
  }

  &.danger {
    color: #ff8a80;
  }
}

/* ---------- 标签页 ---------- */
.tabs-card {
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: var(--park-radius-lg);
  box-shadow: var(--park-shadow);
  padding: 6px 18px 20px;
}

.net-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.net-box {
  background: #f7f9fd;
  border: 1px solid #eef2f8;
  border-radius: 8px;
  padding: 12px 14px;

  &.wide {
    grid-column: span 2;
  }
}

.net-label {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.net-value {
  margin-top: 6px;
  font-size: 15px;
  color: var(--park-text);
  font-weight: 500;

  &.small {
    font-size: 13px;
    font-weight: 400;
  }
}

.status-top {
  display: flex;
  gap: 18px;
  align-items: stretch;
  margin-bottom: 6px;
}

.status-now {
  width: 200px;
  flex: none;
  border-radius: 10px;
  padding: 16px 18px;
  background: #f1f3f7;
  border-left: 4px solid #98a5b8;

  &.s-1 {
    background: #eaf9f1;
    border-left-color: var(--park-success);
  }

  &.s-2 {
    background: #fdeeec;
    border-left-color: var(--park-danger);
  }

  &.s-3 {
    background: #fff6e8;
    border-left-color: var(--park-warning);
  }
}

.sn-label {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.sn-value {
  font-size: 24px;
  font-weight: 600;
  color: var(--park-text);
  margin: 4px 0 6px;
}

.sn-time {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
  font-family: 'Consolas', monospace;
}

.status-desc {
  flex: 1;
  background: #fbfcfe;
  border: 1px dashed #e3e9f2;
  border-radius: 8px;
  padding: 12px 16px;
  font-size: 13px;
  line-height: 1.8;
  color: #45536b;

  p {
    margin: 0;
  }
}

.sub-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--park-text);
  margin: 18px 0 12px;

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

.status-timeline {
  padding-left: 4px;

  :deep(.el-timeline-item__timestamp) {
    font-family: 'Consolas', monospace;
    font-size: 11.5px;
    color: var(--park-text-placeholder);
  }
}

.timeline-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;

  .from {
    font-size: 12.5px;
    color: var(--park-text-secondary);
  }

  .arrow {
    font-size: 11px;
    color: var(--park-text-placeholder);
  }

  .source {
    margin-left: 4px;
    font-size: 11.5px;
    color: var(--park-text-placeholder);
    background: #f2f5fa;
    border-radius: 3px;
    padding: 1px 6px;
  }
}

.timeline-desc {
  margin-top: 5px;
  font-size: 12.5px;
  color: #45536b;
  line-height: 1.6;
}

.timeline-meta {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

@media (max-width: 1360px) {
  .hero-stats {
    gap: 14px;
  }

  .net-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
