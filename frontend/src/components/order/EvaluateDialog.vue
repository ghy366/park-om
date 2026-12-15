<template>
  <el-dialog
    v-model="visible"
    title="工单评价"
    width="560px"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <div v-if="order" class="order-brief">
      <span class="no">{{ order.orderNo }}</span>
      <span class="title">{{ order.title }}</span>
    </div>

    <div class="score-block">
      <div class="score-item">
        <span class="score-label">维修质量</span>
        <el-rate v-model="form.qualityScore" :colors="colors" size="large" />
      </div>
      <div class="score-item">
        <span class="score-label">响应速度</span>
        <el-rate v-model="form.speedScore" :colors="colors" size="large" />
      </div>
      <div class="score-item">
        <span class="score-label">服务态度</span>
        <el-rate v-model="form.attitudeScore" :colors="colors" size="large" />
      </div>
    </div>

    <div class="overall">
      <span class="score-label">综合评分</span>
      <el-rate v-model="form.score" :colors="colors" size="large" show-score score-template="{value} 分" />
    </div>

    <el-form label-position="top">
      <el-form-item label="评价内容">
        <el-input
          v-model="form.content"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="说说这次维修体验，帮助我们把服务做得更好"
        />
      </el-form-item>
    </el-form>

    <p class="tip">每张工单只能评价一次，提交后不可修改。</p>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">提交评价</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { evaluateOrder } from '@/api/order'

const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({
  order: { type: Object, default: null }
})
const emit = defineEmits(['done'])

const colors = ['#f79009', '#f79009', '#f79009']

const form = reactive({
  qualityScore: 5,
  speedScore: 5,
  attitudeScore: 5,
  score: 5,
  content: ''
})
const saving = ref(false)

watch(visible, (val) => {
  if (val) {
    form.qualityScore = 5
    form.speedScore = 5
    form.attitudeScore = 5
    form.score = 5
    form.content = ''
  }
})

const reset = () => {}

const submit = async () => {
  if (!form.score) {
    ElMessage.warning('请选择综合评分')
    return
  }
  saving.value = true
  try {
    await evaluateOrder(props.order.id, {
      score: form.score,
      qualityScore: form.qualityScore || null,
      speedScore: form.speedScore || null,
      attitudeScore: form.attitudeScore || null,
      content: form.content.trim() || null
    })
    ElMessage.success('评价提交成功，感谢你的反馈')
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

.score-block {
  display: grid;
  gap: 8px;
  padding: 12px 14px;
  border-radius: 6px;
  background: #fbfcfe;
  border: 1px solid var(--park-border);
}

.score-item,
.overall {
  display: flex;
  align-items: center;
  gap: 14px;
}

.overall {
  margin: 12px 0 8px;
  padding: 10px 14px;
  border-radius: 6px;
  background: linear-gradient(90deg, #fff8ec 0%, #fffdf8 100%);
  border: 1px solid #fbe3b8;
}

.score-label {
  width: 68px;
  font-size: 12.5px;
  color: var(--park-text-secondary);
}

.tip {
  margin: 0 0 4px;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}
</style>
