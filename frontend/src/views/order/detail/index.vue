<template>
  <div v-loading="loading" class="page-container order-detail">
    <div class="page-title">
      <span class="title-text">
        工单详情
        <span class="title-desc">{{ order?.orderNo || '' }}</span>
      </span>
      <div class="title-actions">
        <el-button :icon="Back" @click="router.back()">返回</el-button>
        <el-button v-if="has('edit')" :icon="EditPen" @click="goEdit">修改报修</el-button>
        <el-button v-if="has('cancel')" :icon="CircleClose" @click="handleCancel">撤销</el-button>
        <el-button v-if="has('audit')" type="primary" :icon="Stamp" @click="dialogs.audit = true">审核</el-button>
        <el-button v-if="has('dispatch')" type="primary" :icon="Promotion" @click="dialogs.dispatch = true">
          {{ order?.status === 90 ? '重新派单' : '派单' }}
        </el-button>
        <el-button v-if="has('accept')" type="primary" :icon="Check" :loading="acting" @click="handleAccept">接单</el-button>
        <el-button v-if="has('return')" :icon="Back" @click="dialogs.return = true">退回</el-button>
        <el-button v-if="has('submit')" type="primary" :icon="Tools" @click="dialogs.submit = true">提交维修结果</el-button>
        <el-button v-if="has('verify')" type="primary" :icon="Select" @click="dialogs.verify = true">验收</el-button>
        <el-button v-if="has('evaluate')" type="primary" :icon="Star" @click="dialogs.evaluate = true">评价</el-button>
      </div>
    </div>

    <div v-if="!order && !loading" class="load-error">
      <el-icon class="err-icon"><WarningFilled /></el-icon>
      <div class="err-main">{{ loadError || '工单不存在或无权访问' }}</div>
      <div class="err-sub">工单仅对报修人、被派单工程师与管理员可见</div>
      <el-button type="primary" plain @click="router.push('/order/mine')">返回我的工单</el-button>
    </div>

    <template v-if="order">
      <!-- 概要卡 -->
      <div class="hero">
        <div class="hero-left">
          <div class="hero-title-row">
            <h2 class="hero-title">{{ order.title }}</h2>
            <StatusTag :status="order.status" />
            <PriorityTag :priority="order.priority" />
            <span v-if="order.overdue" class="overdue-tag">已逾期</span>
          </div>
          <div class="hero-meta">
            <span class="mono">{{ order.orderNo }}</span>
            <span>报修人 {{ order.reporterName }}</span>
            <span v-if="order.reporterPhone">{{ order.reporterPhone }}</span>
            <span>提交于 {{ order.createTime }}</span>
            <span v-if="order.evaluated === 1" class="evaluated">已评价</span>
            <span v-if="order.reassignCount > 0" class="reassign-tag">已自动改派 {{ order.reassignCount }} 次</span>
          </div>
        </div>
        <div class="hero-stats">
          <div class="hs-item">
            <span class="hs-label">处理工程师</span>
            <span class="hs-value small">{{ order.engineerName || '未派单' }}</span>
          </div>
          <div class="hs-item">
            <span class="hs-label">响应期限</span>
            <span class="hs-value small mono">{{ order.respondDeadline || '未设置' }}</span>
          </div>
          <div class="hs-item">
            <span class="hs-label">处理期限</span>
            <span class="hs-value small mono">{{ order.expectTime || '未设置' }}</span>
          </div>
          <div class="hs-item">
            <span class="hs-label">流转环节</span>
            <span class="hs-value">{{ order.processes?.length || 0 }}<em>步</em></span>
          </div>
        </div>
      </div>

      <div class="detail-layout">
        <!-- 左：业务信息 -->
        <div class="main-col">
          <!-- 故障信息 -->
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">故障信息</span>
              <span v-if="order.faultTypeName" class="panel-tag">{{ order.faultTypeName }}</span>
            </div>
            <dl class="info-grid">
              <div><dt>故障发生时间</dt><dd>{{ order.faultTime || '—' }}</dd></div>
              <div><dt>报修时间</dt><dd>{{ order.createTime }}</dd></div>
              <div class="full"><dt>故障描述</dt><dd class="desc">{{ order.faultDesc || '—' }}</dd></div>
            </dl>
            <div v-if="order.faultImageList?.length" class="image-block">
              <span class="block-label">故障现场图片</span>
              <div class="image-row">
                <el-image
                  v-for="(url, index) in order.faultImageList"
                  :key="url"
                  :src="url"
                  :preview-src-list="order.faultImageList"
                  :initial-index="index"
                  fit="cover"
                  preview-teleported
                  hide-on-click-modal
                />
              </div>
            </div>
          </section>

          <!-- 设备与位置 -->
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">设备与位置</span>
              <el-button v-if="order.deviceId" link type="primary" @click="router.push(`/device/detail/${order.deviceId}`)">
                查看设备档案
              </el-button>
            </div>
            <div v-if="order.deviceName" class="device-card">
              <div class="device-icon"><el-icon><Cpu /></el-icon></div>
              <div class="device-main">
                <div class="device-name">{{ order.deviceName }}</div>
                <div class="device-sub">
                  <span class="mono">{{ order.deviceCode }}</span>
                  <span class="mono">{{ order.deviceIp }}</span>
                </div>
              </div>
              <div class="device-loc">
                {{ [order.buildingName, order.floorName, order.roomName].filter(Boolean).join(' / ') || '未登记位置' }}
              </div>
            </div>
            <div v-else class="device-empty">
              <el-icon><Cpu /></el-icon>
              <span>该工单创建于设备关联上线前，未登记关联设备</span>
            </div>
          </section>

          <!-- 派单信息 -->
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">派单信息</span>
            </div>
            <dl v-if="order.dispatches?.length" class="info-grid">
              <div><dt>派单人</dt><dd>{{ order.dispatches[0].dispatcherName }}</dd></div>
              <div><dt>派单时间</dt><dd>{{ order.dispatches[0].createTime }}</dd></div>
              <div><dt>处理工程师</dt><dd>{{ order.dispatches[0].engineerName }}</dd></div>
              <div><dt>派单状态</dt><dd>{{ order.dispatches[0].acceptStatusLabel }}</dd></div>
              <div class="full"><dt>派单说明</dt><dd>{{ order.dispatches[0].dispatchRemark || '—' }}</dd></div>
            </dl>
            <el-empty v-else description="尚未派单" :image-size="56" />

            <div v-if="order.dispatches?.length > 1" class="dispatch-history">
              <span class="block-label">派单历史</span>
              <div v-for="item in order.dispatches.slice(1)" :key="item.id" class="history-row">
                <span class="mono">{{ item.createTime }}</span>
                <span>{{ item.dispatcherName }} → {{ item.engineerName }}</span>
                <span class="history-tag">{{ item.dispatchTypeLabel }}</span>
                <span class="history-status">{{ item.acceptStatusLabel }}</span>
                <span v-if="item.rejectReason" class="history-reason">{{ item.rejectReason }}</span>
              </div>
            </div>
          </section>

          <!-- 维修记录 -->
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">维修记录</span>
              <span v-if="order.finishTime" class="panel-sub">完成于 {{ order.finishTime }}</span>
            </div>
            <template v-if="hasRepair">
              <dl class="info-grid">
                <div v-if="order.faultCause" class="full"><dt>故障原因</dt><dd>{{ order.faultCause }}</dd></div>
                <div v-if="order.diagnoseDesc" class="full"><dt>诊断过程</dt><dd class="desc">{{ order.diagnoseDesc }}</dd></div>
                <div v-if="order.repairAction" class="full"><dt>维修措施</dt><dd class="desc">{{ order.repairAction }}</dd></div>
                <div v-if="order.replaceParts"><dt>更换配件</dt><dd>{{ order.replaceParts }}</dd></div>
                <div v-if="order.repairDuration"><dt>处理时长</dt><dd>{{ order.repairDuration }} 分钟</dd></div>
                <div v-if="order.acceptTime"><dt>接单时间</dt><dd>{{ order.acceptTime }}</dd></div>
                <div v-if="order.finishDesc" class="full"><dt>处理结果</dt><dd class="desc">{{ order.finishDesc }}</dd></div>
              </dl>
              <div v-if="order.finishImageList?.length" class="image-block">
                <span class="block-label">维修后图片</span>
                <div class="image-row">
                  <el-image
                    v-for="(url, index) in order.finishImageList"
                    :key="url"
                    :src="url"
                    :preview-src-list="order.finishImageList"
                    :initial-index="index"
                    fit="cover"
                    preview-teleported
                    hide-on-click-modal
                  />
                </div>
              </div>
            </template>
            <el-empty v-else description="工程师尚未提交维修记录" :image-size="56" />
          </section>

          <!-- 验收与评价 -->
          <section class="panel">
            <div class="panel-head">
              <span class="panel-title">验收与评价</span>
            </div>
            <dl class="info-grid">
              <div><dt>验收结果</dt><dd>{{ verifyText }}</dd></div>
              <div><dt>验收时间</dt><dd>{{ order.verifyTime || '—' }}</dd></div>
              <div class="full"><dt>验收意见</dt><dd>{{ order.verifyRemark || '—' }}</dd></div>
            </dl>

            <div v-if="order.evaluation" class="evaluation">
              <div class="eval-head">
                <span class="eval-user">{{ order.evaluation.userName }}</span>
                <el-rate :model-value="order.evaluation.score" disabled :colors="['#f79009','#f79009','#f79009']" />
                <span class="eval-score">{{ order.evaluation.score }} 分</span>
                <span class="eval-time">{{ order.evaluation.createTime }}</span>
              </div>
              <div class="eval-dims">
                <span>维修质量 {{ order.evaluation.qualityScore || '—' }}</span>
                <span>响应速度 {{ order.evaluation.speedScore || '—' }}</span>
                <span>服务态度 {{ order.evaluation.attitudeScore || '—' }}</span>
              </div>
              <p v-if="order.evaluation.content" class="eval-content">{{ order.evaluation.content }}</p>
            </div>
            <el-empty v-else description="尚未评价" :image-size="56" />
          </section>
        </div>

        <!-- 右：流转时间轴 -->
        <aside class="side-col">
          <section class="panel timeline-panel">
            <div class="panel-head">
              <span class="panel-title">流转时间轴</span>
              <span class="panel-sub">共 {{ order.processes?.length || 0 }} 条</span>
            </div>
            <el-scrollbar max-height="calc(100vh - 260px)">
              <OrderTimeline :processes="order.processes || []" />
            </el-scrollbar>
          </section>
        </aside>
      </div>
    </template>

    <AuditDialog v-model="dialogs.audit" :order="order" @done="load" />
    <DispatchDialog v-model="dialogs.dispatch" :order="order" @done="load" />
    <ProcessDialog v-model="dialogs.submit" :order="order" @done="load" />
    <VerifyDialog v-model="dialogs.verify" :order="order" @done="load" />
    <EvaluateDialog v-model="dialogs.evaluate" :order="order" @done="load" />
    <ReturnDialog
      v-model="dialogs.return"
      title="退回工单"
      label="退回原因"
      placeholder="说明无法处理的原因，工单将退回管理员重新分配"
      :order="order"
      :handler="returnHandler"
      @done="load"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Back, Check, CircleClose, Cpu, EditPen, Promotion, Select, Stamp, Star, Tools, WarningFilled
} from '@element-plus/icons-vue'
import { acceptOrder, cancelOrder, getOrder, returnOrder } from '@/api/order'
import StatusTag from '@/components/order/StatusTag.vue'
import PriorityTag from '@/components/order/PriorityTag.vue'
import OrderTimeline from '@/components/order/OrderTimeline.vue'
import AuditDialog from '@/components/order/AuditDialog.vue'
import DispatchDialog from '@/components/order/DispatchDialog.vue'
import ProcessDialog from '@/components/order/ProcessDialog.vue'
import VerifyDialog from '@/components/order/VerifyDialog.vue'
import EvaluateDialog from '@/components/order/EvaluateDialog.vue'
import ReturnDialog from '@/components/order/ReturnDialog.vue'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const acting = ref(false)
const order = ref(null)
const loadError = ref('')
const dialogs = reactive({
  audit: false,
  dispatch: false,
  submit: false,
  verify: false,
  evaluate: false,
  return: false
})

