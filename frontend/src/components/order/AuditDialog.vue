<template>
  <el-dialog
    v-model="visible"
    title="审核工单"
    width="580px"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <div v-if="order" class="order-brief">
      <span class="no">{{ order.orderNo }}</span>
      <span class="title">{{ order.title }}</span>
      <PriorityTag v-if="order.priority" :priority="order.priority" />
    </div>

    <!-- 审核前先把报修内容摊开，避免管理员凭标题拍板 -->
    <div v-loading="loading" class="audit-info">
      <div class="info-row">
        <span class="k">故障类型</span>
        <span class="v">{{ detail?.faultTypeName || '—' }}</span>
        <span class="k">报修人</span>
        <span class="v">{{ order?.reporterName || '—' }}<em v-if="order?.reporterPhone">{{ order.reporterPhone }}</em></span>
      </div>
      <div class="info-row">
        <span class="k">发生时间</span>
        <span class="v">{{ detail?.faultTime || '—' }}</span>
        <span class="k">关联设备</span>
        <span class="v">{{ order?.deviceName || '—' }}<em v-if="order?.deviceIp">{{ order.deviceIp }}</em></span>
      </div>
      <div class="info-row">
        <span class="k">所在位置</span>
        <span class="v span3">
          {{ locationText }}
        </span>
      </div>
      <div class="info-desc">
        <span class="k">故障描述</span>
        <p>{{ detail?.faultDesc || '—' }}</p>
      </div>
      <div v-if="detail?.faultImageList?.length" class="info-images">
        <el-image
          v-for="(url, index) in detail.faultImageList"
          :key="url"
          :src="url"
          :preview-src-list="detail.faultImageList"
          :initial-index="index"
          fit="cover"
          preview-teleported
        />
      </div>
    </div>

    <el-form label-width="88px" label-position="left">
      <el-form-item label="审核结果">
        <el-radio-group v-model="form.pass">
          <el-radio-button :value="true">审核通过</el-radio-button>
          <el-radio-button :value="false">审核驳回</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item
        :label="form.pass ? '审核意见' : '驳回原因'"
        :required="!form.pass"
      >
        <el-input
          v-model="form.remark"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          :placeholder="form.pass ? '可选，说明审核结论' : '必填，说明驳回原因，便于报修人修改后重提'"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ form.pass ? '确认通过' : '确认驳回' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { auditOrder, getOrder } from '@/api/order'
import PriorityTag from './PriorityTag.vue'

const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({
  order: { type: Object, default: null }
})
const emit = defineEmits(['done'])

const form = reactive({ pass: true, remark: '' })
const saving = ref(false)
const loading = ref(false)
const detail = ref(null)

// 列表行只有楼宇名，详情里才有楼层/机房，优先用详情拼完整位置
const locationText = computed(() => {
  const src = detail.value || props.order || {}
  return [src.buildingName, src.floorName, src.roomName].filter(Boolean).join(' / ') || '—'
})

const loadDetail = async () => {
  if (!props.order?.id) return
  loading.value = true
  try {
    const res = await getOrder(props.order.id)
    detail.value = res.data
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

watch(visible, (val) => {
  if (val) {
    form.pass = true
    form.remark = ''
    detail.value = null
    loadDetail()
  }
})

const reset = () => {
  form.pass = true
  form.remark = ''
}

const submit = async () => {
  if (!form.pass && !form.remark.trim()) {
    ElMessage.warning('驳回工单必须填写驳回原因')
    return
  }
  saving.value = true
  try {
    await auditOrder(props.order.id, { pass: form.pass, remark: form.remark.trim() || null })
    ElMessage.success(form.pass ? '审核通过，工单进入待派单' : '工单已驳回')
    visible.value = false
    emit('done')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.order-brief {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  padding: 9px 12px;
  border-radius: 6px;
  background: #f7f9fc;
  border: 1px solid var(--park-border);
  font-size: 12.5px;
}

.order-brief .no {
  font-family: 'Roboto Mono', Consolas, monospace;
  color: var(--park-primary);
}

.order-brief .title {
  flex: 1;
  color: var(--park-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.audit-info {
  margin-bottom: 14px;
  padding: 12px 14px;
  border: 1px solid var(--park-border);
  border-radius: 8px;
  background: #fbfcfe;
  min-height: 60px;
}

.info-row {
  display: grid;
  grid-template-columns: 60px 1fr 60px 1fr;
  gap: 6px 10px;
  align-items: baseline;
  font-size: 12.5px;
  line-height: 1.9;
}

.info-row .k,
.info-desc .k {
  color: var(--park-text-placeholder);
}

.info-row .v {
  color: var(--park-text);
}

.info-row .v em {
  margin-left: 8px;
  font-style: normal;
  color: var(--park-text-secondary);
  font-family: 'Roboto Mono', Consolas, monospace;
  font-size: 11.5px;
}

.info-row .span3 {
  grid-column: span 3;
}

.info-desc {
  margin-top: 6px;
  font-size: 12.5px;
}

.info-desc p {
  margin: 2px 0 0;
  padding: 8px 10px;
  border-radius: 6px;
  background: #fff;
  border: 1px solid var(--park-border);
  color: var(--park-text);
  line-height: 1.7;
  max-height: 84px;
  overflow-y: auto;
}

.info-images {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}

.info-images :deep(.el-image) {
  width: 62px;
  height: 62px;
  border-radius: 6px;
  overflow: hidden;
  border: 1px solid var(--park-border);
}
</style>
