<template>
  <div class="ai-page">
    <NavBar />

    <div class="ai-wrap">
      <!-- ===== 左侧：会话区 ===== -->
      <div class="ai-main">
        <div class="ai-header">
          <div class="ai-title">
            <span class="ai-badge">AI</span>
            <div>
              <h2>TIDE 穿搭助手</h2>
              <p>
                <span class="live-dot"></span>
                基于 DeepSeek · 只推荐平台上真实在售的单品
              </p>
            </div>
          </div>
          <button class="clear-btn" @click="clearHistory" v-if="messages.length > 0">
            清空对话
          </button>
        </div>

        <div class="ai-messages" ref="messagesRef">
          <div
            v-for="(msg, idx) in messages"
            :key="idx"
            class="ai-msg"
            :class="msg.role === 'user' ? 'user' : 'assistant'"
          >
            <div class="ai-avatar">{{ msg.role === 'user' ? '我' : 'AI' }}</div>
            <div class="ai-bubble">
              <div class="ai-text" v-html="formatContent(msg.content)"></div>
              <div class="ai-time">{{ formatTime(msg.createdAt) }}</div>
            </div>
          </div>

          <div v-if="loading" class="ai-msg assistant">
            <div class="ai-avatar">AI</div>
            <div class="ai-bubble typing"><span></span><span></span><span></span></div>
          </div>

          <!-- 欢迎页 + 快捷提问 -->
          <div v-if="messages.length === 0 && !loading" class="ai-welcome">
            <div class="welcome-mark">TIDE<sup>®</sup></div>
            <h3>你好，我是 TIDE 穿搭助手</h3>
            <p>
              告诉我你的<strong>风格</strong>、<strong>预算</strong>或<strong>场合</strong>，
              我从真实库存里帮你挑。
            </p>
            <div class="quick-questions">
              <button v-for="q in quickQuestions" :key="q" @click="sendQuick(q)">{{ q }}</button>
            </div>
          </div>
        </div>

        <div class="ai-input">
          <input
            v-model="inputText"
            @keyup.enter="sendMessage"
            placeholder="试试问：推荐国潮风格的衣服，预算500以内"
            class="input-box"
          />
          <button @click="sendMessage" :disabled="!inputText.trim() || loading" class="send-btn">
            {{ loading ? '思考中' : '发送' }}
          </button>
        </div>
      </div>

      <!-- ===== 右侧：AI 推荐的真实商品 ===== -->
      <aside class="ai-side">
        <div class="side-head">
          <span class="side-no">REC</span>
          <h3>AI 推荐单品</h3>
        </div>
        <p class="side-hint">
          根据你的问题从商品库实时召回，点击卡片直达详情。
        </p>

        <div v-if="!retrieved.length" class="side-empty">
          发送消息后，这里会显示 AI 为你召回的真实商品
        </div>

        <div v-else class="side-list">
          <div
            v-for="p in retrieved"
            :key="p.id"
            class="side-card"
            @click="$router.push(`/product/${p.id}`)"
          >
            <el-image :src="p.image" fit="cover" class="side-img">
              <template #error><div class="side-img-err">{{ p.styleTag }}</div></template>
            </el-image>
            <div class="side-info">
              <div class="side-name">{{ p.name }}</div>
              <div class="side-meta">
                <span class="side-style">{{ p.styleTag }}</span>
                <span class="side-price">¥{{ p.price }}</span>
              </div>
            </div>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { getAiHistory, sendAiChat, clearAiHistory, retrieveAiProducts } from '../api'

const router = useRouter()
const route = useRoute()
const user = JSON.parse(localStorage.getItem('user') || '{}')
const messages = ref([])
const retrieved = ref([])
const inputText = ref('')
const loading = ref(false)
const messagesRef = ref(null)

const quickQuestions = [
  '推荐国潮风格的衣服',
  '推荐街头风格的衣服',
  '推荐机能风格的衣服',
  '500以内的外套推荐',
  '推荐复古风的配饰'
]

async function loadHistory() {
  if (!user.id) { router.push('/login'); return }
  const res = await getAiHistory(user.id)
  messages.value = res.data || []
  await nextTick()
  scrollToBottom()
}

