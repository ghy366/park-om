<template>
  <div class="screen-root">
    <div class="bg-grid"></div>
    <div class="bg-glow"></div>

    <!-- ============ 顶部 ============ -->
    <header class="screen-head">
      <div class="head-left">
        <div class="head-squares"><i v-for="i in 6" :key="i"></i></div>
        <div class="head-icons">
          <el-icon><Camera /></el-icon><el-icon><Grid /></el-icon><el-icon><Monitor /></el-icon>
          <el-icon><Picture /></el-icon><el-icon><Star /></el-icon>
        </div>
        <span class="head-clock">{{ clock }}</span>
      </div>
      <div class="head-center"><span class="hc-glow"></span><span class="hc-line"></span></div>
      <div class="head-right">
        <span class="head-bell"><el-icon><WarningFilled /></el-icon></span>
        <el-icon class="hd-ico"><Lock /></el-icon>
        <el-icon class="hd-ico"><Setting /></el-icon>
        <el-icon class="hd-ico"><User /></el-icon>
        <span class="live-badge"><i></i>实时数据</span>
        <span v-if="data?.monitor?.mock" class="mock-badge">MOCK</span>
        <button class="icon-btn" title="返回管理后台" @click="go('/dashboard')"><el-icon><Back /></el-icon></button>
      </div>
    </header>

    <!-- ============ 主体 ============ -->
    <main class="screen-main">
      <!-- 左列 -->
      <aside class="side-col left">
        <ScreenPanel title="设备运行健康度" :tag="deviceDenied ? '无权限' : '实时'">
          <div v-if="deviceDenied" class="denied">当前角色无设备数据权限</div>
          <template v-else>
            <div class="health-top">
              <ChartCard type="ring" :data="deviceRing" :height="94" :center-value="onlineRate + '%'"
                         center-text="在线率" :colors="['#22d3c5', '#2f9de0', '#f05a5a', '#f7a13b']" unit=" 台" />
            </div>
            <div class="mini-grid">
              <div v-for="k in deviceMinis" :key="k.label" class="mini-item">
                <span class="mi-label">{{ k.label }}</span>
                <span class="mi-value" :style="{ color: k.color }">{{ k.value }}</span>
              </div>
            </div>
          </template>
        </ScreenPanel>

        <ScreenPanel title="资源概览" tag="六维">
          <div class="res-grid">
            <div v-for="r in resourceTiles" :key="r.label" class="res-tile" @click="go(r.path)">
              <el-icon class="rt-icon"><component :is="r.icon" /></el-icon>
              <span class="rt-value">{{ r.value }}</span>
              <span class="rt-label">{{ r.label }}</span>
            </div>
          </div>
        </ScreenPanel>

        <ScreenPanel title="近 24 小时告警趋势" :tag="alarmDenied ? '无权限' : (data?.alarm?.todayNew ?? 0) + ' 今日新增'" class="flex-1">
          <div v-if="alarmDenied" class="denied">当前角色无告警数据权限</div>
          <ChartCard v-else type="line" :data="trendData" :height="118" color="#4fd0ff" unit=" 条" />
        </ScreenPanel>

        <ScreenPanel title="实时告警" :tag="(data?.alarm?.unconfirmed ?? 0) + ' 未确认'" class="flex-1">
          <div v-if="alarmDenied" class="denied">当前角色无告警数据权限</div>
          <div v-else-if="!recent.length" class="denied">当前没有告警记录</div>
          <div v-else class="alarm-list">
            <div v-for="a in recent" :key="a.id" class="alarm-row" @click="go('/alarm/detail/' + a.id)">
              <span class="al-dot" :style="{ background: levelColor(a.alarmLevel) }"></span>
              <span class="al-title">{{ a.alarmTitle }}</span>
              <span class="al-time">{{ shortTime(a.firstTime) }}</span>
            </div>
          </div>
        </ScreenPanel>
      </aside>

      <!-- 中央 3D 园区 -->
      <section class="center-stage">
        <!-- 参考图：8 个紧凑图标模块条，位于三维区域顶部 -->
        <div class="stage-modules">
          <button v-for="m in modules" :key="m.key" class="sm-btn"
                  :class="{ active: activeModule === m.key }"
                  :title="m.label + '：' + m.valueText" @click="activeModule = m.key">
            <el-icon><component :is="m.icon" /></el-icon>
            <span class="sm-dash"></span>
            <span class="sm-val">{{ m.valueText }}</span>
          </button>
        </div>

        <div class="stage-canvas">
          <ParkScene3D ref="sceneRef"
                       :key="sceneBuildings.length + '-' + (alarmBuilding?.name || 'none')"
                       :buildings="sceneBuildings" :devices="data?.devices || []"
                       :building-rank="data?.alarm?.buildingRank || []" :active-id="activeBuildingId"
                       model-url="/models/LittlestTokyo.glb" :landmark="landmarkOn"
                       :mock="data?.monitor?.mock !== false"
                       @select="onSelectBuilding" @fallback="onSceneFallback"
                       @snapshots="onSnapshots" />
          <div v-if="!sceneBuildings.length" class="data-note">
            当前角色无楼宇数据权限 · 仅显示空间示意体块（无业务数据）
          </div>
          <div class="stage-tools">
            <span class="st-count">{{ sceneBuildings.length }} 栋楼宇 · {{ data?.totalDevices ?? '—' }} 台设备</span>
            <button class="tool-btn" :class="{ on: landmarkOn }" :title="landmarkOn ? '切换为程序化三维园区' : '接入 GLB 真实模型地标'"
                    @click="landmarkOn = !landmarkOn">
              <el-icon><Box /></el-icon> {{ landmarkOn ? 'GLB 地标' : 'GLB 模型' }}
            </button>
            <button class="tool-btn" @click="resetScene"><el-icon><Aim /></el-icon> 全景</button>
            <button class="tool-btn" @click="load"><el-icon><Refresh /></el-icon> 刷新</button>
          </div>
          <div v-if="selectedBuilding" class="selected-float">
            <div class="sf-title">{{ selectedBuilding.name }}</div>
            <div class="sf-row">设备 <b>{{ selectedBuilding.devices ?? '—' }}</b> 台</div>
            <div class="sf-row">告警 <b>{{ selectedBuilding.alarms ?? '—' }}</b> 条</div>
            <button class="sf-close" @click="selectedBuilding = null">×</button>
          </div>
          <div v-if="sceneNote" class="scene-note">{{ sceneNote }}</div>
        </div>
      </section>

      <!-- 右列 -->
      <aside class="side-col right">
        <ScreenPanel title="设备类型分布" :tag="(data?.device?.typeStats || []).length + ' 类'">
          <div v-if="deviceDenied" class="denied">当前角色无设备数据权限</div>
          <div v-else class="meter-list">
            <div v-for="(t, i) in typeRows" :key="t.name" class="meter-row">
              <el-icon class="mr-icon"><component :is="typeIcons[i % typeIcons.length]" /></el-icon>
              <span class="mr-name">{{ t.name }}</span>
              <span class="mr-track"><i :style="{ width: t.percent + '%' }"></i></span>
              <span class="mr-value">{{ t.value }}</span>
            </div>
          </div>
        </ScreenPanel>

        <ScreenPanel title="告警等级与工单状态" class="flex-1">
          <div v-if="alarmDenied" class="denied">当前角色无告警数据权限</div>
          <template v-else>
            <div class="dual-head"><span>告警等级分布</span><span>工单状态分布</span></div>
            <div class="dual-charts">
              <ChartCard type="ring" :data="levelData" :height="104" :center-value="data?.alarm?.total ?? 0"
                         center-text="告警总数" :colors="['#f05a5a', '#f7a13b', '#2f9de0', '#7c7bff']" unit=" 条" />
              <ChartCard type="line" :data="orderTrend" :height="104" color="#22d3c5" unit=" 单" :show-axis="false" />
            </div>
          </template>
        </ScreenPanel>

        <ScreenPanel title="楼宇告警排行" :tag="(data?.alarm?.buildingRank || []).length + ' 栋'" class="flex-1">
          <div v-if="alarmDenied" class="denied">当前角色无告警数据权限</div>
          <ChartCard v-else type="bar" :data="buildingRankData" :height="124" color="#4fd0ff" unit=" 条" />
        </ScreenPanel>

        <ScreenPanel title="告警类型分布" class="flex-1">
          <div v-if="alarmDenied" class="denied">当前角色无告警数据权限</div>
          <ChartCard v-else type="hbar" :data="typeDistribution" :height="128" color="#2f9de0" unit=" 条" />
        </ScreenPanel>
      </aside>
    </main>

    <!-- ============ 底部 ============ -->
    <footer class="screen-foot">
      <div class="foot-quick">
        <button v-for="q in quickLinks" :key="q.label" class="quick-btn" @click="go(q.path)">
          <el-icon><component :is="q.icon" /></el-icon><span>{{ q.label }}</span>
        </button>
      </div>

      <div class="thumb-wrap">
        <button class="thumb-nav" @click="shiftThumbs(-1)"><el-icon><ArrowLeft /></el-icon></button>
        <div class="thumb-list">
          <button v-for="(s, i) in visibleShots" :key="s.key + '-' + (thumbOffset + i)" class="thumb"
                  :class="{ active: activeShotIndex === thumbOffset + i, alarm: s.alarm }"
                  :title="s.label + ' · 点击切换三维视角'" @click="selectShot(s, thumbOffset + i)">
            <img v-if="s.url" class="thumb-img" :src="s.url" :alt="s.label" />
            <span v-else class="thumb-art" :style="{ '--h': (26 + (i % 3) * 9) + 'px' }"></span>
            <span class="thumb-name">{{ s.label }}</span>
            <span v-if="s.alarm" class="thumb-badge">!</span>
            <span v-if="!s.url" class="thumb-pending">待渲染</span>
          </button>
        </div>
        <button class="thumb-nav" @click="shiftThumbs(1)"><el-icon><ArrowRight /></el-icon></button>
      </div>

      <div class="foot-nodes">
        <button v-for="n in nodeLinks" :key="n.label" class="node-btn" @click="go(n.path)">
          <span class="node-circle"><el-icon><component :is="n.icon" /></el-icon></span>
          <span class="node-label">{{ n.label }}</span>
        </button>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Monitor, Back, Cpu, Connection, Warning, WarningFilled, DataAnalysis, Tickets,
  Bell, OfficeBuilding, Tools, Aim, Refresh, Grid, ArrowLeft, ArrowRight,
  Setting, Notification, Odometer, Platform, Box,
  Camera, Picture, Star, Lock, User
} from '@element-plus/icons-vue'
import ScreenPanel from '@/components/screen/ScreenPanel.vue'
import ChartCard from '@/components/screen/ChartCard.vue'
import ParkScene3D from '@/components/screen/ParkScene3D.vue'
import { fetchScreenData } from '@/api/screen'

