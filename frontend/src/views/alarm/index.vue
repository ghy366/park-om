<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">告警列表
        <span class="title-desc">按等级、状态、设备与时间筛选，操作按钮由后端权限与告警状态共同决定</span>
      </span>
      <div class="head-actions">
        <el-tag type="warning" effect="plain" size="small">MOCK 标记 = 模拟监控数据</el-tag>
        <el-button v-if="canManual" :icon="Plus" @click="openManual">人工上报</el-button>
      </div>
    </div>

    <div class="filter-card">
      <div class="filter-head">
        <div class="filter-title">
          <el-icon><Filter /></el-icon>
          <span>筛选条件</span>
          <span class="filter-count">共 {{ total }} 条告警</span>
        </div>
        <div class="filter-actions">
          <el-button :icon="RefreshLeft" @click="resetQuery">重置</el-button>
          <el-button type="primary" :icon="Search" @click="reload">查询</el-button>
        </div>
      </div>

      <div class="filter-body">
        <div class="f-item col-span-2">
          <span class="f-label">关键字</span>
          <el-input v-model="query.keyword" placeholder="告警编号 / 标题 / 设备名称 / IP" :prefix-icon="Search" clearable @keyup.enter="reload" @clear="reload" />
        </div>
        <div class="f-item">
          <span class="f-label">告警等级</span>
          <el-select v-model="query.level" placeholder="全部等级" clearable @change="reload">
            <template #label="{ value }">
              <span class="level-value"><i class="level-dot" :style="{ background: levelColor(value) }" />{{ levelLabel(value) }}</span>
            </template>
            <el-option v-for="l in ALARM_LEVELS" :key="l.value" :label="l.label" :value="l.value">
              <span class="level-value"><i class="level-dot" :style="{ background: l.color }" />{{ l.label }}</span>
            </el-option>
          </el-select>
        </div>
        <div class="f-item">
          <span class="f-label">告警状态</span>
          <el-select v-model="query.status" placeholder="全部状态" clearable @change="reload">
            <el-option v-for="s in ALARM_STATUS" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </div>
        <div class="f-item">
          <span class="f-label">告警类型</span>
          <el-select v-model="query.alarmType" placeholder="全部类型" clearable filterable @change="reload">
            <el-option v-for="t in ALARM_TYPES" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </div>
        <div class="f-item">
          <span class="f-label">数据来源</span>
          <el-select v-model="query.alarmSource" placeholder="全部来源" clearable @change="reload">
            <el-option v-for="s in ALARM_SOURCES" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </div>
        <div class="f-item col-span-2">
          <span class="f-label">发生时间</span>
          <el-date-picker v-model="dateRange" type="daterange" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期"
            value-format="YYYY-MM-DD" unlink-panels @change="onDateChange" />
        </div>
      </div>
    </div>

    <div class="table-card">
      <el-table :data="rows" v-loading="loading" stripe row-key="id" @sort-change="onSort">
        <el-table-column label="告警编号" width="164" fixed>
          <template #default="{ row }"><span class="mono">{{ row.alarmNo }}</span></template>
        </el-table-column>
        <el-table-column label="设备名称" min-width="120" show-overflow-tooltip><template #default="{ row }">{{ row.deviceName || '—' }}</template></el-table-column>
        <el-table-column label="设备 IP" width="126"><template #default="{ row }"><span class="mono">{{ row.deviceIp || '—' }}</span></template></el-table-column>
        <el-table-column label="等级" width="80"><template #default="{ row }"><AlarmLevelTag :level="row.alarmLevel" /></template></el-table-column>
        <el-table-column label="告警类型" width="168"><template #default="{ row }">
          {{ row.typeLabel }}
          <el-tag v-if="row.isMock === 1" size="small" type="warning" effect="plain">MOCK</el-tag>
        </template></el-table-column>
        <el-table-column label="状态" width="84"><template #default="{ row }"><AlarmStatusTag :status="row.status" /></template></el-table-column>
        <el-table-column label="首次发生" width="108"><template #default="{ row }"><span class="mono">{{ fmtShort(row.firstTime) }}</span></template></el-table-column>
        <el-table-column label="最近发生" width="108"><template #default="{ row }"><span class="mono">{{ fmtShort(row.lastTime) }}</span></template></el-table-column>
        <el-table-column label="次数" width="70" prop="alarmCount" sortable="custom" align="center" />
        <el-table-column label="关联工单" width="92"><template #default="{ row }">
          <el-link v-if="row.orderId" type="primary" :title="row.orderNo || ''" @click="router.push(`/order/detail/${row.orderId}`)">查看工单</el-link>
          <span v-else class="muted">—</span>
        </template></el-table-column>
        <el-table-column label="操作" width="190" fixed="right"><template #default="{ row }">
          <el-button link type="primary" size="small" @click="router.push(`/alarm/detail/${row.id}`)">详情</el-button>
          <el-button v-if="canConfirm && row.canConfirm" link type="primary" size="small" @click="act(row, 'confirm')">确认</el-button>
          <el-button v-if="canClose && row.canClose" link type="warning" size="small" @click="act(row, 'close')">关闭</el-button>
          <el-button v-if="canOrder && row.canCreateOrder" link type="success" size="small" @click="act(row, 'order')">转工单</el-button>
        </template></el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
        :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper" @change="load" /></div>
    </div>

    <ConfirmDialog v-model="confirmVisible" :alarm="current" @success="load" />
    <CloseDialog v-model="closeVisible" :alarm="current" @success="load" />
    <AlarmOrderDialog v-model="orderVisible" :alarm="current" @success="load" />

    <el-dialog v-model="manualVisible" title="人工上报告警" width="520px">
      <el-form :model="manualForm" label-width="92px">
        <el-form-item label="关联设备" required>
          <el-select v-model="manualForm.deviceId" filterable remote :remote-method="searchDevice" :loading="deviceLoading" placeholder="输入设备名称/IP 搜索" style="width: 100%">
            <el-option v-for="d in deviceOptions" :key="d.id" :label="`${d.deviceName} (${d.ipAddress || d.deviceCode})`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="告警类型" required><el-select v-model="manualForm.alarmType" style="width: 100%"><el-option v-for="t in ALARM_TYPES" :key="t.value" :label="t.label" :value="t.value" /></el-select></el-form-item>
        <el-form-item label="告警等级" required><el-select v-model="manualForm.alarmLevel" style="width: 100%"><el-option v-for="l in ALARM_LEVELS" :key="l.value" :label="l.label" :value="l.value" /></el-select></el-form-item>
        <el-form-item label="告警标题" required><el-input v-model="manualForm.alarmTitle" maxlength="120" /></el-form-item>
        <el-form-item label="告警内容"><el-input v-model="manualForm.alarmContent" type="textarea" :rows="3" maxlength="500" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="manualVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="submitManual">提交</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Search, Filter, RefreshLeft } from '@element-plus/icons-vue'
