<template>
  <el-dialog
    v-model="visible"
    title="提交维修结果"
    width="720px"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <div v-if="order" class="order-brief">
      <span class="no">{{ order.orderNo }}</span>
      <span class="title">{{ order.title }}</span>
      <span class="device">{{ order.deviceName || '未关联设备' }}</span>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" label-position="left">
      <el-form-item label="故障原因" prop="faultCause">
        <el-input
          v-model="form.faultCause"
          type="textarea"
          :rows="2"
          maxlength="500"
          show-word-limit
          placeholder="定位到的根本原因，如光模块衰耗、地址池耗尽"
        />
      </el-form-item>

      <el-form-item label="诊断过程">
        <el-input
          v-model="form.diagnoseDesc"
          type="textarea"
          :rows="3"
          maxlength="1000"
          show-word-limit
          placeholder="排查步骤与判断依据，便于后续复盘"
        />
      </el-form-item>

      <el-form-item label="维修措施" prop="repairAction">
        <el-input
          v-model="form.repairAction"
          type="textarea"
          :rows="3"
          maxlength="1000"
          show-word-limit
          placeholder="实际执行的修复动作"
        />
      </el-form-item>

      <div class="form-row">
        <el-form-item label="更换配件">
          <el-input v-model="form.replaceParts" maxlength="500" placeholder="无则填「无」" />
        </el-form-item>
        <el-form-item label="处理时长">
          <el-input-number v-model="form.repairDuration" :min="1" :max="100000" controls-position="right" style="width: 100%" />
          <span class="unit">分钟</span>
        </el-form-item>
      </div>

      <el-form-item label="处理结果" prop="finishDesc">
        <el-input
          v-model="form.finishDesc"
          type="textarea"
          :rows="3"
          maxlength="1000"
          show-word-limit
          placeholder="修复后的验证结果，如「端口 up，终端可正常上网」"
        />
      </el-form-item>

      <el-form-item label="维修后图片">
        <ImageUpload v-model="form.finishImages" :limit="4" hint="上传维修完成后的现场照片，最多 4 张" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">提交并等待验收</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { submitResult } from '@/api/order'
import ImageUpload from './ImageUpload.vue'

const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({
  order: { type: Object, default: null }
})
const emit = defineEmits(['done'])

const formRef = ref()
const saving = ref(false)

const form = reactive({
  faultCause: '',
  diagnoseDesc: '',
  repairAction: '',
  replaceParts: '',
  repairDuration: 30,
  finishDesc: '',
  finishImages: []
})

const rules = {
  faultCause: [{ required: true, message: '请填写故障原因', trigger: 'blur' }],
  repairAction: [{ required: true, message: '请填写维修措施', trigger: 'blur' }],
  finishDesc: [{ required: true, message: '请填写处理结果，否则无法提交验收', trigger: 'blur' }]
}

watch(visible, (val) => {
  if (val) {
    form.faultCause = ''
    form.diagnoseDesc = ''
    form.repairAction = ''
    form.replaceParts = ''
    form.repairDuration = 30
    form.finishDesc = ''
    form.finishImages = []
  }
})

const reset = () => {
  formRef.value?.clearValidate()
}

const submit = async () => {
  await formRef.value.validate()
  saving.value = true
  try {
    await submitResult(props.order.id, {
      faultCause: form.faultCause.trim(),
      diagnoseDesc: form.diagnoseDesc.trim() || null,
      repairAction: form.repairAction.trim(),
      replaceParts: form.replaceParts.trim() || null,
      repairDuration: form.repairDuration || null,
      finishDesc: form.finishDesc.trim(),
      finishImages: form.finishImages.length ? form.finishImages.join(',') : null
    })
    ElMessage.success('维修结果已提交，等待报修人验收')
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
  margin-bottom: 16px;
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

.order-brief .device {
  color: var(--park-text-secondary);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}

.unit {
  margin-left: 6px;
  font-size: 12px;
  color: var(--park-text-secondary);
}
</style>
