<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">告警规则管理
        <span class="title-desc">连续异常触发、连续正常恢复，单条规则失败不影响整体监控</span>
      </span>
      <div class="head-actions">
        <el-button v-if="canEdit" type="primary" :icon="Plus" @click="openCreate">新增规则</el-button>
      </div>
    </div>

    <div class="monitor-card">
      <div class="monitor-left">
        <div class="monitor-badge">MOCK</div>
        <div>
          <div class="monitor-title">模拟监控引擎 <span class="engine-state">{{ status.enabled ? '运行中' : '已暂停' }}</span></div>
          <div class="monitor-desc">当前采集器：{{ status.collector || 'MOCK' }} · 启用规则 {{ status.rules ?? 0 }} 条 · 在线推送会话 {{ status.onlineUsers ?? 0 }}</div>
          <div class="monitor-warn">模拟指标明确标记为 MOCK，不代表真实 SNMP 采集结果；SnmpMetricCollector 仅预留扩展点。</div>
        </div>
      </div>
      <div class="monitor-right" v-if="canTest">
        <el-switch v-model="enabled" active-text="开启" inactive-text="关闭" @change="toggleSwitch" />
        <el-button :icon="Refresh" :loading="running" @click="runOnce">执行一次检测</el-button>
      </div>
    </div>

    <div class="table-card">
      <el-table :data="rules" v-loading="loading" stripe>
        <el-table-column label="规则编码" width="180"><template #default="{ row }"><span class="mono">{{ row.ruleCode }}</span></template></el-table-column>
        <el-table-column label="规则名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="监控指标" width="130"><template #default="{ row }">{{ row.metricLabel }}</template></el-table-column>
        <el-table-column label="判定条件" width="150"><template #default="{ row }">{{ row.thresholdOp }} {{ row.thresholdValue }}</template></el-table-column>
        <el-table-column label="告警类型" width="150"><template #default="{ row }">{{ row.typeLabel }}</template></el-table-column>
        <el-table-column label="等级" width="82"><template #default="{ row }"><AlarmLevelTag :level="row.alarmLevel" /></template></el-table-column>
        <el-table-column label="连续异常/正常" width="130" align="center"><template #default="{ row }">{{ row.durationCount }} / {{ row.recoverCount }}</template></el-table-column>
        <el-table-column label="监控对象" width="110"><template #default="{ row }">{{ row.scopeLabel }}</template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }">
          <el-switch v-if="canEdit" :model-value="row.enabled" :active-value="1" :inactive-value="0" @change="(v) => toggleRule(row, v)" />
          <el-tag v-else :type="row.enabled === 1 ? 'success' : 'info'" size="small">{{ row.enabled === 1 ? '启用' : '停用' }}</el-tag>
        </template></el-table-column>
        <el-table-column label="操作" width="150" fixed="right"><template #default="{ row }" v-if="canEdit">
          <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template></el-table-column>
      </el-table>
    </div>

    <RuleDialog v-model="dialogVisible" :rule="current" @success="load" />

    <el-dialog v-model="runVisible" title="监控检测执行结果" width="440px">
      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="采集批次">{{ runResult.batch }}</el-descriptions-item>
        <el-descriptions-item label="采集器">{{ runResult.collector }}（MOCK）</el-descriptions-item>
        <el-descriptions-item label="设备 / 规则">{{ runResult.deviceCount }} / {{ runResult.ruleCount }}</el-descriptions-item>
        <el-descriptions-item label="触发 / 合并">{{ runResult.triggered }} / {{ runResult.merged }}</el-descriptions-item>
        <el-descriptions-item label="恢复 / 失败">{{ runResult.recovered }} / {{ runResult.failed }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import AlarmLevelTag from '@/components/alarm/AlarmLevelTag.vue'
import RuleDialog from '@/components/alarm/RuleDialog.vue'
import { getRules, enableRule, deleteRule, getMonitorStatus, runMonitor, switchMonitor } from '@/api/alarm'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const canEdit = computed(() => userStore.hasPermission('alarm:rule:edit'))
const canTest = computed(() => userStore.hasPermission('alarm:test'))
const rules = ref([]); const loading = ref(false)
const status = reactive({}); const enabled = ref(true)
const dialogVisible = ref(false); const current = ref(null)
const runVisible = ref(false); const running = ref(false); const runResult = reactive({})

async function load() {
  loading.value = true
  try {
    const [r, s] = await Promise.all([getRules(), getMonitorStatus()])
    rules.value = r.data || []
    Object.assign(status, s.data || {})
    enabled.value = !!status.enabled
  } finally { loading.value = false }
}
function openCreate() { current.value = null; dialogVisible.value = true }
function openEdit(row) { current.value = { ...row }; dialogVisible.value = true }
async function toggleRule(row, v) {
  try { await enableRule(row.id, v); ElMessage.success(v === 1 ? '规则已启用' : '规则已停用'); load() }
  catch (e) { load() }
}
async function remove(row) {
  await ElMessageBox.confirm(`确认删除规则「${row.ruleName}」？`, '删除规则', { type: 'warning' })
  await deleteRule(row.id); ElMessage.success('规则已删除'); load()
}
async function toggleSwitch(v) { await switchMonitor(v); ElMessage.success(v ? '模拟监控已开启' : '模拟监控已关闭'); load() }
async function runOnce() {
  running.value = true
  try {
    const res = await runMonitor()
    Object.assign(runResult, res.data || {})
    runVisible.value = true
    load()
  } finally { running.value = false }
}
onMounted(load)
</script>

<style scoped>
.head-actions { display: flex; gap: 10px; }
.monitor-card { display: flex; justify-content: space-between; align-items: center; gap: 16px; padding: 16px 18px; margin-bottom: 14px;
  background: linear-gradient(120deg, #0c1728, #173a6b); color: #fff; border-radius: 10px; }
.monitor-left { display: flex; align-items: center; gap: 14px; }
.monitor-badge { padding: 8px 10px; border: 1px solid rgba(255,255,255,.35); border-radius: 6px; font-weight: 700; letter-spacing: 2px; color: #ffd88a; }
.monitor-title { font-size: 15px; font-weight: 600; }
.engine-state { font-size: 11px; margin-left: 8px; padding: 2px 8px; border-radius: 10px; background: rgba(18,183,106,.2); color: #8ce9b9; }
.monitor-desc { font-size: 12px; color: #b8cde8; margin-top: 6px; }
.monitor-warn { font-size: 11.5px; color: #ffd88a; margin-top: 6px; }
.monitor-right { display: flex; align-items: center; gap: 14px; }
.monitor-right :deep(.el-switch__label) { color: #d6e4f7 !important; }
.table-card { background: #fff; border: 1px solid var(--park-border); border-radius: 10px; padding: 14px 16px; box-shadow: var(--park-shadow); }
.mono { font-family: 'Roboto Mono', Consolas, monospace; font-size: 12px; }
</style>
