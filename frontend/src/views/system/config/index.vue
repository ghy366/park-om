<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">系统配置<span class="title-desc">系统运行参数，修改后立即生效</span></span>
      <el-button :icon="Refresh" circle @click="load" />
    </div>

    <div class="table-card">
      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">共 {{ list.length }} 项配置</span>
        </div>
        <div class="toolbar-right">
          <el-input v-model="keyword" placeholder="搜索键名 / 名称 / 说明" :prefix-icon="Search" clearable style="width: 240px" />
        </div>
      </div>

      <el-table :data="filteredList" v-loading="loading" stripe>
        <el-table-column label="配置项" min-width="220">
          <template #default="{ row }">
            <div class="cfg-name">{{ row.configName }}</div>
            <div class="cfg-key mono">{{ row.configKey }}</div>
          </template>
        </el-table-column>
        <el-table-column label="当前值" min-width="160">
          <template #default="{ row }">
            <span class="cfg-value mono">{{ row.configValue ?? '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.configType)">{{ row.configType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column prop="updateTime" label="最后修改" width="170">
          <template #default="{ row }">{{ row.updateTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">修改</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="editVisible" :title="`修改配置 · ${editing?.configName || ''}`" width="440px">
      <div class="edit-key mono">{{ editing?.configKey }}</div>
      <div v-if="editing?.remark" class="edit-remark">{{ editing.remark }}</div>
      <el-switch v-if="editing?.configType === 'boolean'" v-model="boolValue" active-text="开" inactive-text="关" />
      <el-input-number v-else-if="editing?.configType === 'number'" v-model="numValue" :min="0" style="width: 200px" />
      <el-input v-else v-model="textValue" placeholder="请输入配置值" />
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { listConfigs, updateConfig } from '@/api/system'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const keyword = ref('')
const editVisible = ref(false)
const editing = ref(null)
const textValue = ref('')
const numValue = ref(0)
const boolValue = ref(false)

const filteredList = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return list.value
  return list.value.filter((c) =>
    [c.configKey, c.configName, c.remark].some((f) => String(f || '').toLowerCase().includes(k)))
})

async function load() {
  loading.value = true
  try {
    const res = await listConfigs()
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openEdit(row) {
  editing.value = row
  if (row.configType === 'boolean') boolValue.value = String(row.configValue).toLowerCase() === 'true'
  else if (row.configType === 'number') numValue.value = Number(row.configValue) || 0
  else textValue.value = row.configValue ?? ''
  editVisible.value = true
}

async function save() {
  const row = editing.value
  let value
  if (row.configType === 'boolean') value = boolValue.value ? 'true' : 'false'
  else if (row.configType === 'number') value = String(numValue.value)
  else value = textValue.value.trim()
  if (value === '' && row.configType !== 'string') {
    ElMessage.warning('配置值不能为空')
    return
  }
  saving.value = true
  try {
    await updateConfig({ id: row.id, value })
    ElMessage.success('配置已保存，立即生效')
    editVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

function typeTag(t) {
  return ({ number: 'warning', boolean: 'success', json: 'danger', string: 'info' })[t] ?? 'info'
}

onMounted(load)
</script>

<style scoped>
.cfg-name { font-size: 13px; color: #243342; font-weight: 500; }
.cfg-key { font-size: 11px; color: #7d8ea3; margin-top: 2px; }
.cfg-value { font-size: 13px; color: #2f6f9d; font-weight: 600; }
.mono { font-family: 'JetBrains Mono', Consolas, monospace; }
.text-secondary { color: #9aa9bb; font-size: 12px; }
.edit-key { font-size: 12px; color: #7d8ea3; margin-bottom: 6px; }
.edit-remark { font-size: 12px; color: #9aa9bb; margin-bottom: 12px; }
</style>
