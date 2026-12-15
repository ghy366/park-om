<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">运维人员<span class="title-desc">工程师档案、技能专长与实时工作量</span></span>
      <el-button :icon="Refresh" circle @click="load" />
    </div>

    <div v-loading="loading" class="staff-grid">
      <div v-for="s in list" :key="s.id" class="staff-card">
        <div class="staff-head">
          <span class="staff-avatar">{{ (s.realName || '工').slice(0, 1) }}</span>
          <div class="staff-head-text">
            <div class="staff-name">
              {{ s.realName }}
              <el-tag size="small" type="info" effect="plain">{{ s.staffLevel || '工程师' }}</el-tag>
            </div>
            <div class="staff-no mono">{{ s.staffNo || '—' }} · {{ s.username }}</div>
          </div>
          <el-tag size="small" :type="workTagType(s.workStatus)">{{ workStatusText(s.workStatus) }}</el-tag>
        </div>

        <div class="staff-meta">
          <span class="meta-item"><el-icon><Phone /></el-icon>{{ s.phone || '—' }}</span>
          <span class="meta-item"><el-icon><Location /></el-icon>{{ s.serviceArea || '全域' }}</span>
        </div>

        <div class="staff-skills">
          <el-tag v-for="t in skillList(s.skillTags)" :key="t" size="small" effect="plain" class="skill-tag">{{ t }}</el-tag>
          <span v-if="!skillList(s.skillTags).length" class="text-secondary">暂无技能标签</span>
        </div>

        <div class="staff-stats">
          <div class="stat-cell">
            <span class="stat-num">{{ s.totalOrders ?? 0 }}</span>
            <span class="stat-label">累计工单</span>
          </div>
          <div class="stat-cell">
            <span class="stat-num accent">{{ s.activeOrders ?? 0 }}</span>
            <span class="stat-label">在办</span>
          </div>
          <div class="stat-cell">
            <span class="stat-num">{{ s.completedOrders ?? 0 }}</span>
            <span class="stat-label">已完成</span>
          </div>
          <div class="stat-cell">
            <span class="stat-num star">★ {{ s.avgScore ?? '—' }}</span>
            <span class="stat-label">平均评分</span>
          </div>
          <div class="stat-cell">
            <span class="stat-num">{{ formatDuration(s.avgDuration) }}</span>
            <span class="stat-label">平均修复</span>
          </div>
        </div>
      </div>

      <el-empty v-if="!loading && !list.length" description="暂无运维人员档案" class="grid-empty" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Phone, Location, Refresh } from '@element-plus/icons-vue'
import { listEngineers } from '@/api/engineer'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const canView = computed(() => userStore.hasPermission('park:engineer:list'))
const loading = ref(false)
const list = ref([])

async function load() {
  if (!canView.value) return
  loading.value = true
  try {
    const res = await listEngineers()
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

function skillList(tags) {
  return String(tags || '').split(',').map((t) => t.trim()).filter(Boolean)
}

function workStatusText(v) {
  return ({ 0: '离岗', 1: '在岗', 2: '忙碌中', 3: '休假' })[v] ?? '未知'
}
function workTagType(v) {
  return ({ 0: 'info', 1: 'success', 2: 'warning', 3: 'info' })[v] ?? 'info'
}
function formatDuration(min) {
  if (min == null) return '—'
  return min >= 60 ? `${Math.floor(min / 60)}时${min % 60}分` : `${min}分`
}

onMounted(load)
</script>

<style scoped>
.staff-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(330px, 1fr));
  gap: 14px;
  min-height: 200px;
}
.grid-empty { grid-column: 1 / -1; }
.staff-card {
  background: #fff;
  border: 1px solid var(--park-border, #e4e9f0);
  border-radius: 8px;
  padding: 16px;
  transition: box-shadow 0.25s, transform 0.25s;
}
.staff-card:hover { box-shadow: 0 6px 18px rgba(30, 80, 160, 0.12); transform: translateY(-2px); }
.staff-head { display: flex; align-items: center; gap: 12px; }
.staff-avatar {
  width: 42px; height: 42px; border-radius: 50%; flex: none;
  display: grid; place-items: center;
  background: linear-gradient(135deg, #2f9de0, #17d3c4);
  color: #fff; font-size: 17px; font-weight: 600;
}
.staff-head-text { flex: 1; min-width: 0; }
.staff-name { font-size: 15px; font-weight: 600; color: #243342; display: flex; align-items: center; gap: 6px; }
.staff-no { font-size: 12px; color: #7d8ea3; margin-top: 2px; }
.staff-meta { display: flex; flex-wrap: wrap; gap: 6px 16px; margin: 10px 0 8px; font-size: 12px; color: #5c7186; }
.meta-item { display: inline-flex; align-items: center; gap: 4px; }
.meta-item .el-icon { font-size: 13px; color: #2f9de0; }
.staff-skills { display: flex; flex-wrap: wrap; gap: 5px; margin-bottom: 12px; min-height: 22px; }
.skill-tag { color: #2f6f9d; }
.staff-stats {
  display: grid; grid-template-columns: repeat(5, 1fr); gap: 4px;
  border-top: 1px dashed var(--park-border, #e4e9f0);
  padding-top: 10px;
}
.stat-cell { text-align: center; }
.stat-num { font-size: 14px; font-weight: 600; color: #243342; font-variant-numeric: tabular-nums; display: block; }
.stat-num.accent { color: #e68a2e; }
.stat-num.star { color: #d99b26; font-size: 12px; }
.stat-label { font-size: 11px; color: #8b9bb0; }
.mono { font-family: 'JetBrains Mono', Consolas, monospace; }
.text-secondary { color: #9aa9bb; font-size: 12px; }
</style>