const returnHandler = (id, reason) => returnOrder(id, reason)

const has = (action) => (order.value?.actions || []).includes(action)

const hasRepair = computed(() =>
  !!(order.value?.faultCause || order.value?.repairAction || order.value?.finishDesc)
)

const verifyText = computed(() => {
  const o = order.value
  if (!o) return '—'
  if (o.status === 60) return '验收通过'
  if (o.status === 90 && o.verifyTime) return '验收不通过，已退回'
  if (o.status === 90) return '已退回，待重新派单'
  if (o.status === 50) return '待验收'
  return '—'
})

const load = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const res = await getOrder(route.params.id)
    order.value = res.data
  } catch (e) {
    // 越权或不存在时给出明确提示，避免整页空白
    order.value = null
    loadError.value = e?.message || '工单加载失败'
  } finally {
    loading.value = false
  }
}

const goEdit = () => router.push({ path: '/order/create', query: { id: order.value.id } })

const handleAccept = async () => {
  try {
    await ElMessageBox.confirm(
      `确认接受工单「${order.value.title}」？`,
      '接单确认',
      { type: 'info', confirmButtonText: '确认接单', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  acting.value = true
  try {
    await acceptOrder(order.value.id)
    ElMessage.success('接单成功')
    load()
  } finally {
    acting.value = false
  }
}

const handleCancel = async () => {
  const { value } = await ElMessageBox.prompt('撤销后工单将关闭，请填写撤销原因', '撤销工单', {
    confirmButtonText: '确认撤销',
    cancelButtonText: '取消',
    inputPlaceholder: '如：重复报修 / 问题已自行恢复',
    inputValidator: (val) => (val && val.trim() ? true : '请填写撤销原因')
  }).catch(() => ({ value: null }))
  if (!value) return
  await cancelOrder(order.value.id, value.trim())
  ElMessage.success('工单已撤销')
  load()
}

onMounted(load)
</script>

<style scoped>
.title-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 16px 20px;
  margin-bottom: 14px;
  border-radius: 10px;
  background: linear-gradient(120deg, #0e2340 0%, #123050 55%, #0f2744 100%);
  color: #dbe8f8;
  box-shadow: 0 8px 24px rgba(13, 40, 78, 0.22);
}

.hero-left {
  min-width: 0;
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.hero-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: #f2f8ff;
}

.overdue-tag {
  padding: 1px 7px;
  border-radius: 3px;
  background: rgba(240, 68, 56, 0.18);
  color: #ff9b93;
  font-size: 11px;
}

.hero-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 9px;
  font-size: 11.5px;
  color: #8aa6c6;
}

.hero-meta .mono {
  font-family: 'Roboto Mono', Consolas, monospace;
  color: #7fb0ff;
}

.hero-meta .evaluated {
  color: #6ee7a8;
}

.hero-meta .reassign-tag {
  color: #ffd68a;
}

.hero-stats {
  display: flex;
  gap: 26px;
  flex: none;
}

.hs-item {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.hs-label {
  font-size: 11px;
  color: #7e9ab9;
}

.hs-value {
  font-size: 19px;
  font-weight: 600;
  font-family: 'Roboto Mono', Consolas, monospace;
  color: #eaf3ff;
  line-height: 1.1;
}

.hs-value em {
  margin-left: 2px;
  font-size: 11px;
  font-style: normal;
  font-weight: 400;
  color: #7e9ab9;
}

.hs-value.small {
  font-size: 12.5px;
  font-weight: 500;
  letter-spacing: 0.2px;
}

.detail-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 372px;
  gap: 14px;
  align-items: start;
}

.main-col {
  display: grid;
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
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel-title {
  position: relative;
  padding-left: 9px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--park-text);
}

.panel-title::before {
  content: '';
  position: absolute;
  left: 0;
  top: 3px;
  bottom: 3px;
  width: 3px;
  border-radius: 2px;
  background: var(--park-primary);
}

.panel-tag {
  padding: 1px 7px;
  border-radius: 3px;
  background: #eef2f8;
  color: var(--park-text-secondary);
  font-size: 11px;
}

.panel-sub {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.info-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px 20px;
  margin: 0;
}

.info-grid > div.full {
  grid-column: 1 / -1;
}

.info-grid dt {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
  margin-bottom: 3px;
}

.info-grid dd {
  margin: 0;
  font-size: 12.5px;
  color: var(--park-text);
  line-height: 1.65;
}

.info-grid dd.desc {
  padding: 8px 10px;
  border-radius: 5px;
  background: #f8fafc;
  border: 1px solid #eef2f8;
  word-break: break-all;
}

.image-block {
  margin-top: 12px;
}

.block-label {
  display: block;
  margin-bottom: 7px;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.image-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.image-row :deep(.el-image) {
  width: 78px;
  height: 78px;
  border-radius: 5px;
  border: 1px solid var(--park-border);
}

.device-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 6px;
  background: #f7f9fc;
  border: 1px solid #eef2f8;
}

.device-icon {
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 7px;
  background: #eaf2ff;
  color: var(--park-primary);
  font-size: 17px;
}

.device-main {
  min-width: 0;
}

.device-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--park-text);
}

