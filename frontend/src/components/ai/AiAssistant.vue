<template>
  <div class="ai-assistant">
    <!-- 悬浮入口 -->
    <button v-show="!open" class="ai-fab" title="园区智能助手" @click="openPanel">
      <el-icon><Service /></el-icon>
      <span class="fab-dot"></span>
    </button>

    <!-- 对话面板 -->
    <section v-show="open" class="ai-panel">
      <header class="ai-head">
        <div class="ai-brand">
          <span class="ai-logo"><el-icon><MagicStick /></el-icon></span>
          <div class="ai-brand-text">
            <div class="ai-title">园区智能助手</div>
            <div class="ai-sub">{{ channelLabel }} · 仅依据你权限内数据回答</div>
          </div>
        </div>
        <div class="ai-head-actions">
          <button class="ai-icon-btn" title="清空对话" @click="clearAll"><el-icon><Delete /></el-icon></button>
          <button class="ai-icon-btn" title="收起" @click="open = false"><el-icon><Close /></el-icon></button>
        </div>
      </header>

      <div ref="box" class="ai-body">
        <div v-for="(m, i) in messages" :key="i" class="ai-row" :class="m.role">
          <span v-if="m.role === 'assistant'" class="ai-avatar"><el-icon><MagicStick /></el-icon></span>
          <div class="ai-bubble">
            <div v-if="m.reasoning" class="ai-reasoning">
              <el-button link size="small" @click="m.reasoningOpen = !m.reasoningOpen">
                {{ m.reasoningOpen ? '收起思考' : '查看思考' }}
              </el-button>
              <pre v-if="m.reasoningOpen">{{ m.reasoning }}</pre>
            </div>
            <div class="ai-text">
              <span v-if="m.loading" class="ai-dots"><i></i><i></i><i></i></span>
              <template v-else>{{ m.content }}<span v-if="m.streaming" class="ai-caret">▍</span></template>
            </div>
            <div v-if="m.meta && m.meta.sources && m.meta.sources.length" class="ai-sources">
              <span class="src-label">数据来源</span>
              <span v-for="s in m.meta.sources" :key="s" class="src-tag">{{ s }}</span>
            </div>
            <el-button v-if="m.retryable" link size="small" type="danger" @click="retryLast">重试</el-button>
          </div>
        </div>
      </div>

      <div class="ai-quick">
        <button v-for="q in quickAsks" :key="q" class="quick-chip" @click="ask(q)">{{ q }}</button>
      </div>

      <div class="ai-input">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="问我设备、告警、工单情况，或操作流程…"
          @keydown.enter.exact.prevent="submit"
        />
        <button v-if="loading" class="send-btn stop" title="停止" @click="stop"><el-icon><VideoPause /></el-icon></button>
        <button v-else class="send-btn" :disabled="!input.trim()" title="发送" @click="submit"><el-icon><Promotion /></el-icon></button>
      </div>
      <div class="ai-foot">AI 生成内容仅供辅助，业务数据以系统页面为准</div>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getAiOptions } from '@/api/ai'
import { useAiStream } from '@/composables/useAiStream'

const userStore = useUserStore()
const route = useRoute()

const open = ref(false)
const input = ref('')
const box = ref(null)
const messages = ref([])
const history = ref([])
const channel = ref('AI 助手')

const channelLabel = computed(() => channel.value || 'AI 助手')

const { loading, send, stop } = useAiStream(messages, history, {
  getToken: () => userStore.token,
  getPage: () => route.path,
  onScroll: () => nextTick(() => { if (box.value) box.value.scrollTop = box.value.scrollHeight })
})

