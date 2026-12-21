<template>
  <div class="message-page">
    <NavBar />

    <div class="container">
      <header class="page-head">
        <div class="head-left">
          <span class="page-no">MESSAGE</span>
          <h1 class="page-title">MESSAGE CENTER</h1>
        </div>
        <p class="page-sub">消息中心 / 系统通知 / 优惠券 / 活动</p>
        <div class="head-actions">
          <!-- 管理员入口：向指定用户推送消息 -->
          <button v-if="isAdmin" class="admin-btn" @click="openPush">
            <span>✎</span> 推送消息
          </button>
          <button class="read-all-btn" @click="markAllRead" v-if="unreadCount > 0">
            全部已读 ({{ unreadCount }})
          </button>
        </div>
      </header>

      <!-- 分类标签 -->
      <div class="tabs">
        <button
          v-for="tab in tabs"
          :key="tab.value"
          class="tab"
          :class="{ active: activeTab === tab.value }"
          @click="activeTab = tab.value"
        >
          <span class="tab-label">{{ tab.label }}</span>
          <span v-if="tabCounts[tab.value] > 0" class="tab-badge">{{ tabCounts[tab.value] }}</span>
        </button>
      </div>

      <!-- 消息列表 -->
      <div class="message-list" v-if="filteredMessages.length > 0">
        <div
          v-for="msg in filteredMessages"
          :key="msg.id"
          class="msg-card"
          :class="{ unread: msg.isRead === 0 }"
          @click="handleRead(msg)"
        >
          <div class="msg-icon" :class="'type-' + msg.type">{{ typeIcon(msg.type) }}</div>
          <div class="msg-body">
            <div class="msg-top">
              <span class="msg-type-tag" :class="'type-' + msg.type">{{ typeName(msg.type) }}</span>
              <span class="msg-title">{{ msg.title }}</span>
              <span class="msg-time">{{ formatTime(msg.createdAt) }}</span>
            </div>
            <div class="msg-content">{{ msg.content }}</div>
            <div v-if="msg.senderName" class="msg-sender">来自 {{ msg.senderName }}</div>
          </div>
          <div v-if="msg.isRead === 0" class="unread-dot"></div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-icon">📭</div>
        <p>暂无{{ activeTab === 'all' ? '' : tabLabel(activeTab) }}消息</p>
      </div>
    </div>

    <!-- ============ 管理员推送弹窗 ============ -->
    <transition name="fade">
      <div v-if="pushVisible" class="modal-mask" @click.self="pushVisible = false">
        <div class="modal">
          <header class="modal-head">
            <h3>推送消息</h3>
            <button class="modal-close" @click="pushVisible = false">×</button>
          </header>

          <div class="modal-body">
            <!-- 推送方式：单人 / 群发 -->
            <label class="field">
              <span class="field-label">推送方式</span>
              <div class="mode-picker">
                <button
                  class="mode-btn"
                  :class="{ on: pushMode === 'single' }"
                  @click="pushMode = 'single'"
                >
                  <span class="mode-title">指定用户</span>
                  <span class="mode-desc">发给某一个用户</span>
                </button>
                <button
                  class="mode-btn"
                  :class="{ on: pushMode === 'all' }"
                  @click="pushMode = 'all'"
                >
                  <span class="mode-title">全体用户</span>
                  <span class="mode-desc">一次群发给所有普通用户</span>
                </button>
              </div>
            </label>

            <!-- 指定用户：仅在单人模式下显示 -->
            <label class="field" v-if="pushMode === 'single'">
              <span class="field-label">接收用户</span>
              <div class="user-pick">
                <input
                  v-model="pushKeyword"
                  class="field-input"
                  placeholder="搜索用户名或昵称"
                  @keyup.enter="doSearchUser"
                />
                <button class="btn-mini" @click="doSearchUser">搜索</button>
              </div>
              <div v-if="userResults.length" class="user-results">
                <div
                  v-for="u in userResults"
                  :key="u.id"
                  class="user-option"
                  :class="{ picked: pushForm.userId === u.id }"
                  @click="pickUser(u)"
                >
                  <span class="opt-avatar">{{ (u.nickname || u.username || '?').charAt(0).toUpperCase() }}</span>
                  <span class="opt-name">{{ u.nickname || u.username }}</span>
                  <span class="opt-sub">@{{ u.username }}</span>
                </div>
              </div>
              <div v-if="pushForm.userName" class="picked-info">
                已选择：<strong>{{ pushForm.userName }}</strong>
              </div>
            </label>

            <!-- 群发模式：提示 + 是否包含管理员 -->
            <div class="field" v-else>
              <span class="field-label">群发范围</span>
              <div class="broadcast-tip">
                <span class="bc-icon">📢</span>
                <div>
                  <div class="bc-title">将发送给所有普通用户</div>
                  <div class="bc-sub">每个用户都会在自己的消息中心收到一条独立消息，可作为运营公告使用。</div>
                </div>
              </div>
              <label class="bc-check">
                <input type="checkbox" v-model="pushForm.includeAdmin" />
                <span>同时发送给管理员账号</span>
              </label>
            </div>

            <label class="field">
              <span class="field-label">消息分类</span>
              <div class="type-picker">
                <button
                  v-for="t in typeOptions"
                  :key="t.value"
                  class="type-btn"
                  :class="{ on: pushForm.type === t.value }"
                  @click="pushForm.type = t.value"
                >
                  {{ t.label }}
                </button>
              </div>
            </label>

            <label class="field">
              <span class="field-label">标题</span>
              <input v-model="pushForm.title" class="field-input" placeholder="例如：双十一狂欢开启" />
            </label>

            <label class="field">
              <span class="field-label">内容</span>
              <textarea
                v-model="pushForm.content"
                class="field-textarea"
                rows="4"
                placeholder="填写消息正文…"
              ></textarea>
            </label>

            <div class="modal-actions">
              <button class="btn-ghost" @click="pushVisible = false">取消</button>
              <button class="btn-acid" :disabled="pushing" @click="doPush">
                {{ pushing ? '发送中…' : '发送消息' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import {
  getMessages, readMessage, readAllMessages,
  adminPushMessage, adminBroadcast, searchUsers
} from '../api'

const router = useRouter()
const route = useRoute()
const user = JSON.parse(localStorage.getItem('user') || '{}')
const isAdmin = computed(() => user.role === 1)

const messages = ref([])
const unreadCount = ref(0)
const activeTab = ref('all')

const tabs = [
  { label: '全部', value: 'all' },
  { label: '优惠券', value: 1 },
  { label: '系统通知', value: 0 },
  { label: '活动', value: 2 }
]

const typeOptions = [
  { label: '系统通知', value: 0 },
  { label: '优惠券', value: 1 },
  { label: '活动', value: 2 }
]

const tabCounts = computed(() => {
  const counts = { all: 0, 0: 0, 1: 0, 2: 0 }
  messages.value.forEach(m => {
    if (m.isRead === 0) {
      counts.all++
      counts[m.type]++
    }
  })
  return counts
})

const filteredMessages = computed(() => {
  if (activeTab.value === 'all') return messages.value
  return messages.value.filter(m => m.type === activeTab.value)
})

// ---------------- 列表 ----------------
async function load() {
  if (!user.id) { router.push('/login'); return }
  const res = await getMessages(user.id)
  messages.value = res.data || []
  unreadCount.value = messages.value.filter(m => m.isRead === 0).length
}

async function handleRead(msg) {
  if (msg.isRead === 0) {
    await readMessage(msg.id)
    msg.isRead = 1
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  }
  // 订单相关消息：直接跳到商家中心去接单发货
  if (isOrderMessage(msg)) {
    router.push('/merchant')
  }
}

/**
 * 是否是需要商家处理的订单消息。
 *
 * 后端发的"新订单待接单"需要跳去处理；"订单已退款"这类只是告知，不跳。
 */
function isOrderMessage(msg) {
  const t = (msg.title || '') + (msg.content || '')
  return t.includes('待接单') || t.includes('新订单')
}

async function markAllRead() {
  await readAllMessages(user.id)
  messages.value.forEach(m => (m.isRead = 1))
  unreadCount.value = 0
  toast.success('已全部标记为已读')
}

// ---------------- 管理员推送 ----------------
const pushVisible = ref(false)
const pushing = ref(false)
const pushKeyword = ref('')
const userResults = ref([])
// single = 指定用户，all = 群发全体
const pushMode = ref('single')
const pushForm = ref({ userId: null, userName: '', type: 2, title: '', content: '', includeAdmin: false })

function openPush() {
  pushVisible.value = true
  pushKeyword.value = ''
  userResults.value = []
  pushMode.value = 'single'
  pushForm.value = { userId: null, userName: '', type: 2, title: '', content: '', includeAdmin: false }
}

async function doSearchUser() {
  const kw = pushKeyword.value.trim()
  if (!kw) { toast.warning('请输入关键字'); return }
  const res = await searchUsers(user.id, kw)
  userResults.value = res.data || []
  if (!userResults.value.length) toast.info('没有找到匹配的用户')
}

function pickUser(u) {
  pushForm.value.userId = u.id
  pushForm.value.userName = u.nickname || u.username
}

async function doPush() {
  const f = pushForm.value
  if (pushMode.value === 'single' && !f.userId) {
    toast.warning('请先选择接收用户')
    return
  }
  if (!f.title.trim()) { toast.warning('请填写标题'); return }
  if (!f.content.trim()) { toast.warning('请填写内容'); return }
  // 群发属于不可撤回的批量操作，发前二次确认
  if (pushMode.value === 'all') {
    const ok = window.confirm('确认向所有普通用户群发这条消息？')
    if (!ok) return
  }

  pushing.value = true
  try {
    const payload = {
      operatorId: user.id,
      type: f.type,
      title: f.title,
      content: f.content
    }
    // 两条路径：单发走 /admin/push，群发走 /admin/broadcast
    const res = pushMode.value === 'all'
      ? await adminBroadcast({ ...payload, includeAdmin: f.includeAdmin })
      : await adminPushMessage({ ...payload, userId: f.userId })

    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '发送成功')
      pushVisible.value = false
    } else {
      toast.warning(d.message || '发送失败')
    }
  } finally {
    pushing.value = false
  }
}

