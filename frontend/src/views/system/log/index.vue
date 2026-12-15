<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">操作日志<span class="title-desc">系统操作与登录审计记录</span></span>
    </div>

    <div class="table-card">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="操作日志" name="operation" />
        <el-tab-pane label="登录日志" name="login" />
      </el-tabs>

      <div class="filter-bar log-filter">
        <el-select v-if="activeTab === 'operation'" v-model="query.module" placeholder="全部模块" clearable filterable @change="handleSearch">
          <el-option v-for="m in moduleOptions" :key="m" :label="m" :value="m" />
        </el-select>
        <el-input
          v-model="query.keyword"
          :placeholder="activeTab === 'operation' ? '操作人账号 / 姓名' : '登录账号'"
          :prefix-icon="Search"
          clearable
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select v-model="query.status" placeholder="全部结果" clearable @change="handleSearch">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          style="width: 260px"
          @change="handleSearch"
        />
        <div class="filter-actions">
          <el-button @click="handleReset">重置</el-button>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        </div>
      </div>

      <!-- 操作日志 -->
      <el-table v-if="activeTab === 'operation'" :data="list" v-loading="loading" stripe>
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="log-expand">
              <div class="expand-row"><span class="expand-label">请求地址</span><span class="mono">{{ row.requestMethod }} {{ row.requestUrl }}</span></div>
              <div class="expand-row"><span class="expand-label">请求参数</span><pre class="mono param">{{ formatJson(row.requestParam) }}</pre></div>
              <div v-if="row.errorMsg" class="expand-row"><span class="expand-label">错误信息</span><span class="error-text">{{ row.errorMsg }}</span></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作人" min-width="140">
          <template #default="{ row }">
            <div class="log-user">{{ row.realName || row.username }}</div>
            <div class="log-sub mono">{{ row.username }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="module" label="模块" width="110" />
        <el-table-column prop="operation" label="操作" min-width="150" show-overflow-tooltip />
        <el-table-column label="结果" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="90" align="center">
          <template #default="{ row }">{{ row.costTime != null ? row.costTime + 'ms' : '—' }}</template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" width="130">
          <template #default="{ row }"><span class="mono">{{ row.ip || '—' }}</span></template>
        </el-table-column>
        <el-table-column prop="createTime" label="操作时间" width="170" />
      </el-table>

      <!-- 登录日志 -->
      <el-table v-else :data="list" v-loading="loading" stripe>
        <el-table-column prop="username" label="登录账号" min-width="120" />
        <el-table-column label="结果" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="msg" label="提示" min-width="150" show-overflow-tooltip />
        <el-table-column prop="ip" label="登录 IP" width="140">
          <template #default="{ row }"><span class="mono">{{ row.ip || '—' }}</span></template>
        </el-table-column>
        <el-table-column prop="browser" label="浏览器" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.browser || '—' }}</template>
        </el-table-column>
        <el-table-column prop="os" label="操作系统" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.os || '—' }}</template>
        </el-table-column>
        <el-table-column prop="loginTime" label="登录时间" width="170" />
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @change="load"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { pageLoginLogs, pageOperationLogs } from '@/api/system'

const activeTab = ref('operation')
const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref(null)
const query = ref({ page: 1, size: 20, module: '', keyword: '', status: null, startDate: '', endDate: '' })

const moduleOptions = computed(() => [...new Set(list.value.map((r) => r.module).filter(Boolean))])

function buildParams() {
  const p = { ...query.value }
  if (dateRange.value?.length === 2) {
    p.startDate = dateRange.value[0]
    p.endDate = dateRange.value[1]
  } else {
    p.startDate = ''
    p.endDate = ''
  }
  return p
}

async function load() {
  loading.value = true
  try {
    const res = activeTab.value === 'operation'
      ? await pageOperationLogs(buildParams())
      : await pageLoginLogs(buildParams())
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.value.page = 1
  load()
}
function handleReset() {
  query.value = { page: 1, size: 20, module: '', keyword: '', status: null, startDate: '', endDate: '' }
  dateRange.value = null
  load()
}
function handleTabChange() {
  query.value.page = 1
  load()
}
function formatJson(s) {
  if (!s) return '—'
  try {
    return JSON.stringify(JSON.parse(s), null, 2)
  } catch (e) {
    return s
  }
}

onMounted(load)
</script>

<style scoped>
.log-filter { margin-top: 4px; }
.log-user { font-size: 13px; color: #243342; font-weight: 500; }
.log-sub { font-size: 11px; color: #7d8ea3; margin-top: 2px; }
.log-expand { padding: 6px 14px 10px 48px; }
.expand-row { display: flex; gap: 10px; margin-bottom: 6px; font-size: 12px; align-items: baseline; }
.expand-label { flex: none; color: #8b9bb0; width: 64px; }
.mono { font-family: 'JetBrains Mono', Consolas, monospace; }
.param { margin: 0; white-space: pre-wrap; word-break: break-all; color: #2f6f9d; background: #f4f7fb; padding: 6px 8px; border-radius: 4px; max-width: 720px; }
.error-text { color: #d45454; }
</style>