const router = useRouter()
const data = ref(null)
const clock = ref('')
const sceneRef = ref(null)
const activeModule = ref('all')
const activeBuildingId = ref(null)
const selectedBuilding = ref(null)
const thumbOffset = ref(0)
const sceneNote = ref('')
const snapshots = ref([])       // 由 ParkScene3D 实时渲染导出的三维视角图
const activeShotIndex = ref(-1)
const landmarkOn = ref(false)   // GLB 真实模型地标开关
let timer = null
let refreshTimer = null

/* ---------- 数据派生（全部来自真实接口） ---------- */
const deviceDenied = computed(() => !data.value?.device)
const alarmDenied = computed(() => !data.value?.alarm)
const onlineRate = computed(() => Number(data.value?.device?.onlineRate ?? 0))

const deviceRing = computed(() => {
  const d = data.value?.device
  if (!d) return []
  return [
    { name: '在线', value: d.online }, { name: '离线', value: d.offline },
    { name: '故障', value: d.fault }, { name: '维修', value: d.maintenance }
  ]
})
const deviceMinis = computed(() => {
  const d = data.value?.device || {}
  return [
    { label: '设备总数', value: d.total ?? '—', color: '#8ee7ff' },
    { label: '在线', value: d.online ?? '—', color: '#22d3c5' },
    { label: '离线', value: d.offline ?? '—', color: '#f7a13b' },
    { label: '故障', value: d.fault ?? '—', color: '#f05a5a' }
  ]
})
const typeRows = computed(() => {
  const rows = (data.value?.device?.typeStats || []).slice(0, 5).map((r) => ({
    name: r.name || r.label || '未分类', value: Number(r.value ?? r.count ?? 0)
  }))
  const max = Math.max(1, ...rows.map((r) => r.value))
  return rows.map((r) => ({ ...r, percent: Math.round(r.value / max * 100) }))
})
const typeIcons = [Cpu, Connection, Grid, Odometer, Platform]