import AlarmLevelTag from '@/components/alarm/AlarmLevelTag.vue'
import AlarmStatusTag from '@/components/alarm/AlarmStatusTag.vue'
import ConfirmDialog from '@/components/alarm/ConfirmDialog.vue'
import CloseDialog from '@/components/alarm/CloseDialog.vue'
import AlarmOrderDialog from '@/components/alarm/AlarmOrderDialog.vue'
import { getAlarmPage, createManualAlarm, getDeviceOptions } from '@/api/alarm'
import { ALARM_LEVELS, ALARM_STATUS, ALARM_TYPES, ALARM_SOURCES, fmtShort, levelColor, levelLabel } from '@/utils/alarm'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()
const perm = (p) => userStore.hasPermission(p)
const canConfirm = computed(() => perm('alarm:confirm'))
const canClose = computed(() => perm('alarm:close'))
const canOrder = computed(() => perm('alarm:order'))
const canManual = computed(() => perm('alarm:manual'))

const query = reactive({ page: 1, size: 10, keyword: '', level: null, status: null, alarmType: null, alarmSource: null,
  startDate: '', endDate: '', orderBy: 'first_time', sortOrder: 'desc' })
const rows = ref([]); const total = ref(0); const loading = ref(false)
const dateRange = ref([])
const current = ref(null)
const confirmVisible = ref(false); const closeVisible = ref(false); const orderVisible = ref(false); const manualVisible = ref(false)
const manualForm = reactive({ deviceId: null, alarmType: 9, alarmLevel: 3, alarmTitle: '', alarmContent: '' })
const deviceOptions = ref([]); const deviceLoading = ref(false); const saving = ref(false)