// ---------------- 工具 ----------------
function typeIcon(t) {
  return t === 1 ? '🎟' : t === 2 ? '📣' : '🔔'
}
function typeName(t) {
  return t === 1 ? '优惠券' : t === 2 ? '活动' : '系统'
}
function tabLabel(v) {
  const t = tabs.find(x => x.value === v)
  return t ? t.label : ''
}
function formatTime(t) {
  if (!t) return ''
  const d = new Date(t)
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

onMounted(async () => {
  await load()
  // 支持 ?auto=1 自动打开推送弹窗（演示/截图用）
  if (route.query.auto && isAdmin.value) {
    openPush()
    if (route.query.mode === 'all') {
      pushMode.value = 'all'
    }
  }
})
</script>

<style scoped>
.message-page {
  min-height: 100vh;
  background: var(--ink);
}
.container {
  max-width: 1000px;
  margin: 0 auto;
  padding: 40px 24px 80px;
}

/* ---------- 头部 ---------- */
.page-head {
  display: flex;
  align-items: baseline;
  gap: 18px;
  flex-wrap: wrap;
  margin-bottom: 28px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}
.head-left { display: flex; align-items: baseline; gap: 12px; }
.page-no {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2px;
  color: var(--acid);
}
.page-title {
  font-family: var(--font-display);
  font-size: clamp(26px, 4vw, 40px);
  letter-spacing: -1px;
  margin: 0;
  color: var(--text);
  text-transform: uppercase;
}
.page-sub {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  letter-spacing: 1.5px;
  margin: 0;
}
.head-actions { margin-left: auto; display: flex; gap: 10px; align-items: center; }
.admin-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 9px 16px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.admin-btn:hover { background: var(--acid); color: var(--ink); }
.read-all-btn {
  padding: 9px 16px;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.read-all-btn:hover { border-color: var(--acid); color: var(--acid); }

/* ---------- 标签 ---------- */
.tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 22px;
  border-bottom: 1px solid var(--line);
}
.tab {
  position: relative;
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 11px 20px;
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.5px;
  cursor: pointer;
  font-family: inherit;
  transition: color 0.2s;
}
.tab:hover { color: var(--text); }
.tab.active { color: var(--acid); }
.tab.active::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: -1px;
  height: 2px;
  background: var(--acid);
  box-shadow: 0 0 10px var(--acid-glow);
}
.tab-badge {
  min-width: 16px;
  height: 16px;
  padding: 0 5px;
  background: var(--hot);
  color: #fff;
  font-family: var(--font-mono);
  font-size: 9.5px;
  line-height: 16px;
  text-align: center;
  font-weight: 700;
}