const trendData = computed(() => (data.value?.alarm?.hourlyTrend || []).map((r) => ({ name: r.name, value: r.value })))
const levelData = computed(() => (data.value?.alarm?.levelDistribution || []).map((r) => ({ name: r.name, value: r.value })))
const buildingRankData = computed(() => (data.value?.alarm?.buildingRank || []).slice(0, 6).map((r) => ({ name: r.name, value: r.value })))
const typeDistribution = computed(() => (data.value?.alarm?.typeDistribution || []).slice(0, 6).map((r) => ({ name: r.name, value: r.value })))
const orderTrend = computed(() => {
  const o = data.value?.order
  if (!o) return []
  return [
    { name: '待审核', value: o.pendingAudit }, { name: '待派单', value: o.pendingDispatch },
    { name: '待接单', value: o.pendingAccept }, { name: '处理中', value: o.processing },
    { name: '待验收', value: o.pendingVerify }, { name: '已完成', value: o.completed }
  ]
})
const recent = computed(() => (data.value?.recentAlarms || []).slice(0, 5))
const sceneBuildings = computed(() => (data.value?.buildings || []).map((b) => ({ id: b.id, name: b.label || b.name })).slice(0, 9))

const alarmBuilding = computed(() => {
  const rank = data.value?.alarm?.buildingRank || []
  return rank.length ? rank[0] : null
})
const alarmBuildingId = computed(() => {
  const name = alarmBuilding.value?.name
  const hit = (data.value?.buildings || []).find((b) => (b.label || b.name) === name)
  return hit?.id ?? null
})
// 底部缩略图：优先用 Three.js 真实渲染的 8 组视角；WebGL 不可用时降级为纯视觉占位
const visibleShots = computed(() => {
  if (snapshots.value.length) return snapshots.value.slice(thumbOffset.value, thumbOffset.value + 6)
  return Array.from({ length: 6 }, (_, i) => ({ key: 'pending-' + i, label: '三维视角 ' + (i + 1), alarm: i === 2, url: '' }))
})