async function load() {
  loading.value = true
  try {
    const params = { ...query }
    Object.keys(params).forEach((k) => { if (params[k] === '' || params[k] === null) delete params[k] })
    const res = await getAlarmPage(params)
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally { loading.value = false }
}
function reload() { query.page = 1; load() }
function resetQuery() {
  Object.assign(query, { page: 1, keyword: '', level: null, status: null, alarmType: null, alarmSource: null, startDate: '', endDate: '' })
  dateRange.value = []
  load()
}
function onDateChange(val) { query.startDate = val?.[0] || ''; query.endDate = val?.[1] || ''; reload() }
function onSort({ prop, order }) { query.orderBy = prop === 'alarmCount' ? 'alarm_count' : 'first_time'; query.sortOrder = order === 'ascending' ? 'asc' : 'desc'; reload() }
function act(row, type) {
  current.value = row
  if (type === 'confirm') confirmVisible.value = true
  if (type === 'close') closeVisible.value = true
  if (type === 'order') orderVisible.value = true
}
function openManual() { manualVisible.value = true; searchDevice('') }
async function searchDevice(kw) {
  deviceLoading.value = true
  try { const res = await getDeviceOptions(kw); deviceOptions.value = res.data || [] } finally { deviceLoading.value = false }
}
async function submitManual() {
  if (!manualForm.deviceId || !manualForm.alarmTitle.trim()) { ElMessage.warning('请填写设备与告警标题'); return }
  saving.value = true
  try {
    await createManualAlarm({ ...manualForm, alarmTitle: manualForm.alarmTitle.trim() })
    ElMessage.success('告警已上报')
    manualVisible.value = false
    load()
  } finally { saving.value = false }
}
onMounted(load)
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 10px; }
.filter-card, .table-card { background: #fff; border: 1px solid var(--park-border); border-radius: 10px; box-shadow: var(--park-shadow); padding: 14px 16px; margin-bottom: 14px; }

/* 筛选区 */
.filter-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding-bottom: 12px; margin-bottom: 14px; border-bottom: 1px dashed var(--park-border); }
.filter-title { display: flex; align-items: center; gap: 6px; font-size: 13.5px; font-weight: 600; color: var(--park-text); }
.filter-title .el-icon { color: var(--park-primary); font-size: 15px; }
.filter-count { margin-left: 2px; font-size: 12px; font-weight: 400; color: var(--park-text-placeholder); }
.filter-actions { display: flex; gap: 8px; }
.filter-body { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px 14px; }
.f-item { display: flex; flex-direction: column; gap: 6px; min-width: 0; }
.f-item.col-span-2 { grid-column: span 2; }
.f-label { font-size: 12px; line-height: 1; color: var(--park-text-secondary); }
.f-item :deep(.el-select), .f-item :deep(.el-date-editor) { width: 100%; }
.level-value { display: inline-flex; align-items: center; gap: 6px; }
.level-dot { display: inline-block; width: 7px; height: 7px; border-radius: 50%; }

.mono { font-family: 'Roboto Mono', Consolas, monospace; font-size: 11.5px; white-space: nowrap; }
.muted { color: var(--park-text-placeholder); }
.pager { display: flex; justify-content: flex-end; margin-top: 14px; }

@media (max-width: 1100px) {
  .filter-body { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 680px) {
  .filter-body { grid-template-columns: minmax(0, 1fr); }
  .f-item.col-span-2 { grid-column: span 1; }
}
</style>