/* ---------- 消息卡片 ---------- */
.message-list { display: flex; flex-direction: column; gap: 10px; }
.msg-card {
  display: flex;
  gap: 14px;
  padding: 16px 18px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  border-left: 2px solid transparent;
  cursor: pointer;
  transition: all 0.22s;
  position: relative;
}
.msg-card:hover {
  border-color: var(--line-strong);
  transform: translateX(3px);
}
.msg-card.unread {
  border-left-color: var(--acid);
  background: rgba(217, 164, 65, 0.04);
}
.msg-icon {
  width: 38px;
  height: 38px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  background: var(--ink-4);
  flex-shrink: 0;
}
.msg-body { flex: 1; min-width: 0; }
.msg-top { display: flex; align-items: center; gap: 9px; flex-wrap: wrap; }
.msg-type-tag {
  font-family: var(--font-mono);
  font-size: 9.5px;
  font-weight: 700;
  padding: 1px 7px;
  letter-spacing: 0.5px;
}
.msg-type-tag.type-0 { color: var(--electric); border: 1px solid rgba(0, 229, 255, 0.35); }
.msg-type-tag.type-1 { color: var(--acid); border: 1px solid rgba(217, 164, 65, 0.35); }
.msg-type-tag.type-2 { color: var(--hot); border: 1px solid rgba(255, 45, 111, 0.4); }
.msg-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--text);
}
.msg-card.unread .msg-title { color: var(--text); }
.msg-time {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  flex-shrink: 0;
}
.msg-content {
  font-size: 13px;
  line-height: 1.75;
  color: var(--text-2);
  margin-top: 7px;
}
.msg-sender {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  margin-top: 8px;
}
.unread-dot {
  position: absolute;
  top: 18px;
  right: 16px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--acid);
  box-shadow: 0 0 8px var(--acid-glow);
}