const resourceTiles = computed(() => {
  const d = data.value
  return [
    { label: '设备', value: d?.device?.total ?? '—', icon: Cpu, path: '/device/list' },
    { label: '告警', value: d?.alarm?.total ?? '—', icon: Warning, path: '/alarm/list' },
    { label: '未确认', value: d?.alarm?.unconfirmed ?? '—', icon: Bell, path: '/alarm/list' },
    { label: '工单', value: d?.order?.total ?? '—', icon: Tickets, path: '/order/list' },
    { label: '楼宇', value: d?.buildings?.length ?? '—', icon: OfficeBuilding, path: '/park/resource' },
    { label: '未读消息', value: d?.unread ?? '—', icon: Notification, path: '/notification/center' }
  ]
})

const modules = computed(() => {
  const d = data.value
  const types = (d?.device?.typeStats || []).slice(0, 6)
  const a = d?.alarm || {}
  const o = d?.order || {}
  const base = [
    { key: 'all', label: '总览', icon: Grid, value: d?.device?.total ?? 0, max: d?.device?.total || 1 },
    { key: 'alarm', label: '告警', icon: WarningFilled, value: a.total ?? 0, max: Math.max(1, a.total || 0) },
    { key: 'order', label: '工单', icon: Tickets, value: o.total ?? 0, max: Math.max(1, o.total || 0) },
    { key: 'device', label: '设备', icon: Cpu, value: d?.device?.online ?? 0, max: Math.max(1, d?.device?.total || 0) },
    { key: 'building', label: '楼宇', icon: OfficeBuilding, value: d?.buildings?.length ?? 0, max: Math.max(1, d?.buildings?.length || 0) },
    { key: 'network', label: '网络', icon: Connection, value: d?.device?.onlineRate ?? 0, max: 100 },
    { key: 'inspect', label: '巡检', icon: Tools, value: o.todayCount ?? 0, max: Math.max(1, o.total || 0) },
    { key: 'energy', label: '能效', icon: DataAnalysis, value: types.length, max: Math.max(1, types.length) }
  ]
  return base.map((m) => ({ ...m, percent: Math.min(100, Math.round(m.value / m.max * 100)), valueText: m.value === 0 ? '—' : String(m.value) }))
})

const quickLinks = [
  { label: '设备管理', icon: Cpu, path: '/device/list' },
  { label: '告警中心', icon: Warning, path: '/alarm/list' },
  { label: '工单中心', icon: Tickets, path: '/order/list' },
  { label: '园区资源', icon: OfficeBuilding, path: '/park/resource' },
  { label: '消息中心', icon: Bell, path: '/notification/center' },
  { label: '告警规则', icon: Setting, path: '/alarm/rules' }
]
const nodeLinks = [
  { label: '设备台账', icon: Cpu, path: '/device/list' },
  { label: '实时告警', icon: WarningFilled, path: '/alarm/list' },
  { label: '工单流转', icon: Tickets, path: '/order/list' },
  { label: '楼宇资源', icon: OfficeBuilding, path: '/park/resource' },
  { label: '通知消息', icon: Bell, path: '/notification/center' },
  { label: '规则配置', icon: Setting, path: '/alarm/rules' }
]