async function sendMessage() {
  if (!inputText.value.trim() || loading.value) return
  const content = inputText.value.trim()
  inputText.value = ''
  loading.value = true

  // 乐观渲染用户消息，避免等待接口造成"卡住"的观感
  messages.value.push({ role: 'user', content, createdAt: new Date().toISOString() })
  await nextTick()
  scrollToBottom()

  try {
    // 并行：拉取真实商品召回 + 等待大模型回复
    const [retrieveRes] = await Promise.all([
      retrieveAiProducts(content).catch(() => ({ data: [] })),
      sendAiChat({ userId: user.id, message: content })
    ])
    retrieved.value = retrieveRes.data || []
    await loadHistory()
  } catch (e) {
    console.error(e)
    messages.value.push({
      role: 'assistant',
      content: '抱歉，AI 助手暂时开小差了，请稍后再试～',
      createdAt: new Date().toISOString()
    })
  } finally {
    loading.value = false
    await nextTick()
    scrollToBottom()
  }
}

function sendQuick(q) {
  inputText.value = q
  sendMessage()
}

async function clearHistory() {
  await clearAiHistory(user.id)
  messages.value = []
  retrieved.value = []
}

/**
 * 渲染格式化：把 markdown 粗体、换行、列表转成 HTML。
 * 注意：内容来自大模型，此处先做转义再插入标签，防止 XSS。
 */
function formatContent(text) {
  if (!text) return ''
  const esc = text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
  return esc
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\n/g, '<br>')
    .replace(/(^|<br>)\s*[-·]\s*/g, '$1<span class="bullet">▸</span> ')
}

function formatTime(t) {
  if (!t) return ''
  const d = new Date(t)
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

function scrollToBottom() {
  if (messagesRef.value) {
    messagesRef.value.scrollTop = messagesRef.value.scrollHeight
  }
}

onMounted(async () => {
  await loadHistory()
  // 支持 ?autoask=1&q=... 自动发起一次提问：
  // 用于演示与自动化验收，免去手工输入。
  if (route.query.autoask) {
    inputText.value = route.query.q || '推荐国潮风格的衣服，预算500以内'
    await nextTick()
    sendMessage()
  }
})
</script>

<style scoped>
.ai-page {
  min-height: 100vh;
  background: var(--ink);
}
.ai-wrap {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 26px 24px 26px;
  display: grid;
  grid-template-columns: 1fr 330px;
  gap: 26px;
  height: calc(100vh - 100px);
}
@media (max-width: 980px) {
  .ai-wrap { grid-template-columns: 1fr; height: auto; }
  .ai-side { display: none; }
}

/* ---- 会话区 ---- */
.ai-main {
  display: flex;
  flex-direction: column;
  background: var(--ink-3);
  border: 1px solid var(--line);
  min-height: 0;
}
.ai-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 18px 22px;
  border-bottom: 1px solid var(--line);
}
.ai-title { display: flex; align-items: center; gap: 14px; }
.ai-badge {
  background: var(--acid);
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 17px;
  padding: 9px 13px;
  letter-spacing: 1px;
}
.ai-title h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: 19px;
  letter-spacing: 0.5px;
  text-transform: uppercase;
}
.ai-title p {
  margin: 4px 0 0;
  font-size: 11.5px;
  color: var(--text-3);
  display: flex;
  align-items: center;
  gap: 7px;
}
.live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--acid);
  box-shadow: 0 0 8px var(--acid-glow);
  animation: pulse 1.8s ease-in-out infinite;
}
@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.3; }
}
.clear-btn {
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  padding: 6px 14px;
  font-size: 12px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.clear-btn:hover { border-color: var(--hot); color: var(--hot); }

.ai-messages {
  flex: 1;
  overflow-y: auto;
  padding: 24px 22px;
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-height: 0;
}
.ai-msg { display: flex; gap: 12px; max-width: 86%; }
.ai-msg.user { align-self: flex-end; flex-direction: row-reverse; }
.ai-avatar {
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-mono);
  font-weight: 700;
  font-size: 12px;
  flex-shrink: 0;
}
.ai-msg.user .ai-avatar { background: var(--acid); color: var(--ink); }
.ai-msg.assistant .ai-avatar {
  background: var(--ink-4);
  color: var(--acid);
  border: 1px solid var(--acid);
}
.ai-bubble {
  padding: 13px 17px;
  font-size: 14px;
  line-height: 1.8;
}
.ai-msg.user .ai-bubble {
  background: var(--acid);
  color: var(--ink);
  font-weight: 500;
}
.ai-msg.assistant .ai-bubble {
  background: var(--ink-2);
  border: 1px solid var(--line-strong);
  color: var(--text-2);
}
.ai-text { word-break: break-word; }
.ai-text :deep(strong) { color: var(--acid); font-weight: 700; }
.ai-text :deep(.bullet) { color: var(--acid); }
.ai-time {
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
  margin-top: 7px;
}
.ai-msg.user .ai-time { color: rgba(8, 8, 10, 0.45); }

