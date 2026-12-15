<template>
  <div class="order-table">
    <!-- 筛选 -->
    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        placeholder="工单编号 / 标题 / 报修人 / 工程师"
        :prefix-icon="Search"
        clearable
        style="width: 230px"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 132px" @change="handleSearch">
        <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="query.priority" placeholder="优先级" clearable style="width: 112px" @change="handleSearch">
        <el-option v-for="item in PRIORITY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="query.faultTypeId" placeholder="故障类型" clearable style="width: 132px" @change="handleSearch">
        <el-option v-for="item in faultTypeList" :key="item.id" :label="item.typeName" :value="item.id" />
      </el-select>
      <el-date-picker
        v-model="dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        style="width: 232px"
        @change="handleSearch"
      />
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="RefreshLeft" @click="resetQuery">重置</el-button>
      <div class="filter-right">
        <span class="total-text">共 {{ total }} 单</span>
      </div>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="rows" stripe row-key="id" empty-text="暂无工单">
        <el-table-column label="工单编号" width="170" fixed>
          <template #default="{ row }">
            <span class="order-no" @click="goDetail(row.id)">{{ row.orderNo }}</span>
          </template>
        </el-table-column>

        <el-table-column label="工单标题" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="title-cell">
              <span class="title-text">{{ row.title }}</span>
              <span v-if="row.overdue" class="overdue-tag">逾期</span>
            </div>
            <div class="sub-line">
              <span v-if="row.faultTypeName" class="type-chip">{{ row.faultTypeName }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="关联设备" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <div v-if="row.deviceName" class="device-cell">
              <span class="d-name">{{ row.deviceName }}</span>
              <span class="mono">{{ row.deviceIp || row.deviceCode }}</span>
            </div>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="所属楼宇" width="112" prop="buildingName">
          <template #default="{ row }">{{ row.buildingName || '—' }}</template>
        </el-table-column>

        <el-table-column label="优先级" width="76" align="center">
          <template #default="{ row }">
            <PriorityTag :priority="row.priority" />
          </template>
        </el-table-column>

        <el-table-column label="状态" width="92" align="center">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>

        <el-table-column label="报修人" width="88" prop="reporterName" />

        <el-table-column label="处理工程师" width="98">
          <template #default="{ row }">{{ row.engineerName || '—' }}</template>
        </el-table-column>

        <el-table-column label="创建时间" width="152">
          <template #default="{ row }">
            <span class="time-text">{{ row.createTime }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="188" fixed="right">
          <template #default="{ row }">
            <div class="op-cell">
              <el-button link type="primary" @click="goDetail(row.id)">详情</el-button>
              <el-button
                v-if="primaryAction(row)"
                link
                type="primary"
                @click="handleAction(primaryAction(row).key, row)"
              >
                {{ primaryAction(row).label }}
              </el-button>
              <el-dropdown v-if="moreActions(row).length" trigger="click" @command="(cmd) => handleAction(cmd, row)">
                <el-button link type="primary">
                  更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item v-for="item in moreActions(row)" :key="item.key" :command="item.key">
                      {{ item.label }}
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSearch"
          @current-change="load"
        />
      </div>
    </div>

    <!-- 弹窗 -->
    <AuditDialog v-model="dialogs.audit" :order="current" @done="load" />
    <DispatchDialog v-model="dialogs.dispatch" :order="current" @done="load" />
    <ProcessDialog v-model="dialogs.submit" :order="current" @done="load" />
    <VerifyDialog v-model="dialogs.verify" :order="current" @done="load" />
    <EvaluateDialog v-model="dialogs.evaluate" :order="current" @done="load" />
    <ReturnDialog
      v-model="dialogs.return"
      title="退回工单"
      label="退回原因"
      placeholder="说明无法处理的原因，工单将退回给管理员重新分配"
      :order="current"
      :handler="returnHandler"
      @done="load"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, RefreshLeft, Search } from '@element-plus/icons-vue'
import {
  acceptOrder, cancelOrder, getFaultTypes, pageOrders, myOrders, returnOrder
} from '@/api/order'
import { PRIORITY_OPTIONS, STATUS_OPTIONS } from '@/utils/order'
import StatusTag from '@/components/order/StatusTag.vue'
import PriorityTag from '@/components/order/PriorityTag.vue'
import AuditDialog from '@/components/order/AuditDialog.vue'
import DispatchDialog from '@/components/order/DispatchDialog.vue'
import ProcessDialog from '@/components/order/ProcessDialog.vue'
import VerifyDialog from '@/components/order/VerifyDialog.vue'
import EvaluateDialog from '@/components/order/EvaluateDialog.vue'
import ReturnDialog from '@/components/order/ReturnDialog.vue'

const props = defineProps({
  /** all=按角色范围全部  mine=我的（后端按角色决定口径）  create=我报修的  accept=派给我的 */
  scope: { type: String, default: 'all' }
})

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const faultTypeList = ref([])
const dateRange = ref([])
const current = ref(null)
const dialogs = reactive({
  audit: false,
  dispatch: false,
  submit: false,
  verify: false,
  evaluate: false,
  return: false
})

const query = reactive({
  page: 1,
  size: 10,
  keyword: '',
  status: null,
  priority: null,
  faultTypeId: null,
  startDate: null,
  endDate: null,
  scope: ['create', 'accept'].includes(props.scope) ? props.scope : null
})

const returnHandler = (id, reason) => returnOrder(id, reason)

const load = async () => {
  loading.value = true
  try {
    const params = { ...query }
    if (params.scope === null) delete params.scope
    const api = props.scope === 'all' ? pageOrders : myOrders
    const res = await api(params)
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.page = 1
  load()
}

const resetQuery = () => {
  query.keyword = ''
  query.status = null
  query.priority = null
  query.faultTypeId = null
  query.startDate = null
  query.endDate = null
  dateRange.value = []
  handleSearch()
}

watch(dateRange, (val) => {
  query.startDate = val?.[0] || null
  query.endDate = val?.[1] || null
})

const goDetail = (id) => {
  router.push(`/order/detail/${id}`)
}

const primaryAction = (row) => {
  const actions = row.actions || []
  if (actions.includes('audit')) return { key: 'audit', label: '审核' }
  if (actions.includes('dispatch')) return { key: 'dispatch', label: '派单' }
  if (actions.includes('accept')) return { key: 'accept', label: '接单' }
  if (actions.includes('submit')) return { key: 'submit', label: '提交维修' }
  if (actions.includes('verify')) return { key: 'verify', label: '验收' }
  if (actions.includes('evaluate')) return { key: 'evaluate', label: '评价' }
  return null
}

const moreActions = (row) => {
  const actions = row.actions || []
  const list = []
  if (actions.includes('return')) list.push({ key: 'return', label: '退回工单' })
  if (actions.includes('edit')) list.push({ key: 'edit', label: '修改报修信息' })
  if (actions.includes('cancel')) list.push({ key: 'cancel', label: '撤销工单' })
  return list
}

const handleAction = async (key, row) => {
  current.value = row
  if (key === 'audit') {
    dialogs.audit = true
    return
  }
  if (key === 'dispatch') {
    dialogs.dispatch = true
    return
  }
  if (key === 'submit') {
    dialogs.submit = true
    return
  }
  if (key === 'verify') {
    dialogs.verify = true
    return
  }
  if (key === 'evaluate') {
    dialogs.evaluate = true
    return
  }
  if (key === 'return') {
    dialogs.return = true
    return
  }
  if (key === 'edit') {
    router.push({ path: '/order/create', query: { id: row.id } })
    return
  }
  if (key === 'accept') {
    try {
      await ElMessageBox.confirm(
        `确认接受工单「${row.title}」？接单后请按时完成处理。`,
        '接单确认',
        { type: 'info', confirmButtonText: '确认接单', cancelButtonText: '再想想' }
      )
    } catch {
      return
    }
    await acceptOrder(row.id)
    ElMessage.success('接单成功')
    load()
    return
  }
  if (key === 'cancel') {
    const { value } = await ElMessageBox.prompt('撤销后工单将关闭，请填写撤销原因', '撤销工单', {
      confirmButtonText: '确认撤销',
      cancelButtonText: '取消',
      inputPlaceholder: '如：重复报修 / 问题已自行恢复',
      inputValidator: (val) => (val && val.trim() ? true : '请填写撤销原因')
    }).catch(() => ({ value: null }))
    if (!value) return
    await cancelOrder(row.id, value.trim())
    ElMessage.success('工单已撤销')
    load()
  }
}

const initFromRoute = () => {
  const status = route.query.status
  if (status !== undefined && status !== null && status !== '') {
    query.status = Number(status)
  }
}

onMounted(async () => {
  initFromRoute()
  try {
    const res = await getFaultTypes()
    faultTypeList.value = res.data || []
  } catch (e) {
    faultTypeList.value = []
  }
  load()
})
</script>

<style scoped>
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.filter-right {
  margin-left: auto;
}

.total-text {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.order-no {
  font-family: 'Roboto Mono', Consolas, monospace;
  font-size: 12px;
  white-space: nowrap;
  color: var(--park-primary);
  cursor: pointer;
}

.order-no:hover {
  text-decoration: underline;
}

.title-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.title-text {
  color: var(--park-text);
  font-size: 13px;
}

.overdue-tag {
  flex: none;
  padding: 0 5px;
  border-radius: 3px;
  background: #fdecea;
  color: #b42318;
  font-size: 10.5px;
  line-height: 16px;
}

.sub-line {
  margin-top: 3px;
}

.type-chip {
  display: inline-block;
  padding: 0 5px;
  border-radius: 3px;
  background: #eef2f8;
  color: var(--park-text-secondary);
  font-size: 10.5px;
  line-height: 16px;
}

.device-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.d-name {
  font-size: 12.5px;
  color: var(--park-text);
}

.mono {
  font-family: 'Roboto Mono', Consolas, monospace;
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.muted {
  color: var(--park-text-placeholder);
}

.time-text {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.op-cell {
  display: flex;
  align-items: center;
  gap: 2px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding: 12px 4px 2px;
}
</style>
