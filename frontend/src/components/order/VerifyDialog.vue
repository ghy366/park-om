<template>
  <el-dialog
    v-model="visible"
    title="验收工单"
    width="640px"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <div v-if="order" class="order-brief">
      <span class="no">{{ order.orderNo }}</span>
      <span class="title">{{ order.title }}</span>
    </div>

    <!-- 展示维修结果，供报修人判断是否通过 -->
    <div v-if="order" class="result-block">
      <div class="block-title">维修结果</div>
      <dl class="result-list">
        <div v-if="order.faultCause"><dt>故障原因</dt><dd>{{ order.faultCause }}</dd></div>
        <div v-if="order.repairAction"><dt>维修措施</dt><dd>{{ order.repairAction }}</dd></div>
        <div v-if="order.replaceParts"><dt>更换配件</dt><dd>{{ order.replaceParts }}</dd></div>
        <div v-if="order.finishDesc"><dt>处理结果</dt><dd>{{ order.finishDesc }}</dd></div>
        <div v-if="order.repairDuration"><dt>处理时长</dt><dd>{{ order.repairDuration }} 分钟</dd></div>
        <div v-if="order.finishTime"><dt>完成时间</dt><dd>{{ order.finishTime }}</dd></div>
      </dl>
      <div v-if="order.finishImageList?.length" class="result-images">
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

    <el-form label-width="88px" label-position="left">
      <el-form-item label="验收结果">
        <el-radio-group v-model="form.pass">
          <el-radio-button :value="true">验收通过</el-radio-button>
          <el-radio-button :value="false">验收不通过</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item :label="form.pass ? '验收意见' : '退回原因'" :required="!form.pass">
        <el-input
          v-model="form.remark"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          :placeholder="form.pass ? '可选，说说维修情况' : '必填，说明哪里没修好，工单将退回由管理员重新派单'"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ form.pass ? '确认验收' : '确认退回' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { verifyOrder } from '@/api/order'

const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({
  order: { type: Object, default: null }
})
const emit = defineEmits(['done'])

const form = reactive({ pass: true, remark: '' })
const saving = ref(false)

watch(visible, (val) => {
  if (val) {
    form.pass = true
    form.remark = ''
  }
})

const reset = () => {
  form.pass = true
  form.remark = ''
}

const submit = async () => {
  if (!form.pass && !form.remark.trim()) {
    ElMessage.warning('验收不通过必须填写退回原因')
    return
  }
  saving.value = true
  try {
    await verifyOrder(props.order.id, { pass: form.pass, remark: form.remark.trim() || null })
    ElMessage.success(form.pass ? '验收通过，工单已完成' : '已退回，等待管理员重新派单')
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
  margin-bottom: 14px;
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
  color: var(--park-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-block {
  margin-bottom: 16px;
  padding: 12px 14px;
  border-radius: 6px;
  background: linear-gradient(180deg, #f6faff 0%, #fdfefe 100%);
  border: 1px solid #dbe8fb;
}

.block-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--park-primary-dark);
  margin-bottom: 8px;
}

.result-list {
  margin: 0;
  display: grid;
  gap: 5px;
}

.result-list > div {
  display: flex;
  gap: 10px;
  font-size: 12.5px;
  line-height: 1.6;
}

.result-list dt {
  flex: none;
  width: 68px;
  color: var(--park-text-placeholder);
}

.result-list dd {
  margin: 0;
  color: var(--park-text);
  word-break: break-all;
}

.result-images {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}

.result-images :deep(.el-image) {
  width: 72px;
  height: 72px;
  border-radius: 5px;
  border: 1px solid var(--park-border);
}
</style>