.typing { display: flex; gap: 5px; padding: 17px; }
.typing span {
  width: 7px;
  height: 7px;
  background: var(--acid);
  border-radius: 50%;
  animation: bounce 1.4s infinite;
}
.typing span:nth-child(2) { animation-delay: 0.2s; }
.typing span:nth-child(3) { animation-delay: 0.4s; }
@keyframes bounce {
  0%, 60%, 100% { transform: translateY(0); opacity: 0.4; }
  30% { transform: translateY(-7px); opacity: 1; }
}

/* ---- 欢迎页 ---- */
.ai-welcome { text-align: center; margin: auto; padding: 30px 20px; }
.welcome-mark {
  font-family: var(--font-display);
  font-size: 44px;
  color: var(--acid);
  letter-spacing: 2px;
  margin-bottom: 18px;
  filter: drop-shadow(0 0 22px var(--acid-glow));
}
.welcome-mark sup { font-size: 13px; }
.ai-welcome h3 {
  font-family: var(--font-display);
  margin: 0 0 10px;
  font-size: 22px;
  letter-spacing: 0.5px;
}
.ai-welcome p {
  color: var(--text-3);
  margin: 0 0 26px;
  font-size: 13.5px;
  line-height: 1.8;
}
.ai-welcome strong { color: var(--acid); font-weight: 700; }
.quick-questions { display: flex; flex-wrap: wrap; gap: 10px; justify-content: center; }
.quick-questions button {
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  padding: 9px 17px;
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.quick-questions button:hover {
  border-color: var(--acid);
  color: var(--acid);
  background: rgba(217, 164, 65, 0.07);
}

/* ---- 输入区 ---- */
.ai-input {
  padding: 16px 22px;
  display: flex;
  gap: 12px;
  border-top: 1px solid var(--line);
}
.input-box {
  flex: 1;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 13px 16px;
  font-size: 14px;
  outline: none;
  font-family: inherit;
  transition: border-color 0.2s;
}
.input-box:focus { border-color: var(--acid); }
.input-box::placeholder { color: var(--text-3); }
.send-btn {
  background: var(--acid);
  border: none;
  color: var(--ink);
  padding: 13px 30px;
  font-weight: 800;
  font-size: 13px;
  letter-spacing: 1.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.send-btn:hover:not(:disabled) { background: #fff; box-shadow: 0 0 26px var(--acid-glow); }
.send-btn:disabled { opacity: 0.4; cursor: not-allowed; }

/* ---- 右侧商品栏 ---- */
.ai-side {
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 20px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.side-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line);
}
.side-no {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--ink);
  background: var(--acid);
  padding: 2px 7px;
  font-weight: 700;
}
.side-head h3 {
  font-family: var(--font-display);
  font-size: 15px;
  margin: 0;
  letter-spacing: 0.5px;
  text-transform: uppercase;
}
.side-hint {
  font-size: 11.5px;
  color: var(--text-3);
  line-height: 1.7;
  margin: 13px 0 16px;
}
.side-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  text-align: center;
  color: var(--text-4);
  font-size: 12px;
  line-height: 1.9;
  border: 1px dashed var(--line-strong);
  padding: 20px;
}
.side-list {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 11px;
}
.side-card {
  display: flex;
  gap: 11px;
  padding: 9px;
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.22s;
  background: var(--ink-2);
}
.side-card:hover {
  border-color: var(--acid);
  transform: translateX(3px);
}
.side-img {
  width: 56px;
  height: 56px;
  flex-shrink: 0;
  background: var(--ink-4);
}
.side-img-err {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  color: var(--text-3);
  background: var(--ink-4);
}
.side-info { min-width: 0; display: flex; flex-direction: column; justify-content: center; gap: 6px; }
.side-name {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.side-meta { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.side-style {
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-3);
  letter-spacing: 1px;
}
.side-price {
  font-family: var(--font-display);
  font-size: 13px;
  color: var(--acid);
}
</style>