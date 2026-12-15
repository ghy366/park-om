<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        工程师工作台
        <span class="title-desc">我的待接单、处理中与待验收工单</span>
      </span>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </div>

    <!-- 三个统计 -->
    <div class="stat-grid">
      <div
        v-for="card in statCards"
        :key="card.key"
        class="stat-card"
        :class="[`tone-${card.tone}`, { active: activeTab === card.key }]"
        @click="activeTab = card.key"
      >
        <div class="stat-head">
          <span class="stat-label">{{ card.label }}</span>
          <el-icon class="stat-icon"><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-value">{{ card.value }}<em>单</em></div>
        <div class="stat-hint">{{ card.hint }}</div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="wb-tabs">
      <el-tab-pane name="pendingAccept">
        <template #label>待接单<span class="tab-count">{{ counts.pendingAccept }}</span></template>
        <TaskList
          :tasks="data.pendingAccept"
          :loading="loading"
          empty-text="没有待接单的任务"
          :actions="['accept', 'return']"
          @action="handleAction"
        />
      </el-tab-pane>

      <el-tab-pane name="processing">
        <template #label>处理中<span class="tab-count">{{ counts.processing }}</span></template>
        <TaskList
          :tasks="data.processing"
          :loading="loading"
          empty-text="没有处理中的任务"
          :actions="['submit']"
          @action="handleAction"
        />
      </el-tab-pane>

      <el-tab-pane name="pendingVerify">
        <template #label>待验收<span class="tab-count">{{ counts.pendingVerify }}</span></template>
        <TaskList
          :tasks="data.pendingVerify"
          :loading="loading"
          empty-text="没有等待用户验收的任务"
          :actions="[]"
          @action="handleAction"
        />
      </el-tab-pane>
    </el-tabs>

    <ProcessDialog v-model="dialogs.submit" :order="current" @done="load" />
    <ReturnDialog
      v-model="dialogs.return"
      title="退回工单"
      label="退回原因"
      placeholder="说明无法处理的原因（如缺少配件、需要停机窗口），工单将退回管理员重新分配"
      :order="current"
      :handler="returnHandler"
      @done="load"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, Clock, Refresh, Tools } from '@element-plus/icons-vue'
import { acceptOrder, getWorkbench, returnOrder } from '@/api/order'
import TaskList from '@/components/order/TaskList.vue'
import ProcessDialog from '@/components/order/ProcessDialog.vue'
import ReturnDialog from '@/components/order/ReturnDialog.vue'

const router = useRouter()
const loading = ref(false)
const activeTab = ref('pendingAccept')
const current = ref(null)
const dialogs = reactive({ submit: false, return: false })

const data = reactive({
  pendingAccept: [],
  processing: [],
  pendingVerify: []
})
const counts = reactive({ pendingAccept: 0, processing: 0, pendingVerify: 0 })

const statCards = computed(() => [
  { key: 'pendingAccept', label: '待接单', value: counts.pendingAccept, tone: 'accept', icon: Bell, hint: '派给我但还没接的单' },
  { key: 'processing', label: '处理中', value: counts.processing, tone: 'processing', icon: Tools, hint: '已接单，待提交维修结果' },
  { key: 'pendingVerify', label: '待验收', value: counts.pendingVerify, tone: 'verify', icon: Clock, hint: '已提交，等待报修人验收' }
])

const returnHandler = (id, reason) => returnOrder(id, reason)

const load = async () => {
  loading.value = true
  try {
    const res = await getWorkbench()
    const payload = res.data || {}
    data.pendingAccept = payload.pendingAccept || []
    data.processing = payload.processing || []
    data.pendingVerify = payload.pendingVerify || []
    counts.pendingAccept = Number(payload.pendingAcceptCount || 0)
    counts.processing = Number(payload.processingCount || 0)
    counts.pendingVerify = Number(payload.pendingVerifyCount || 0)
  } finally {
    loading.value = false
  }
}

const handleAction = async (key, row) => {
  current.value = row
  if (key === 'submit') {
    dialogs.submit = true
    return
  }
  if (key === 'return') {
    dialogs.return = true
    return
  }
  if (key === 'detail') {
    router.push(`/order/detail/${row.id}`)
    return
  }
  if (key === 'accept') {
    try {
      await ElMessageBox.confirm(
        `确认接受工单「${row.title}」？`,
        '接单确认',
        { type: 'info', confirmButtonText: '确认接单', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
    await acceptOrder(row.id)
    ElMessage.success('接单成功，请尽快处理')
    load()
  }
}

onMounted(load)
</script>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

.stat-card {
  padding: 14px 16px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid var(--park-border);
  box-shadow: var(--park-shadow);
  cursor: pointer;
  transition: all 0.18s;
}

.stat-card:hover {
  border-color: #c9ddff;
}

.stat-card.active {
  border-color: var(--park-primary);
  box-shadow: 0 0 0 2px rgba(30, 111, 255, 0.1);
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

.tone-accept .stat-value { color: #1a5fd0; }
.tone-processing .stat-value { color: #0b7c93; }
.tone-verify .stat-value { color: #b54708; }

.tab-count {
  margin-left: 6px;
  padding: 0 5px;
  border-radius: 8px;
  background: #eef2f8;
  color: var(--park-text-secondary);
  font-size: 10.5px;
}

.wb-tabs :deep(.el-tabs__header) {
  margin-bottom: 12px;
}
</style>