/** 角色化的快捷提问，对应各角色最常问的内容 */
const quickAsks = computed(() => {
  if (userStore.isAdmin) {
    return ['设备在线率多少？', '最近有哪些告警？', '工单完成情况如何？', '告警规则有哪些？']
  }
  if (userStore.isManager) {
    return ['当前工单积压情况？', '今天新增多少告警？', '哪些楼宇告警最多？', '审核派单流程是什么？']
  }
  if (userStore.isEngineer) {
    return ['我有哪些待接单工单？', '最近有哪些告警？', '设备在线率多少？', '维修处理要注意什么？']
  }
  return ['我的工单处理到哪一步了？', '怎么提交报修？', '工单怎么验收和评价？', '最近有哪些告警？']
})

function welcomeText() {
  return `你好，${userStore.realName || '同事'}。我是园区运维 AI 助手，可以帮你查设备、告警、工单的实时情况，也可以解释报修、审核、派单、验收等流程。有什么想问的？`
}

function pushWelcome() {
  messages.value.push({ role: 'assistant', content: welcomeText() })
}

function openPanel() {
  open.value = true
  if (!messages.value.length) pushWelcome()
  nextTick(() => { if (box.value) box.value.scrollTop = box.value.scrollHeight })
}

function clearAll() {
  messages.value = []
  history.value = []
  pushWelcome()
}

async function submit() {
  const text = input.value
  if (!text.trim() || loading.value) return
  input.value = ''
  await send(text)
}

function ask(q) {
  if (loading.value) return
  send(q)
}

function retryLast() {
  const i = messages.value.findIndex((m) => m.retryable)
  if (i <= 0) return
  const userMsg = [...messages.value.slice(0, i)].reverse().find((m) => m.role === 'user')
  messages.value.splice(i, 1)
  if (userMsg) send(userMsg.content)
}

onMounted(async () => {
  try {
    const res = await getAiOptions()
    channel.value = res?.data?.channel || 'AI 助手'
  } catch (e) {
    channel.value = 'AI 助手'
  }
})
</script>

<style scoped>
.ai-assistant {
  position: fixed;
  right: 22px;
  bottom: 22px;
  z-index: 2000;
}

