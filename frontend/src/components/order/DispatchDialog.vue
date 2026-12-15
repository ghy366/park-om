<template>
  <el-dialog
    v-model="visible"
    :title="isRedispatch ? '重新派单' : '派单'"
    width="620px"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <div v-if="order" class="order-brief">
      <span class="no">{{ order.orderNo }}</span>
      <span class="title">{{ order.title }}</span>
      <span v-if="isRedispatch" class="redo-tag">退回后重派</span>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="104px" label-position="left">
      <el-form-item label="处理工程师" prop="engineerId">
        <el-select
          v-model="form.engineerId"
          filterable
          placeholder="选择运维工程师（按当前工作量排序）"
          style="width: 100%"
          :loading="loading"
        >
          <el-option
            v-for="engineer in engineers"
            :key="engineer.engineerId"
            :label="engineer.engineerName"
            :value="engineer.engineerId"
          >
            <div class="eng-option">
              <span class="eng-name">{{ engineer.engineerName }}</span>
              <span class="eng-level">{{ engineer.staffLevel || '工程师' }}</span>
              <span class="eng-load" :class="{ busy: (engineer.pendingCount || 0) >= 3 }">
                待处理 {{ engineer.pendingCount || 0 }} 单
              </span>
            </div>
          </el-option>
        </el-select>
        <div v-if="selectedEngineer" class="eng-detail">
          <span v-if="selectedEngineer.skillTags">专长：{{ selectedEngineer.skillTags }}</span>
          <span v-if="selectedEngineer.serviceArea">负责区域：{{ selectedEngineer.serviceArea }}</span>
          <span v-if="selectedEngineer.avgScore">平均评分：{{ selectedEngineer.avgScore }}</span>
        </div>
      </el-form-item>

      <el-form-item label="优先级" prop="priority">
        <el-radio-group v-model="form.priority">
          <el-radio-button v-for="item in PRIORITY_OPTIONS" :key="item.value" :value="item.value">
            {{ item.label }}
          </el-radio-button>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="处理期限">
        <el-date-picker
          v-model="form.expectTime"
          type="datetime"
          placeholder="选择期望完成时间"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 100%"
          :disabled-date="disablePast"
        />
      </el-form-item>

      <el-form-item label="派单说明">
        <el-input
          v-model="form.remark"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="说明现场情况、注意事项或需要携带的工具配件"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">确认派单</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { dispatchOrder, getEngineerOptions } from '@/api/order'
import { PRIORITY_OPTIONS } from '@/utils/order'

const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({
  order: { type: Object, default: null }
})
const emit = defineEmits(['done'])

const formRef = ref()
const engineers = ref([])
const loading = ref(false)
const saving = ref(false)

const form = reactive({
  engineerId: null,
  priority: 3,
  expectTime: null,
  remark: ''
})

const rules = {
  engineerId: [{ required: true, message: '请选择处理工程师', trigger: 'change' }],
  priority: [{ required: true, message: '请选择优先级', trigger: 'change' }]
}

const isRedispatch = computed(() => props.order?.status === 90)

const selectedEngineer = computed(() =>
  engineers.value.find((item) => item.engineerId === form.engineerId)
)

const disablePast = (date) => date.getTime() < Date.now() - 24 * 3600 * 1000

const loadEngineers = async () => {
  loading.value = true
  try {
    const res = await getEngineerOptions()
    engineers.value = res.data || []
  } finally {
    loading.value = false
  }
}

watch(visible, (val) => {
  if (val) {
    form.engineerId = null
    form.priority = props.order?.priority || 3
    form.expectTime = null
    form.remark = ''
    loadEngineers()
  }
})

const reset = () => {
  formRef.value?.clearValidate()
}

const submit = async () => {
  await formRef.value.validate()
  saving.value = true
  try {
    await dispatchOrder(props.order.id, {
      engineerId: form.engineerId,
      priority: form.priority,
      expectTime: form.expectTime,
      remark: form.remark.trim() || null
    })
    ElMessage.success('派单成功')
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

.redo-tag {
  padding: 1px 6px;
  border-radius: 3px;
  background: #fef3e2;
  color: #a15c07;
  font-size: 11px;
}

.eng-option {
  display: flex;
  align-items: center;
  gap: 10px;
}

.eng-name {
  min-width: 56px;
  font-weight: 500;
}

.eng-level {
  font-size: 11px;
  color: #1a5fd0;
  background: #eaf2ff;
  border-radius: 3px;
  padding: 0 5px;
}

.eng-load {
  margin-left: auto;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.eng-load.busy {
  color: #b54708;
}

.eng-detail {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--park-text-secondary);
}
</style>
