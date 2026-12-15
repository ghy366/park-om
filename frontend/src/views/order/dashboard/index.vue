<template>
  <div class="page-container order-dashboard">
    <div class="page-title">
      <span class="title-text">
        工单总览
        <span class="title-desc">全流程工单分布与处理效率</span>
      </span>
      <div class="title-actions">
        <el-button v-if="can('order:dispatch')" :icon="Setting" @click="openSla">SLA 配置</el-button>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <!-- 八个核心指标 -->
    <div class="stat-grid">
      <div
        v-for="card in cards"
        :key="card.key"
        class="stat-card"
        :class="[`tone-${card.tone}`, { clickable: card.status !== undefined }]"
        @click="goList(card.status)"
      >
        <div class="stat-head">
          <span class="stat-label">{{ card.label }}</span>
          <el-icon class="stat-icon"><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-value">{{ card.value }}<em>单</em></div>
        <div v-if="card.hint" class="stat-hint">{{ card.hint }}</div>
      </div>
    </div>

    <div class="bottom-grid">
      <!-- 状态分布 -->
      <div class="panel">
        <div class="panel-head">
          <span>状态分布</span>
          <span class="panel-sub">共 {{ stats.total }} 单</span>
        </div>
        <div class="dist-list">
          <div v-for="item in distribution" :key="item.status" class="dist-row">
            <span class="dist-label">{{ item.label }}</span>
            <div class="dist-bar">
              <div class="dist-fill" :style="{ width: item.percent + '%', background: item.color }" />
            </div>
            <span class="dist-value">{{ item.value }}</span>
            <span class="dist-percent">{{ item.percent }}%</span>
          </div>
        </div>
        <el-empty v-if="!stats.total" description="暂无工单数据" :image-size="64" />
      </div>

      <!-- 效率与提醒 -->
      <div class="panel">
        <div class="panel-head">
          <span>效率与提醒</span>
        </div>
        <div class="metric-list">
          <div class="metric">
            <span class="metric-label">今日新增</span>
            <span class="metric-value">{{ stats.todayCount }}<em>单</em></span>
          </div>
          <div class="metric">
            <span class="metric-label">即将逾期</span>
            <span class="metric-value" :class="{ warning: stats.slaWarningCount > 0 }">
              {{ stats.slaWarningCount }}<em>单</em>
            </span>
          </div>
          <div class="metric">
            <span class="metric-label">已逾期</span>
            <span class="metric-value" :class="{ danger: stats.overdueCount > 0 }">
              {{ stats.overdueCount }}<em>单</em>
            </span>
          </div>
          <div class="metric">
            <span class="metric-label">自动改派</span>
            <span class="metric-value">{{ stats.autoReassignCount }}<em>单</em></span>
          </div>
          <div class="metric">
            <span class="metric-label">平均评分</span>
            <span class="metric-value">{{ stats.avgScore || '—' }}<em v-if="stats.avgScore">分</em></span>
          </div>
          <div class="metric">
            <span class="metric-label">已完成占比</span>
            <span class="metric-value">{{ completeRate }}<em>%</em></span>
          </div>
        </div>

        <div class="quick-actions">
          <el-button v-if="can('order:create')" type="primary" :icon="EditPen" @click="router.push('/order/create')">
            我要报修
          </el-button>
          <el-button v-if="can('order:review')" :icon="Stamp" @click="router.push({ path: '/order/review' })">
            去审核派单
          </el-button>
          <el-button v-if="can('order:workbench')" :icon="Tools" @click="router.push({ path: '/order/workbench' })">
            我的工作台
          </el-button>
          <el-button v-if="can('order:mine')" :icon="Document" @click="router.push({ path: '/order/mine' })">
            我的工单
          </el-button>
        </div>

        <p class="note">
          统计口径：管理员与园区管理员为全量工单；运维工程师只统计派给自己的工单；普通用户只统计自己报修的工单。
        </p>
      </div>
    </div>

    <!-- SLA 时限与自动改派配置 -->
    <el-dialog v-model="slaVisible" title="SLA 时限与逾期自动改派" width="680px">
      <div class="sla-switches">
        <el-checkbox v-model="slaForm.enabled">启用 SLA 时限管理</el-checkbox>
        <el-checkbox v-model="slaForm.notifyEnabled">分级超时通知</el-checkbox>
        <el-checkbox v-model="slaForm.autoReassignEnabled">逾期自动改派</el-checkbox>
      </div>

      <el-table :data="slaForm.rules" size="small" border>
        <el-table-column label="优先级" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="priorityTag(row.priority)">{{ priorityLabel(row.priority) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="响应时限（分钟）" min-width="150">
          <template #default="{ row }">
            <el-input-number v-model="row.respondMinutes" :min="1" :max="1440" size="small"
                             controls-position="right" style="width: 130px" />
          </template>
        </el-table-column>
        <el-table-column label="处理时限（小时）" min-width="150">
          <template #default="{ row }">
            <el-input-number v-model="row.resolveHours" :min="1" :max="720" size="small"
                             controls-position="right" style="width: 130px" />
          </template>
        </el-table-column>
        <el-table-column label="含义" min-width="180">
          <template #default="{ row }">
            <span class="sla-tip">派单后 {{ row.respondMinutes }} 分钟内接单，{{ row.resolveHours }} 小时内完成</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="sla-extra">
        <div class="sla-extra-item">
          <span>预警提前量</span>
          <el-input-number v-model="slaForm.warnMinutes" :min="0" :max="1440" size="small"
                           controls-position="right" style="width: 110px" />
          <em>分钟</em>
        </div>
        <div class="sla-extra-item">
          <span>改派阈值</span>
          <el-input-number v-model="slaForm.autoReassignMinutes" :min="1" :max="10080" size="small"
                           controls-position="right" style="width: 110px" />
          <em>分钟</em>
        </div>
        <div class="sla-extra-item">
          <span>单工单最多改派</span>
          <el-input-number v-model="slaForm.maxReassign" :min="1" :max="10" size="small"
                           controls-position="right" style="width: 90px" />
          <em>次</em>
        </div>
      </div>

      <p class="note sla-note">
        分级规则：距期限不足预警提前量时提醒工程师；逾期后按「刚逾期 → 30 分钟 → 2 小时」逐级通知工程师、园区管理员与系统管理员。
        逾期超过改派阈值且未达最大改派次数时，系统自动改派给在线且未完结工单最少的其他工程师，并在流转记录中留痕。
      </p>

      <template #footer>
        <el-button :loading="scanning" @click="doScan">立即检测一次</el-button>
        <el-button @click="slaVisible = false">取消</el-button>
        <el-button type="primary" :loading="slaSaving" @click="saveSla">保存配置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Bell, CircleCheck, Clock, DataAnalysis, Document, EditPen, Refresh,
  Setting, Stamp, Tickets, Tools, WarningFilled
} from '@element-plus/icons-vue'
import { getOrderStats, getSlaConfig, updateSlaConfig, runSlaScan } from '@/api/order'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const stats = reactive({
  total: 0,
  pendingAudit: 0,
  pendingDispatch: 0,
  pendingAccept: 0,
  processing: 0,
  pendingVerify: 0,
  completed: 0,
  closed: 0,
  rejected: 0,
  cancelled: 0,
  returned: 0,
  todayCount: 0,
  overdueCount: 0,
  slaWarningCount: 0,
  autoReassignCount: 0,
  avgScore: 0
})

const can = (perm) => userStore.hasPermission(perm)

const cards = computed(() => [
  { key: 'total', label: '工单总数', value: stats.total, tone: 'total', icon: Tickets, status: undefined, hint: `今日新增 ${stats.todayCount} 单` },
  { key: 'audit', label: '待审核', value: stats.pendingAudit, tone: 'audit', icon: Document, status: 10 },
  { key: 'dispatch', label: '待派单', value: stats.pendingDispatch, tone: 'dispatch', icon: Stamp, status: 20 },
  { key: 'accept', label: '待接单', value: stats.pendingAccept, tone: 'accept', icon: Bell, status: 30 },
  { key: 'processing', label: '处理中', value: stats.processing, tone: 'processing', icon: Tools, status: 40 },
  { key: 'verify', label: '待验收', value: stats.pendingVerify, tone: 'verify', icon: Clock, status: 50 },
  { key: 'done', label: '已完成', value: stats.completed, tone: 'done', icon: CircleCheck, status: 60, hint: `完成率 ${completeRate.value}%` },
  { key: 'closed', label: '驳回及取消', value: stats.closed, tone: 'closed', icon: WarningFilled, status: undefined, hint: `驳回 ${stats.rejected} · 取消 ${stats.cancelled}` }
])

const distribution = computed(() => {
  const total = stats.total || 1
  const rows = [
    { status: 10, label: '待审核', value: stats.pendingAudit, color: '#f79009' },
    { status: 20, label: '待派单', value: stats.pendingDispatch, color: '#7a5af8' },
    { status: 30, label: '待接单', value: stats.pendingAccept, color: '#1e6fff' },
    { status: 40, label: '处理中', value: stats.processing, color: '#17b6d6' },
    { status: 50, label: '待验收', value: stats.pendingVerify, color: '#ee6c4d' },
    { status: 60, label: '已完成', value: stats.completed, color: '#12b76a' },
    { status: 70, label: '已驳回', value: stats.rejected, color: '#f04438' },
    { status: 80, label: '已取消', value: stats.cancelled, color: '#98a5b8' },
    { status: 90, label: '已退回', value: stats.returned, color: '#d97706' }
  ]
  return rows.map((row) => ({
    ...row,
    percent: Math.round((row.value / total) * 1000) / 10
  }))
})

const completeRate = computed(() => {
  if (!stats.total) return 0
  return Math.round((stats.completed / stats.total) * 1000) / 10
})

const load = async () => {
  loading.value = true
  try {
    const res = await getOrderStats()
    Object.assign(stats, res.data || {})
  } finally {
    loading.value = false
  }
}

const goList = (status) => {
  if (status === undefined) return
  router.push({ path: '/order/list', query: { status } })
}

/* ---------------- SLA 配置 ---------------- */
const slaVisible = ref(false)
const slaSaving = ref(false)
const scanning = ref(false)
const slaForm = reactive({
  enabled: true,
  notifyEnabled: true,
  autoReassignEnabled: true,
  warnMinutes: 10,
  autoReassignMinutes: 30,
  maxReassign: 2,
  rules: []
})

const priorityLabel = (p) => ({ 1: '紧急', 2: '高', 3: '普通', 4: '低' }[p] || `P${p}`)
const priorityTag = (p) => ({ 1: 'danger', 2: 'warning', 3: 'primary', 4: 'info' }[p] || 'info')

async function openSla() {
  try {
    const res = await getSlaConfig()
    const data = res.data || {}
    Object.assign(slaForm, {
      enabled: !!data.enabled,
      notifyEnabled: !!data.notifyEnabled,
      autoReassignEnabled: !!data.autoReassignEnabled,
      warnMinutes: data.warnMinutes ?? 10,
      autoReassignMinutes: data.autoReassignMinutes ?? 30,
      maxReassign: data.maxReassign ?? 2,
      rules: (data.rules || []).map((r) => ({ ...r }))
    })
    slaVisible.value = true
  } catch (e) {
    // 全局请求拦截器已提示，无需重复弹窗
  }
}

async function saveSla() {
  slaSaving.value = true
  try {
    const payload = { ...slaForm, rules: slaForm.rules.map((r) => ({ ...r })) }
    const res = await updateSlaConfig(payload)
    Object.assign(slaForm, res.data || {})
    ElMessage.success('SLA 配置已保存，下一轮扫描立即生效')
    slaVisible.value = false
    await load()
  } finally {
    slaSaving.value = false
  }
}

async function doScan() {
  scanning.value = true
  try {
    const res = await runSlaScan()
    const d = res.data || {}
    if (d.skipped) {
      ElMessage.warning(d.message || 'SLA 时限管理已关闭，未执行扫描')
    } else if (d.busy) {
      ElMessage.warning(d.message || '上一轮扫描尚未结束')
    } else {
      ElMessage.success(
        `扫描完成：预警 ${d.warned || 0} 单，升级通知 ${d.escalated || 0} 单，自动改派 ${d.reassigned || 0} 单`
      )
    }
    await load()
  } finally {
    scanning.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.title-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.sla-switches {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  margin-bottom: 14px;
}

.sla-extra {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  margin-top: 14px;
}

.sla-extra-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--park-text-secondary);
}

.sla-extra-item em {
  font-style: normal;
  color: var(--park-text-placeholder);
}

.sla-tip {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.sla-note {
  margin-top: 14px;
}

.metric-value.warning {
  color: #d97706;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

.stat-card {
  position: relative;
  padding: 14px 16px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid var(--park-border);
  box-shadow: var(--park-shadow);
  transition: transform 0.18s, box-shadow 0.18s, border-color 0.18s;
}

.stat-card.clickable {
  cursor: pointer;
}

.stat-card.clickable:hover {
  transform: translateY(-2px);
  border-color: #c9ddff;
  box-shadow: 0 6px 20px rgba(30, 111, 255, 0.12);
}

.stat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-label {
  font-size: 12.5px;
  color: var(--park-text-secondary);
}

.stat-icon {
  font-size: 15px;
  color: #b6c2d4;
}

.stat-value {
  margin-top: 6px;
  font-size: 26px;
  font-weight: 600;
  line-height: 1.1;
  font-family: 'Roboto Mono', Consolas, monospace;
  color: var(--park-text);
}

.stat-value em {
  margin-left: 3px;
  font-size: 11.5px;
  font-style: normal;
  font-weight: 400;
  color: var(--park-text-placeholder);
}

.stat-hint {
  margin-top: 5px;
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.tone-total .stat-value { color: #16233a; }
.tone-audit .stat-value { color: #b25e00; }
.tone-dispatch .stat-value { color: #5b3fd1; }
.tone-accept .stat-value { color: #1a5fd0; }
.tone-processing .stat-value { color: #0b7c93; }
.tone-verify .stat-value { color: #b54708; }
.tone-done .stat-value { color: #0a7a4a; }
.tone-closed .stat-value { color: #667085; }

.bottom-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 14px;
}

.panel {
  padding: 16px 18px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid var(--park-border);
  box-shadow: var(--park-shadow);
}

.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 14px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--park-text);
}

.panel-sub {
  font-size: 11.5px;
  font-weight: 400;
  color: var(--park-text-placeholder);
}

.dist-list {
  display: grid;
  gap: 10px;
}

.dist-row {
  display: grid;
  grid-template-columns: 62px 1fr 40px 48px;
  align-items: center;
  gap: 10px;
}

.dist-label {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.dist-bar {
  height: 7px;
  border-radius: 4px;
  background: #eef2f8;
  overflow: hidden;
}

.dist-fill {
  height: 100%;
  border-radius: 4px;
  transition: width 0.5s ease;
}

.dist-value {
  font-size: 12px;
  text-align: right;
  font-family: 'Roboto Mono', Consolas, monospace;
  color: var(--park-text);
}

.dist-percent {
  font-size: 11px;
  text-align: right;
  color: var(--park-text-placeholder);
}

.metric-list {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.metric {
  padding: 10px 12px;
  border-radius: 6px;
  background: #f7f9fc;
  border: 1px solid #eef2f8;
}

.metric-label {
  display: block;
  font-size: 11.5px;
  color: var(--park-text-secondary);
}

.metric-value {
  display: block;
  margin-top: 4px;
  font-size: 18px;
  font-weight: 600;
  font-family: 'Roboto Mono', Consolas, monospace;
  color: var(--park-text);
}

.metric-value.danger {
  color: #f04438;
}

.metric-value em {
  margin-left: 2px;
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: var(--park-text-placeholder);
}

.quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}

.note {
  margin: 12px 0 0;
  font-size: 11px;
  line-height: 1.6;
  color: var(--park-text-placeholder);
}

@media (max-width: 1280px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .bottom-grid {
    grid-template-columns: 1fr;
  }
}
</style>