.device-sub {
  display: flex;
  gap: 12px;
  margin-top: 3px;
}

.mono {
  font-family: 'Roboto Mono', Consolas, monospace;
  font-size: 11.5px;
  color: var(--park-text-secondary);
}

.device-loc {
  margin-left: auto;
  font-size: 12px;
  color: var(--park-text-secondary);
}

.load-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 64px 24px;
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: 10px;
  box-shadow: var(--park-shadow);
}

.load-error .err-icon {
  font-size: 38px;
  color: var(--park-text-placeholder);
}

.load-error .err-main {
  font-size: 15px;
  font-weight: 600;
  color: var(--park-text);
}

.load-error .err-sub {
  font-size: 12.5px;
  color: var(--park-text-secondary);
  margin-bottom: 6px;
}

.device-empty {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 16px;
  border: 1px dashed var(--park-border);
  border-radius: 8px;
  font-size: 13px;
  color: var(--park-text-placeholder);
  background: var(--park-fill-light, #fafbfc);
}

.dispatch-history {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--park-border);
}

.history-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 5px 0;
  font-size: 11.5px;
  color: var(--park-text-secondary);
}

.history-tag {
  padding: 0 5px;
  border-radius: 3px;
  background: #f1edff;
  color: #5b3fd1;
  font-size: 10.5px;
}

.history-status {
  color: var(--park-text-placeholder);
}

.history-reason {
  color: #b54708;
}

.evaluation {
  margin-top: 14px;
  padding: 12px 14px;
  border-radius: 6px;
  background: linear-gradient(90deg, #fffaf1 0%, #fffdf9 100%);
  border: 1px solid #fbe3b8;
}

.eval-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.eval-user {
  font-size: 12.5px;
  font-weight: 500;
  color: var(--park-text);
}

.eval-score {
  font-size: 12px;
  color: #b54708;
}

.eval-time {
  margin-left: auto;
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.eval-dims {
  display: flex;
  gap: 16px;
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--park-text-secondary);
}

.eval-content {
  margin: 8px 0 0;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--park-text);
}

.timeline-panel {
  position: sticky;
  top: 12px;
}

@media (max-width: 1360px) {
  .detail-layout {
    grid-template-columns: 1fr;
  }

  .timeline-panel {
    position: static;
  }

  .hero {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
