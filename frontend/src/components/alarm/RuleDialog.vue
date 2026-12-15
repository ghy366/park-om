<template>
  <el-dialog v-model="visible" :title="isEdit ? '编辑告警规则' : '新增告警规则'" width="620px" @closed="reset">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="108px">
      <el-form-item label="规则名称" prop="ruleName">
        <el-input v-model="form.ruleName" placeholder="如：核心交换机 CPU 阈值" maxlength="80" />
      </el-form-item>
      <el-form-item label="监控指标" prop="metricKey">
        <el-select v-model="form.metricKey" style="width: 100%">
          <el-option v-for="m in METRIC_OPTIONS" :key="m.value" :label="m.label" :value="m.value">
            <span>{{ m.label }}</span><span class="opt-unit">{{ m.unit }}</span>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="告警类型" prop="alarmType">
        <el-select v-model="form.alarmType" style="width: 100%">
          <el-option v-for="t in ALARM_TYPES" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="告警等级" prop="alarmLevel">
        <el-radio-group v-model="form.alarmLevel">
          <el-radio-button v-for="l in ALARM_LEVELS" :key="l.value" :value="l.value">{{ l.label }}</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="判定条件" required>
        <div class="inline">
          <el-select v-model="form.thresholdOp" style="width: 92px">
            <el-option label="≥ 阈值" value=">=" />
            <el-option label="> 阈值" value=">" />
            <el-option label="= 阈值" value="=" />
            <el-option label="≤ 阈值" value="<=" />
            <el-option label="< 阈值" value="<" />
          </el-select>
          <el-input-number v-model="form.thresholdValue" :min="0" :max="100000" :precision="2" :step="1" />
          <span class="unit">{{ metricUnit }}</span>
        </div>
      </el-form-item>
      <el-form-item label="连续异常次数" prop="durationCount">
        <el-input-number v-model="form.durationCount" :min="1" :max="20" />
        <span class="hint">连续 N 次异常才触发，避免瞬时波动</span>
      </el-form-item>
      <el-form-item label="连续正常次数" prop="recoverCount">
        <el-input-number v-model="form.recoverCount" :min="1" :max="20" />
        <span class="hint">连续 N 次正常自动恢复</span>
      </el-form-item>
      <el-form-item label="监控对象">
        <el-select v-model="form.monitorScope" style="width: 100%">
          <el-option label="全部设备" :value="1" />
          <el-option label="指定设备（ID 逗号分隔）" :value="2" />
          <el-option label="指定楼宇（ID 逗号分隔）" :value="3" />
        </el-select>
        <el-input v-if="form.monitorScope !== 1" v-model="form.scopeIds" placeholder="如：1,2,3" />
      </el-form-item>
      <el-form-item label="启用状态">
        <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
      </el-form-item>
      <el-form-item label="规则说明">
        <el-input v-model="form.ruleDesc" type="textarea" :rows="2" maxlength="500" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createRule, updateRule } from '@/api/alarm'
import { ALARM_LEVELS, ALARM_TYPES, METRIC_OPTIONS } from '@/utils/alarm'
const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({ rule: { type: Object, default: null } })
const emit = defineEmits(['success'])
const isEdit = computed(() => !!props.rule?.id)
const formRef = ref()
const saving = ref(false)
const blank = () => ({ ruleName: '', metricKey: 'CPU', alarmType: 2, alarmLevel: 2, thresholdValue: 85,
  thresholdOp: '>=', durationCount: 3, recoverCount: 2, monitorScope: 1, scopeIds: '', enabled: 1, ruleDesc: '' })
const form = reactive(blank())
const metricUnit = computed(() => METRIC_OPTIONS.find((m) => m.value === form.metricKey)?.unit || '')
const rules = {
  ruleName: [{ required: true, message: '规则名称不能为空', trigger: 'blur' }],
  metricKey: [{ required: true, message: '请选择监控指标', trigger: 'change' }],
  alarmType: [{ required: true, message: '请选择告警类型', trigger: 'change' }]
}
watch(() => props.rule, (r) => { Object.assign(form, blank(), r || {}) }, { immediate: true })
function reset() { formRef.value?.clearValidate() }
async function submit() {
  await formRef.value.validate(async (ok) => {
    if (!ok) return
    saving.value = true
    try {
      if (isEdit.value) await updateRule(props.rule.id, form)
      else await createRule(form)
      ElMessage.success(isEdit.value ? '规则已更新' : '规则已创建')
      visible.value = false
      emit('success')
    } finally { saving.value = false }
  })
}
</script>
<style scoped>
.inline { display: flex; align-items: center; gap: 10px; }
.unit { color: var(--park-text-secondary); font-size: 13px; }
.hint { margin-left: 12px; font-size: 12px; color: var(--park-text-placeholder); }
.opt-unit { float: right; color: var(--park-text-placeholder); font-size: 12px; }
</style>