/* ---------- 空状态 ---------- */
.empty {
  text-align: center;
  padding: 90px 20px;
}
.empty-icon { font-size: 52px; opacity: 0.6; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; }

/* ---------- 推送弹窗 ---------- */
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(4, 4, 6, 0.82);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: 20px;
}
.modal {
  width: 560px;
  max-width: 100%;
  max-height: 90vh;
  overflow-y: auto;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
  box-shadow: 0 30px 80px rgba(0, 0, 0, 0.8);
}
.modal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 22px;
  border-bottom: 1px solid var(--line);
  position: sticky;
  top: 0;
  background: var(--ink-3);
  z-index: 1;
}
.modal-head h3 {
  font-family: var(--font-display);
  font-size: 18px;
  margin: 0;
  text-transform: uppercase;
  letter-spacing: 0.5px;
  color: var(--text);
}
.modal-close {
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 22px;
  cursor: pointer;
  line-height: 1;
}
.modal-close:hover { color: var(--hot); }
.modal-body { padding: 20px 22px 22px; }
.field { display: block; margin-bottom: 18px; }
.field-label {
  display: block;
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 1.5px;
  color: var(--text-3);
  margin-bottom: 8px;
  text-transform: uppercase;
}
.field-input,
.field-textarea {
  width: 100%;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 10px 13px;
  font-size: 13.5px;
  outline: none;
  font-family: inherit;
  box-sizing: border-box;
  transition: border-color 0.2s;
}
.field-input:focus,
.field-textarea:focus { border-color: var(--acid); }
.field-input::placeholder,
.field-textarea::placeholder { color: var(--text-3); }
.field-textarea { resize: vertical; line-height: 1.7; }
.user-pick { display: flex; gap: 8px; }
.btn-mini {
  padding: 9px 16px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  white-space: nowrap;
  transition: all 0.2s;
}
.btn-mini:hover { background: var(--acid); color: var(--ink); }
.user-results {
  margin-top: 8px;
  border: 1px solid var(--line);
  max-height: 170px;
  overflow-y: auto;
}
.user-option {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  cursor: pointer;
  border-bottom: 1px solid var(--line);
  transition: background 0.18s;
}
.user-option:last-child { border-bottom: none; }
.user-option:hover { background: var(--ink-4); }
.user-option.picked {
  background: rgba(217, 164, 65, 0.1);
  border-left: 2px solid var(--acid);
}
.opt-avatar {
  width: 26px; height: 26px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  color: var(--acid);
  font-size: 11px;
  font-weight: 700;
}
.opt-name { font-size: 13px; color: var(--text); font-weight: 600; }
.opt-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); }
.picked-info {
  margin-top: 8px;
  font-size: 12px;
  color: var(--acid);
}
.picked-info strong { font-weight: 700; }
.type-picker { display: flex; gap: 8px; }

/* 推送方式选择：两张卡片 */
.mode-picker {
  display: flex;
  gap: 10px;
}
.mode-btn {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 13px 15px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  transition: all 0.2s;
}
.mode-btn:hover {
  border-color: var(--acid);
}
.mode-btn.on {
  border-color: var(--acid);
  background: rgba(217, 164, 65, 0.09);
}
.mode-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text);
}
.mode-btn.on .mode-title { color: var(--acid); }
.mode-desc {
  font-size: 11px;
  color: var(--text-3);
  line-height: 1.5;
}

/* 群发提示 */
.broadcast-tip {
  display: flex;
  gap: 12px;
  padding: 13px 15px;
  background: rgba(217, 164, 65, 0.06);
  border: 1px solid rgba(217, 164, 65, 0.25);
}
.bc-icon { font-size: 18px; flex-shrink: 0; }
.bc-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--acid);
  margin-bottom: 4px;
}
.bc-sub {
  font-size: 11.5px;
  color: var(--text-3);
  line-height: 1.65;
}
.bc-check {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 11px;
  font-size: 12.5px;
  color: var(--text-2);
  cursor: pointer;
}
.bc-check input {
  width: 15px;
  height: 15px;
  accent-color: #d9a441;
  cursor: pointer;
}
.type-btn {
  flex: 1;
  padding: 9px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.type-btn:hover { border-color: var(--acid); color: var(--acid); }
.type-btn.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 800;
}
.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}
.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>