/* 悬浮按钮 */
.ai-fab {
  position: relative;
  width: 54px;
  height: 54px;
  border: none;
  border-radius: 50%;
  cursor: pointer;
  color: #fff;
  font-size: 23px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #1e6fff 0%, #0d4fd1 100%);
  box-shadow: 0 10px 24px rgba(30, 111, 255, 0.38);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.ai-fab:hover {
  transform: translateY(-2px) scale(1.03);
  box-shadow: 0 14px 28px rgba(30, 111, 255, 0.45);
}

.fab-dot {
  position: absolute;
  right: 4px;
  top: 4px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #12b76a;
  border: 2px solid #fff;
}

/* 面板 */
.ai-panel {
  width: 384px;
  height: min(620px, calc(100vh - 120px));
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: 14px;
  box-shadow: 0 18px 48px rgba(16, 38, 74, 0.24);
  overflow: hidden;
}

.ai-head {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 13px 14px;
  color: #fff;
  background: linear-gradient(120deg, #123a6b 0%, #1e6fff 100%);
}

.ai-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.ai-logo {
  width: 32px;
  height: 32px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.22);
  font-size: 17px;
}

.ai-brand-text {
  min-width: 0;
}

.ai-title {
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.3px;
}

.ai-sub {
  margin-top: 2px;
  font-size: 10.5px;
  color: rgba(226, 240, 255, 0.78);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ai-head-actions {
  display: flex;
  gap: 2px;
  flex: none;
}

.ai-icon-btn {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: rgba(235, 245, 255, 0.85);
  cursor: pointer;
  font-size: 14px;
  transition: background 0.15s;
}

.ai-icon-btn:hover {
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
}

/* 消息区 */
.ai-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px 12px 6px;
  background: #f6f9fe;
}

.ai-row {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.ai-row.user {
  justify-content: flex-end;
}

.ai-avatar {
  width: 26px;
  height: 26px;
  flex: none;
  margin-top: 2px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  color: #fff;
  font-size: 13px;
  background: linear-gradient(135deg, #1e6fff, #4a8dff);
}

.ai-bubble {
  max-width: 84%;
  padding: 9px 12px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid #e8eef8;
  box-shadow: 0 1px 2px rgba(16, 38, 74, 0.04);
}

.ai-row.user .ai-bubble {
  background: #e8f0ff;
  border-color: #d6e4ff;
}

.ai-text {
  font-size: 12.5px;
  line-height: 1.62;
  color: var(--park-text);
  white-space: pre-wrap;
  word-break: break-word;
}

.ai-caret {
  display: inline-block;
  margin-left: 1px;
  color: var(--park-primary);
  animation: ai-blink 1s steps(2) infinite;
}

@keyframes ai-blink {
  50% { opacity: 0; }
}

.ai-dots {
  display: inline-flex;
  gap: 4px;
  padding: 4px 0;
}

.ai-dots i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #9db6d6;
  animation: ai-bounce 1.2s infinite ease-in-out;
}

.ai-dots i:nth-child(2) { animation-delay: 0.15s; }
.ai-dots i:nth-child(3) { animation-delay: 0.3s; }

@keyframes ai-bounce {
  0%, 60%, 100% { transform: translateY(0); opacity: 0.5; }
  30% { transform: translateY(-4px); opacity: 1; }
}

.ai-reasoning pre {
  margin: 4px 0 6px;
  padding: 6px 8px;
  font-size: 11px;
  line-height: 1.5;
  color: #7b8aa0;
  background: #f6f8fb;
  border-radius: 6px;
  white-space: pre-wrap;
}

.ai-sources {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  margin-top: 7px;
}

.src-label {
  font-size: 10.5px;
  color: var(--park-text-placeholder);
}

.src-tag {
  font-size: 10.5px;
  color: var(--park-primary);
  background: rgba(30, 111, 255, 0.08);
  border-radius: 3px;
  padding: 1px 6px;
}

/* 快捷提问 */
.ai-quick {
  flex: none;
  display: flex;
  gap: 6px;
  padding: 8px 12px 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.ai-quick::-webkit-scrollbar {
  display: none;
}

.quick-chip {
  flex: none;
  padding: 5px 10px;
  border: 1px solid #dfe8f5;
  border-radius: 14px;
  background: #f8fbff;
  color: var(--park-text-secondary);
  font-size: 11.5px;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.15s;
}

.quick-chip:hover {
  color: var(--park-primary);
  border-color: #b9d3ff;
  background: #eef5ff;
}

/* 输入区 */
.ai-input {
  flex: none;
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 10px 12px 6px;
}

.ai-input :deep(.el-textarea__inner) {
  font-size: 12.5px;
  border-radius: 9px;
  padding: 8px 10px;
  box-shadow: 0 0 0 1px #e1e9f5 inset;
}

.ai-input :deep(.el-textarea__inner:focus) {
  box-shadow: 0 0 0 1px var(--park-primary) inset;
}

.send-btn {
  width: 38px;
  height: 38px;
  flex: none;
  display: grid;
  place-items: center;
  border: none;
  border-radius: 9px;
  color: #fff;
  font-size: 16px;
  cursor: pointer;
  background: linear-gradient(135deg, #1e6fff, #0d4fd1);
  box-shadow: 0 4px 10px rgba(30, 111, 255, 0.3);
  transition: filter 0.15s;
}

.send-btn:hover {
  filter: brightness(1.06);
}

.send-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  box-shadow: none;
}

.send-btn.stop {
  background: linear-gradient(135deg, #f79009, #f04438);
}

.ai-foot {
  flex: none;
  padding: 0 12px 10px;
  text-align: center;
  font-size: 10px;
  color: #a8b4c6;
}

@media (max-width: 520px) {
  .ai-assistant {
    right: 14px;
    bottom: 14px;
  }

  .ai-panel {
    width: calc(100vw - 28px);
    height: calc(100vh - 110px);
  }
}
</style>
