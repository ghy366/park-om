<template>
  <div class="login-page">
    <!-- 全屏 3D 品牌场景（数字孪生园区） -->
    <div class="scene-layer">
      <BrandScene v-if="!sceneFailed" @fallback="sceneFailed = true" />
      <!-- WebGL 不可用时的 CSS 降级背景 -->
      <div v-if="sceneFailed" class="scene-fallback">
        <div class="grid-bg"></div>
        <div class="glow glow-1"></div>
        <div class="glow glow-2"></div>
      </div>
      <div class="scene-vignette"></div>
    </div>

    <!-- 左侧品牌区 -->
    <div class="brand-side">
      <div class="brand-logo">
        <svg viewBox="0 0 48 48" width="46" height="46" fill="none">
          <path d="M24 4 42 14v20L24 44 6 34V14L24 4Z" stroke="#4a8dff" stroke-width="2" />
          <path d="M24 12 34 18v12l-10 6-10-6V18l10-6Z" fill="rgba(30,111,255,.18)" stroke="#6fa8ff" stroke-width="1.4" />
          <circle cx="24" cy="24" r="3.2" fill="#7fd4ff" />
          <circle cx="14" cy="18" r="2" fill="#1e6fff" />
          <circle cx="34" cy="18" r="2" fill="#1e6fff" />
          <circle cx="14" cy="30" r="2" fill="#1e6fff" />
          <circle cx="34" cy="30" r="2" fill="#1e6fff" />
        </svg>
      </div>

      <h1 class="brand-title">智慧园区<br />网络运维工单系统</h1>
      <p class="brand-sub">PARK NETWORK OPERATION &amp; MAINTENANCE PLATFORM</p>

      <div class="feature-list">
        <div class="feature-item">
          <span class="dot"></span>
          <div>
            <div class="f-title">全域设备监控</div>
            <div class="f-desc">交换机 / 路由器 / AP / 防火墙 统一纳管</div>
          </div>
        </div>
        <div class="feature-item">
          <span class="dot"></span>
          <div>
            <div class="f-title">工单全流程闭环</div>
            <div class="f-desc">报修 → 审核 → 派单 → 处理 → 验收 → 评价</div>
          </div>
        </div>
        <div class="feature-item">
          <span class="dot"></span>
          <div>
            <div class="f-title">实时告警联动</div>
            <div class="f-desc">设备异常自动告警，一键转工单处理</div>
          </div>
        </div>
      </div>

      <div class="status-bar">
        <span><i class="pulse"></i> 系统运行正常</span>
        <span class="ver">v1.0.0</span>
      </div>
    </div>

    <!-- 右侧登录卡片 -->
    <div class="form-side">
      <div class="form-card">
        <i class="corner tl"></i><i class="corner tr"></i><i class="corner bl"></i><i class="corner br"></i>

        <div class="form-head">
          <h2>账号登录</h2>
          <p>请使用园区统一身份账号登录运维平台</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>

          <div class="form-options">
            <el-checkbox v-model="remember">记住登录状态</el-checkbox>
            <span class="link-disabled">忘记密码请联系管理员</span>
          </div>

          <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
            {{ loading ? '登录中...' : '登 录' }}
          </el-button>
        </el-form>

        <div class="demo-accounts">
          <div class="demo-title">演示账号（密码均为 123456）</div>
          <div class="demo-grid">
            <div v-for="acc in demoAccounts" :key="acc.username" class="demo-item" @click="fillAccount(acc)">
              <span class="role-tag" :style="{ background: acc.color }">{{ acc.role }}</span>
              <span class="acc-name mono">{{ acc.username }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="copyright">© 2026 智慧园区网络运维中心 · 仅限授权人员使用</div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { firstMenuPath } from '@/router/dynamic'
import BrandScene from '@/components/brand/BrandScene.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const sceneFailed = ref(false)
const formRef = ref()
const loading = ref(false)
const remember = ref(true)

const form = reactive({
  username: '',
  password: ''
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于 6 位', trigger: 'blur' }
  ]
}

const demoAccounts = [
  { role: '管理员', username: 'admin', color: '#1e6fff' },
  { role: '园区管理', username: 'manager', color: '#17b6d6' },
  { role: '工程师', username: 'engineer', color: '#12b76a' },
  { role: '普通用户', username: 'user', color: '#f79009' }
]

onMounted(() => {
  const saved = localStorage.getItem('park_om_last_user')
  if (saved) {
    form.username = saved
  }
})

function fillAccount(acc) {
  form.username = acc.username
  form.password = '123456'
}

async function handleLogin() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const data = await userStore.login({
        username: form.username.trim(),
        password: form.password,
        rememberMe: remember.value
      })
      if (remember.value) {
        localStorage.setItem('park_om_last_user', form.username)
      } else {
        localStorage.removeItem('park_om_last_user')
      }
      ElMessage.success(`欢迎回来，${data.userInfo?.realName || data.userInfo?.username}`)
      const redirect = route.query.redirect || firstMenuPath(userStore.visibleMenus) || '/dashboard'
      router.push(redirect)
    } catch (e) {
      // 错误提示已由请求拦截器统一处理
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page {
  position: relative;
  height: 100vh;
  min-height: 620px;
  overflow: hidden;
  background: radial-gradient(ellipse at 24% 18%, #0e2547 0%, #081730 46%, #040c1a 100%);
  font-family: 'Manrope', 'Microsoft YaHei', sans-serif;
}

/* ---------- 场景层 ---------- */
.scene-layer { position: absolute; inset: 0; z-index: 0; }
.scene-fallback { position: absolute; inset: 0; }
.scene-vignette {
  position: absolute; inset: 0; pointer-events: none;
  background:
    radial-gradient(ellipse at 78% 50%, rgba(4, 10, 22, 0.42) 0%, transparent 52%),
    linear-gradient(180deg, rgba(3, 8, 18, 0.5) 0%, transparent 26%, transparent 72%, rgba(3, 8, 18, 0.62) 100%);
}
.scene-fallback .grid-bg {
  position: absolute; inset: 0;
  background-image: linear-gradient(rgba(74, 141, 255, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(74, 141, 255, 0.07) 1px, transparent 1px);
  background-size: 42px 42px;
  transform: perspective(600px) rotateX(38deg) translateY(-8%) scale(1.6);
  transform-origin: center 70%;
  opacity: 0.65;
}
.scene-fallback .glow { position: absolute; border-radius: 50%; filter: blur(70px); }
.scene-fallback .glow-1 { width: 480px; height: 480px; left: 6%; top: 12%; background: rgba(30, 111, 255, 0.2); }
.scene-fallback .glow-2 { width: 420px; height: 420px; right: 4%; bottom: 8%; background: rgba(23, 182, 214, 0.14); }

/* ---------- 左侧品牌 ---------- */
.brand-side {
  position: absolute;
  isolation: isolate;
  left: clamp(24px, 6vw, 96px);
  top: 50%;
  transform: translateY(-50%);
  z-index: 2;
  width: min(440px, 38vw);
}
.brand-side::before {
  content: '';
  position: absolute;
  inset: -48px -140px -48px -110px;
  z-index: -1;
  pointer-events: none;
  background: radial-gradient(118% 92% at 6% 46%,
    rgba(3, 9, 20, 0.9) 0%,
    rgba(3, 9, 20, 0.66) 44%,
    rgba(3, 9, 20, 0.24) 66%,
    rgba(3, 9, 20, 0) 82%);
  filter: blur(6px);
}

.brand-logo { margin-bottom: 18px; filter: drop-shadow(0 0 14px rgba(74, 141, 255, 0.55)); }
.brand-title {
  margin: 0 0 10px;
  font-size: clamp(26px, 2.6vw, 36px);
  font-weight: 800;
  line-height: 1.28;
  letter-spacing: 1px;
  background: linear-gradient(94deg, #f2f8ff 8%, #8fc4ff 46%, #37e0d2 96%);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  text-shadow: 0 0 32px rgba(47, 141, 255, 0.28);
}
.brand-sub {
  margin: 0 0 30px;
  font-size: 11px;
  letter-spacing: 2.6px;
  color: #5f7ea8;
}
.feature-list { display: flex; flex-direction: column; gap: 16px; margin-bottom: 30px; }
.feature-item { display: flex; align-items: flex-start; gap: 12px; }
.dot {
  flex: none;
  width: 8px; height: 8px; margin-top: 7px; border-radius: 50%;
  background: #17d3c4;
  box-shadow: 0 0 10px rgba(23, 211, 196, 0.8), 0 0 2px rgba(23, 211, 196, 1);
}
.f-title { font-size: 14.5px; font-weight: 600; color: #dbeafc; letter-spacing: 0.4px; }
.f-desc { font-size: 12px; color: #6c8bb0; margin-top: 3px; letter-spacing: 0.3px; }
.status-bar {
  display: inline-flex;
  align-items: center;
  gap: 18px;
  padding: 9px 16px;
  border-radius: 999px;
  background: rgba(10, 26, 50, 0.62);
  border: 1px solid rgba(84, 140, 220, 0.26);
  backdrop-filter: blur(8px);
  font-size: 12px;
  color: #7fb2d8;
}
.pulse {
  display: inline-block; width: 7px; height: 7px; border-radius: 50%;
  background: #2fd6a5; margin-right: 6px;
  box-shadow: 0 0 0 0 rgba(47, 214, 165, 0.6);
  animation: park-pulse 2s infinite;
}
@keyframes park-pulse {
  0% { box-shadow: 0 0 0 0 rgba(47, 214, 165, 0.55); }
  70% { box-shadow: 0 0 0 8px rgba(47, 214, 165, 0); }
  100% { box-shadow: 0 0 0 0 rgba(47, 214, 165, 0); }
}
.ver { color: #4c6a92; font-variant-numeric: tabular-nums; }

/* ---------- 右侧登录卡片 ---------- */
.form-side {
  position: absolute;
  right: clamp(24px, 7vw, 120px);
  top: 50%;
  transform: translateY(-50%);
  z-index: 2;
  width: min(420px, 88vw);
  display: flex;
  flex-direction: column;
  align-items: center;
}
.form-card {
  position: relative;
  width: 100%;
  padding: 34px 34px 26px;
  border-radius: 16px;
  background: linear-gradient(165deg, rgba(12, 28, 53, 0.93) 0%, rgba(5, 13, 26, 0.89) 100%);
  border: 1px solid rgba(96, 152, 255, 0.26);
  backdrop-filter: blur(26px) saturate(125%);
  -webkit-backdrop-filter: blur(26px) saturate(125%);
  box-shadow: 0 30px 72px rgba(1, 6, 16, 0.72), inset 0 1px 0 rgba(160, 200, 255, 0.1);
}
.form-card::before {
  content: '';
  position: absolute;
  left: 16%;
  right: 16%;
  top: -1px;
  height: 1px;
  pointer-events: none;
  background: linear-gradient(90deg, transparent, rgba(130, 205, 255, 0.9), transparent);
}

/* 科技感四角描边 */
.corner {
  position: absolute; width: 16px; height: 16px; pointer-events: none;
}
.corner.tl { left: -1px; top: -1px; border-left: 2px solid #4fa8ff; border-top: 2px solid #4fa8ff; border-top-left-radius: 14px; }
.corner.tr { right: -1px; top: -1px; border-right: 2px solid #4fa8ff; border-top: 2px solid #4fa8ff; border-top-right-radius: 14px; }
.corner.bl { left: -1px; bottom: -1px; border-left: 2px solid rgba(23, 211, 196, 0.8); border-bottom: 2px solid rgba(23, 211, 196, 0.8); border-bottom-left-radius: 14px; }
.corner.br { right: -1px; bottom: -1px; border-right: 2px solid rgba(23, 211, 196, 0.8); border-bottom: 2px solid rgba(23, 211, 196, 0.8); border-bottom-right-radius: 14px; }

.form-head { margin-bottom: 22px; }
.form-head h2 {
  margin: 0 0 6px;
  font-size: 21px; font-weight: 700; color: #ecf4ff; letter-spacing: 1px;
}
.form-head p { margin: 0; font-size: 12.5px; color: #6c8bb0; }

/* 暗色输入框 */
.form-card :deep(.el-input__wrapper) {
  background: rgba(9, 24, 46, 0.78);
  box-shadow: 0 0 0 1px rgba(92, 148, 230, 0.3) inset;
  border-radius: 8px;
  transition: box-shadow 0.2s, background 0.2s;
}
.form-card :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px rgba(120, 175, 255, 0.5) inset;
}
.form-card :deep(.el-input__wrapper.is-focus) {
  background: rgba(12, 30, 58, 0.9);
  box-shadow: 0 0 0 1px rgba(79, 168, 255, 0.8) inset, 0 0 14px rgba(47, 141, 255, 0.22);
}
.form-card :deep(.el-input__inner) {
  color: #e8f2ff;
  caret-color: #4fa8ff;
}
.form-card :deep(.el-input__inner::placeholder) { color: #56719a; }
.form-card :deep(.el-input__prefix), .form-card :deep(.el-input__suffix) { color: #5e7ea9; }

.form-options {
  display: flex; justify-content: space-between; align-items: center;
  margin: 2px 0 18px;
}
.form-card :deep(.el-checkbox__label) { color: #7d99bd; font-size: 12.5px; }
.form-card :deep(.el-checkbox__inner) {
  background: rgba(10, 26, 50, 0.7); border-color: rgba(92, 148, 230, 0.45);
}
.link-disabled { font-size: 12px; color: #56719a; }

.login-btn {
  position: relative;
  overflow: hidden;
  width: 100%;
  height: 44px;
  border: none;
  border-radius: 9px;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 6px;
  color: #fff;
  background: linear-gradient(93deg, #1e6fff 0%, #2f9de0 55%, #17d3c4 100%);
  box-shadow: 0 8px 22px rgba(30, 111, 255, 0.38);
  transition: transform 0.2s, box-shadow 0.2s, filter 0.2s;
}
.login-btn::after {
  content: '';
  position: absolute;
  top: 0;
  left: -60%;
  width: 38%;
  height: 100%;
  pointer-events: none;
  background: linear-gradient(100deg, transparent, rgba(255, 255, 255, 0.42), transparent);
  transform: skewX(-18deg);
  animation: btn-sheen 4.2s ease-in-out infinite;
}
@keyframes btn-sheen {
  0%, 58% { left: -60%; }
  100% { left: 132%; }
}

.login-btn:hover {
  transform: translateY(-1px);
  filter: brightness(1.08);
  box-shadow: 0 12px 28px rgba(30, 111, 255, 0.5);
}

.demo-accounts { margin-top: 22px; }
.demo-title { font-size: 11.5px; color: #56719a; margin-bottom: 9px; letter-spacing: 0.4px; }
.demo-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.demo-item {
  display: flex; align-items: center; gap: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  background: rgba(12, 28, 54, 0.6);
  border: 1px solid rgba(92, 148, 230, 0.2);
  cursor: pointer;
  transition: border-color 0.2s, background 0.2s, transform 0.2s;
}
.demo-item:hover {
  border-color: rgba(79, 168, 255, 0.55);
  background: rgba(18, 40, 76, 0.72);
  transform: translateY(-1px);
}
.role-tag {
  flex: none; font-size: 10.5px; color: #fff;
  padding: 2px 7px; border-radius: 4px; letter-spacing: 0.5px;
}
.acc-name { font-size: 12px; color: #a8c4e2; }
.mono { font-family: 'JetBrains Mono', Consolas, monospace; }

.copyright { margin-top: 18px; font-size: 11px; color: #55719a; letter-spacing: 0.4px; }

/* ---------- 响应式 ---------- */
@media (max-width: 1080px) {
  .brand-side { display: none; }
  .form-side { right: 50%; transform: translate(50%, -50%); }
}
@media (max-height: 700px) {
  .brand-side .feature-list, .brand-side .status-bar { display: none; }
}
@media (prefers-reduced-motion: reduce) {
  .pulse,
  .login-btn::after { animation: none; }
}
</style>