/* ---------- 交互 ---------- */
function go(path) { if (path) router.push(path).catch(() => {}) }
function levelColor(level) { return ({ 1: '#f05a5a', 2: '#f7a13b', 3: '#2f9de0', 4: '#7c7bff' })[level] || '#2f9de0' }
function shortTime(v) { return v ? String(v).replace('T', ' ').slice(5, 16) : '—' }
function alarmCountOf(b) {
  const hit = (data.value?.alarm?.buildingRank || []).find((r) => r.name === b.name)
  return hit ? Number(hit.value) || 0 : 0
}
function onSnapshots(list) {
  if (!Array.isArray(list)) return
  snapshots.value = list
  if (activeShotIndex.value < 0) activeShotIndex.value = 0
}
function selectShot(s, index) {
  activeShotIndex.value = index
  sceneRef.value?.setView(index)
  if (s.alarm && alarmBuilding.value) {
    selectedBuilding.value = {
      id: alarmBuildingId.value, name: alarmBuilding.value.name,
      devices: (data.value?.devices || []).filter((d) => String(d.buildingId) === String(alarmBuildingId.value)).length,
      alarms: Number(alarmBuilding.value.value) || 0
    }
  } else {
    selectedBuilding.value = null
  }
}
function shiftThumbs(dir) {
  const max = Math.max(0, (snapshots.value.length || 6) - 6)
  thumbOffset.value = Math.min(max, Math.max(0, thumbOffset.value + dir * 1))
}
function resetScene() {
  activeShotIndex.value = 0
  thumbOffset.value = 0
  selectedBuilding.value = null
  sceneRef.value?.resetView()
}
function onSelectBuilding(b) {
  if (!b.real) {
    selectedBuilding.value = null
    sceneNote.value = '空间示意体块：未建档，无业务数据'
    return
  }
  selectedBuilding.value = b
  activeBuildingId.value = b.id
}
function onSceneFallback(info) {
  if (info?.webgl === false) sceneNote.value = info.reason
  else if (info?.model === true) sceneNote.value = ''        // 加载成功，清除"加载中"提示
  else if (info?.model === false && info?.reason) sceneNote.value = info.reason
}

