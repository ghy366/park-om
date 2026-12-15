<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        审核派单
        <span class="title-desc">审核新报修工单，并为通过审核或已退回的工单指派运维工程师</span>
      </span>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-tabs v-model="activeTab">
      <el-tab-pane name="audit">
        <template #label>
          <span class="tab-label">
            待审核
            <span v-if="counts.audit" class="tab-badge">{{ counts.audit }}</span>
          </span>
        </template>
        <ReviewTable
          :rows="auditRows"
          :loading="loading"
          action-label="审核"
          empty-text="没有待审核的工单"
          @action="openAudit"
          @detail="goDetail"
        />
      </el-tab-pane>

      <el-tab-pane name="dispatch">
        <template #label>
          <span class="tab-label">
            待派单 / 已退回
            <span v-if="counts.dispatch" class="tab-badge">{{ counts.dispatch }}</span>
          </span>
        </template>
        <ReviewTable
          :rows="dispatchRows"
          :loading="loading"
          action-label="派单"
          empty-text="没有待派单的工单"
          @action="openDispatch"
          @detail="goDetail"
        />
      </el-tab-pane>
    </el-tabs>

    <AuditDialog v-model="dialogs.audit" :order="current" @done="load" />
    <DispatchDialog v-model="dialogs.dispatch" :order="current" @done="load" />
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'
import { pageOrders } from '@/api/order'
import ReviewTable from '@/components/order/ReviewTable.vue'
import AuditDialog from '@/components/order/AuditDialog.vue'
import DispatchDialog from '@/components/order/DispatchDialog.vue'

const router = useRouter()
const loading = ref(false)
const activeTab = ref('audit')
const auditRows = ref([])
const dispatchRows = ref([])
const counts = reactive({ audit: 0, dispatch: 0 })
const current = ref(null)
const dialogs = reactive({ audit: false, dispatch: false })

const load = async () => {
  loading.value = true
  try {
    const [auditRes, dispatchRes] = await Promise.all([
      pageOrders({ page: 1, size: 100, status: 10 }),
      pageOrders({ page: 1, size: 100, statuses: '20,90' })
    ])
    auditRows.value = auditRes.data?.records || []
    dispatchRows.value = dispatchRes.data?.records || []
    counts.audit = auditRes.data?.total || 0
    counts.dispatch = dispatchRes.data?.total || 0
  } finally {
    loading.value = false
  }
}

const openAudit = (row) => {
  current.value = row
  dialogs.audit = true
}

const openDispatch = (row) => {
  current.value = row
  dialogs.dispatch = true
}

const goDetail = (row) => router.push(`/order/detail/${row.id}`)

onMounted(load)
</script>

<style scoped>
.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}

.tab-badge {
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 9px;
  background: #f04438;
  color: #fff;
  font-size: 10.5px;
  line-height: 17px;
  text-align: center;
}
</style>