async function load() {
  try { data.value = await fetchScreenData() } catch (e) { /* 保留上一次数据 */ }
}
function tick() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  clock.value = `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
onMounted(() => {
  tick(); timer = setInterval(tick, 1000)
  load(); refreshTimer = setInterval(load, 30000)
})
onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.screen-root {
  width: 100vw; height: 100vh; overflow: hidden; position: relative;
  background: radial-gradient(ellipse at 50% 8%, #0d2a4c 0%, #071a30 48%, #030d1b 100%);
  color: #cfe4fa; display: flex; flex-direction: column;
  font-family: 'Manrope', 'Microsoft YaHei', sans-serif;
}
.bg-grid { position: absolute; inset: 0; pointer-events: none; opacity: 0.5;
  background-image: linear-gradient(rgba(46,116,200,0.055) 1px, transparent 1px), linear-gradient(90deg, rgba(46,116,200,0.055) 1px, transparent 1px);
  background-size: 38px 38px; }
.bg-glow { position: absolute; left: 50%; top: -120px; width: 700px; height: 220px; transform: translateX(-50%);
  background: radial-gradient(ellipse, rgba(47,157,224,0.22), transparent 70%); pointer-events: none; }

.screen-head { position: relative; z-index: 2; height: 44px; flex: none; display: grid; grid-template-columns: 1fr auto 1fr; align-items: center;
  padding: 0 16px; border-bottom: 1px solid rgba(66,139,224,0.18);
  background: linear-gradient(180deg, rgba(9,28,52,0.92), rgba(7,22,40,0.4)); }
.head-left, .head-right { display: flex; align-items: center; gap: 10px; }
.head-right { justify-content: flex-end; }
.head-squares { display: flex; gap: 3px; }
.head-squares i { width: 13px; height: 9px; border-radius: 1px; background: rgba(120,160,205,0.28); }
.head-icons { display: flex; gap: 9px; color: #8fb1d3; font-size: 13px; }
.head-clock { font-size: 11px; color: #7fa3cc; font-variant-numeric: tabular-nums; margin-left: 6px; }
.head-center { position: relative; width: 320px; height: 24px; display: grid; place-items: center; }
.hc-line { width: 190px; height: 2px; border-radius: 2px;
  background: linear-gradient(90deg, transparent, #2f9de0 30%, #7fe0ff 50%, #2f9de0 70%, transparent);
  box-shadow: 0 0 14px rgba(79,208,255,0.7); }
.hc-glow { position: absolute; width: 320px; height: 40px;
  background: radial-gradient(ellipse, rgba(47,157,224,0.32), transparent 70%); }
.head-bell { width: 24px; height: 24px; display: grid; place-items: center; border-radius: 50%;
  color: #ff9a4d; background: rgba(255,138,61,0.14); font-size: 14px; }
.hd-ico { color: #9fc0e0; font-size: 14px; }
.live-badge { display: inline-flex; align-items: center; gap: 5px; font-size: 10px; color: #8ee7c8; }
.live-badge i { width: 6px; height: 6px; border-radius: 50%; background: #22d3a5; box-shadow: 0 0 8px #22d3a5; }
.mock-badge { font-size: 9.5px; color: #ffc477; border: 1px solid rgba(255,170,80,0.4); border-radius: 3px; padding: 1px 5px; }
.icon-btn { width: 26px; height: 26px; border: 1px solid rgba(79,162,240,0.35); border-radius: 5px; background: rgba(20,55,95,0.5);
  color: #a9cdec; cursor: pointer; display: grid; place-items: center; transition: all 0.3s cubic-bezier(0.22,1,0.36,1); }
.icon-btn:hover { background: rgba(47,157,224,0.25); color: #fff; transform: translateY(-1px); }

.stage-modules { flex: none; display: flex; gap: 6px; padding: 8px 8px 4px; justify-content: center; }
.sm-btn { flex: 1; max-width: 76px; height: 30px; display: flex; align-items: center; justify-content: center; gap: 6px;
  background: rgba(10,30,54,0.78); border: 1px solid rgba(66,139,224,0.26); border-radius: 5px;
  color: #9fc0e0; cursor: pointer; transition: all 0.3s cubic-bezier(0.22,1,0.36,1); }
.sm-btn:hover { border-color: rgba(79,208,255,0.6); transform: translateY(-2px); }
.sm-btn.active { border-color: #4fd0ff; background: rgba(30,111,255,0.28); color: #eaf6ff; box-shadow: 0 0 14px rgba(47,157,224,0.24); }
.sm-btn .el-icon { font-size: 14px; }
.sm-dash { width: 12px; height: 2px; border-radius: 2px; background: rgba(140,180,220,0.42); }
.sm-val { font-size: 9.5px; color: #cfeeff; font-variant-numeric: tabular-nums; }

.screen-main { position: relative; z-index: 2; flex: 1; min-height: 0; display: grid; grid-template-columns: 286px minmax(0,1fr) 286px; gap: 10px; padding: 4px 14px 8px; }
.side-col { display: flex; flex-direction: column; gap: 10px; min-height: 0; }
.side-col :deep(.screen-panel) { flex: 0 0 auto; }
.side-col :deep(.screen-panel.flex-1) { flex: 1 1 0; min-height: 0; display: flex; flex-direction: column; }
.side-col :deep(.screen-panel.flex-1 .panel-body) { flex: 1; min-height: 0; }
.denied { font-size: 11px; color: #7fa3cc; text-align: center; padding: 24px 6px; }
.health-top { height: 94px; }
.mini-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 5px; margin-top: 6px; }
.mini-item { display: flex; flex-direction: column; align-items: center; gap: 2px; background: rgba(20,55,95,0.35); border: 1px solid rgba(66,139,224,0.15); border-radius: 4px; padding: 4px 2px; }
.mi-label { font-size: 9.5px; color: #7fa3cc; }
.mi-value { font-size: 14px; font-weight: 600; font-variant-numeric: tabular-nums; }
.res-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; }
.res-tile { display: flex; flex-direction: column; align-items: center; gap: 2px; padding: 7px 2px; border: 1px solid rgba(66,139,224,0.16);
  border-radius: 5px; background: rgba(20,55,95,0.3); cursor: pointer; transition: all 0.3s cubic-bezier(0.22,1,0.36,1); }
.res-tile:hover { background: rgba(47,157,224,0.2); transform: translateY(-2px); }
.rt-icon { font-size: 15px; color: #4fd0ff; }
.rt-value { font-size: 15px; font-weight: 600; color: #e6f4ff; }
.rt-label { font-size: 9.5px; color: #7fa3cc; }
.alarm-list { display: flex; flex-direction: column; gap: 5px; overflow: auto; max-height: 100%; }
.alarm-row { display: flex; align-items: center; gap: 7px; font-size: 10.5px; padding: 4px 5px; border-radius: 3px; cursor: pointer; }
.alarm-row:hover { background: rgba(47,157,224,0.14); }
.al-dot { width: 6px; height: 6px; border-radius: 50%; flex: none; }
.al-title { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #b9d6f2; }
.al-time { color: #5f88b3; font-size: 9.5px; font-variant-numeric: tabular-nums; }
.meter-list { display: flex; flex-direction: column; gap: 7px; }
.meter-row { display: flex; align-items: center; gap: 6px; font-size: 10.5px; }
.mr-icon { font-size: 13px; color: #4fd0ff; flex: none; }
.mr-name { width: 62px; color: #9fc0e0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mr-track { flex: 1; height: 5px; background: rgba(80,130,180,0.2); border-radius: 3px; overflow: hidden; }
.mr-track i { display: block; height: 100%; background: linear-gradient(90deg, #1e6fff, #22d3c5); border-radius: 3px; }
.mr-value { width: 24px; text-align: right; color: #e6f4ff; font-variant-numeric: tabular-nums; }
.dual-head { display: flex; justify-content: space-around; font-size: 10px; color: #7fa3cc; margin-bottom: 2px; }
.dual-charts { display: grid; grid-template-columns: 1fr 1fr; gap: 4px; }

.center-stage { display: flex; flex-direction: column; min-width: 0; min-height: 0;
  border-radius: 7px; overflow: hidden; }
.stage-canvas { position: relative; flex: 1; min-height: 0; }
.stage-tools { position: absolute; right: 12px; top: 10px; z-index: 5; display: flex; align-items: center; gap: 6px; }
.st-count { font-size: 10px; color: #7fa3cc; background: rgba(6,20,38,0.6); padding: 3px 8px; border-radius: 4px; }
.tool-btn { display: inline-flex; align-items: center; gap: 4px; font-size: 10px; color: #9fc0e0; cursor: pointer;
  background: rgba(10,30,54,0.7); border: 1px solid rgba(66,139,224,0.28); border-radius: 4px; padding: 3px 8px;
  transition: all 0.3s cubic-bezier(0.22,1,0.36,1); }
.tool-btn:hover { color: #fff; border-color: #4fd0ff; }
.tool-btn.on { color: #7fe9db; border-color: rgba(54,214,200,0.75); background: rgba(20,80,74,0.5); box-shadow: 0 0 10px rgba(54,214,200,0.25); }
.alarm-float { position: absolute; right: 14px; top: 14px; z-index: 5; display: flex; gap: 10px; align-items: center;
  padding: 9px 12px; background: rgba(48,22,12,0.86); border: 1px solid rgba(255,138,61,0.55); border-radius: 5px;
  box-shadow: 0 0 22px rgba(255,122,47,0.18); }
.af-icon { font-size: 22px; color: #ff9a4d; }
.af-title { font-size: 10px; color: #ffc08a; }
.af-name { font-size: 13px; font-weight: 600; color: #ffe3c8; margin: 2px 0; }
.af-meta { font-size: 10px; color: #e0a878; }
.selected-float { position: absolute; left: 14px; top: 14px; z-index: 5; min-width: 150px; padding: 9px 12px;
  background: rgba(6,24,44,0.9); border: 1px solid rgba(79,208,255,0.5); border-radius: 5px; }
.sf-title { font-size: 12px; font-weight: 600; color: #e6f4ff; margin-bottom: 5px; }
.sf-row { font-size: 10.5px; color: #9fc0e0; line-height: 1.7; }
.sf-row b { color: #4fd0ff; }
.sf-close { position: absolute; right: 5px; top: 3px; background: none; border: none; color: #7fa3cc; cursor: pointer; font-size: 15px; }
.scene-empty { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 8px;
  color: #8fb1d3; font-size: 13px; background: repeating-linear-gradient(45deg, rgba(15,40,70,0.25) 0 12px, rgba(8,26,46,0.25) 12px 24px); }
.scene-empty .el-icon { font-size: 34px; color: #3f7fbd; }
.scene-empty span { font-size: 10.5px; color: #5f88b3; }
.scene-empty { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 8px;
  color: #8fb1d3; font-size: 13px; background: repeating-linear-gradient(45deg, rgba(15,40,70,0.25) 0 12px, rgba(8,26,46,0.25) 12px 24px); }
.scene-empty .el-icon { font-size: 34px; color: #3f7fbd; }
.scene-empty span { font-size: 10.5px; color: #5f88b3; }
.scene-note { position: absolute; bottom: 46px; left: 14px; z-index: 5; font-size: 10px; color: #e0b273;
  background: rgba(6,20,38,0.75); border: 1px solid rgba(224,178,115,0.3); border-radius: 4px; padding: 4px 8px; }

.screen-foot { position: relative; z-index: 2; flex: none; height: 104px; display: grid; grid-template-columns: 168px minmax(0,1fr) 390px;
  gap: 10px; padding: 6px 14px 10px; border-top: 1px solid rgba(66,139,224,0.22); background: rgba(6,20,38,0.62); }
.foot-quick { display: grid; grid-template-columns: repeat(3, 1fr); grid-template-rows: repeat(2, 1fr); gap: 5px; }
.quick-btn { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; font-size: 9.5px; color: #9fc0e0;
  background: rgba(20,55,95,0.34); border: 1px solid rgba(66,139,224,0.18); border-radius: 4px; cursor: pointer;
  transition: all 0.3s cubic-bezier(0.22,1,0.36,1); }
.quick-btn:hover { color: #fff; border-color: #4fd0ff; transform: translateY(-2px); }
.quick-btn .el-icon { font-size: 14px; color: #4fd0ff; }
.thumb-wrap { display: flex; align-items: center; gap: 6px; min-width: 0; }
.thumb-nav { flex: none; width: 22px; height: 56px; border: 1px solid rgba(66,139,224,0.25); border-radius: 4px;
  background: rgba(20,55,95,0.4); color: #9fc0e0; cursor: pointer; }
.thumb-nav:hover { color: #fff; border-color: #4fd0ff; }
.thumb-list { flex: 1; min-width: 0; display: flex; gap: 7px; justify-content: center; overflow: hidden; }
.thumb { position: relative; flex: 1; max-width: 108px; height: 82px; padding: 0; display: flex; flex-direction: column; align-items: center; justify-content: flex-end;
  background: linear-gradient(180deg, #122d4c, #07192e); border: 1px solid rgba(66,139,224,0.28); border-radius: 4px; cursor: pointer;
  overflow: hidden; transition: all 0.3s cubic-bezier(0.22,1,0.36,1); }
.thumb:hover { transform: translateY(-3px); border-color: #4fd0ff; }
.thumb.active { border-color: #4fd0ff; box-shadow: 0 0 14px rgba(79,208,255,0.35); }
.thumb.alarm { border-color: rgba(255,138,61,0.8); background: linear-gradient(180deg, #3a2417, #1a1109); }
.thumb-img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; opacity: 0.95; }
.thumb-pending { position: absolute; top: 6px; left: 6px; font-size: 9px; color: #7fa3cc; }
.data-note { position: absolute; left: 50%; top: 14px; transform: translateX(-50%); z-index: 5;
  font-size: 10.5px; color: #e0b273; background: rgba(6,20,38,0.8);
  border: 1px solid rgba(224,178,115,0.35); border-radius: 4px; padding: 4px 10px; }
.thumb-art { position: absolute; bottom: 18px; width: 46px; height: var(--h);
  background: repeating-linear-gradient(180deg, rgba(120,200,255,0.5) 0 2px, transparent 2px 6px), linear-gradient(180deg, #27548a, #0e2b4a);
  border: 1px solid rgba(120,200,255,0.55); border-radius: 2px 2px 0 0; }
.thumb.alarm .thumb-art { background: repeating-linear-gradient(180deg, rgba(255,180,110,0.55) 0 2px, transparent 2px 6px), linear-gradient(180deg, #9b5326, #3a1c0c); border-color: #ff9a4d; }
.thumb-name { position: relative; z-index: 1; width: 100%; font-size: 9px; color: #cfe4fa; text-align: center; padding: 2px 0 4px;
  background: linear-gradient(180deg, transparent, rgba(4,14,28,0.95) 45%); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.thumb-badge { position: absolute; right: 3px; top: 3px; min-width: 15px; height: 15px; line-height: 15px; text-align: center;
  font-size: 9px; color: #fff; background: #f05a5a; border-radius: 8px; }
.foot-nodes { position: relative; display: grid; grid-template-columns: repeat(6, 1fr); align-items: center; gap: 2px;
  border: 1px dashed rgba(79,162,240,0.3); border-radius: 6px; padding: 6px 4px; }
.foot-nodes::before { content: ''; position: absolute; left: 8%; right: 8%; top: 25px; z-index: 0;
  border-top: 1px dashed rgba(79,162,240,0.42); }
.foot-nodes .node-btn { position: relative; z-index: 1; }
.node-btn { display: flex; flex-direction: column; align-items: center; gap: 5px; background: none; border: none; cursor: pointer;
  color: #9fc0e0; font-size: 9.5px; transition: transform 0.3s cubic-bezier(0.22,1,0.36,1); }
.node-btn:hover { transform: translateY(-3px); color: #fff; }
.node-circle { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 50%;
  border: 1px solid rgba(79,208,255,0.45); background: rgba(30,111,255,0.14); color: #4fd0ff; font-size: 15px;
  box-shadow: 0 0 0 4px rgba(47,157,224,0.06); }
.node-btn::after { content: ''; width: 5px; height: 5px; border-radius: 50%; background: #22d3a5; margin-top: -2px; }
</style>
