<template>
  <div class="chat-page">
    <NavBar />

    <div class="chat-container">
      <!-- ============ 左侧：好友列表 ============ -->
      <aside class="side">
        <div class="side-head">
          <div class="side-title">
            <span class="side-no">FRIENDS</span>
            <h3>好友</h3>
            <span class="count" v-if="friends.length">{{ friends.length }}</span>
          </div>
          <button class="add-btn" @click="openAdd" title="添加好友">
            <span>+</span> 添加
          </button>
        </div>

        <!-- 待处理申请入口 -->
        <div
          v-if="incoming.length"
          class="req-banner"
          @click="showRequests = !showRequests"
        >
          <span class="req-dot"></span>
          <span class="req-text">{{ incoming.length }} 条好友申请待处理</span>
          <span class="req-arrow">{{ showRequests ? '收起' : '查看' }}</span>
        </div>

        <!-- 申请列表 -->
        <div v-if="showRequests && incoming.length" class="req-list">
          <div v-for="r in incoming" :key="r.id" class="req-item">
            <div class="req-avatar">{{ (r.fromNickname || r.fromUsername || '?').charAt(0).toUpperCase() }}</div>
            <div class="req-info">
              <div class="req-name">{{ r.fromNickname || r.fromUsername }}</div>
              <div class="req-msg">{{ r.message || '请求添加你为好友' }}</div>
            </div>
            <div class="req-actions">
              <button class="mini accept" @click="acceptReq(r)">同意</button>
              <button class="mini reject" @click="rejectReq(r)">拒绝</button>
            </div>
          </div>
        </div>

        <!-- 好友列表 -->
        <div class="friend-list">
          <div
            v-for="f in friends"
            :key="f.friendId"
            class="friend-item"
            :class="{ active: current?.friendId === f.friendId }"
            @click="selectFriend(f)"
          >
            <div class="avatar">{{ (f.friendName || '?').charAt(0).toUpperCase() }}</div>
            <div class="friend-info">
              <div class="friend-top">
                <span class="friend-name">{{ f.friendName }}</span>
                <span class="friend-time">{{ shortTime(f.lastTime) }}</span>
              </div>
              <div class="friend-bottom">
                <span class="friend-last">{{ f.lastMessage || '还没有聊天记录' }}</span>
                <span v-if="f.unread > 0" class="unread">{{ f.unread }}</span>
              </div>
            </div>
            <button class="del-btn" @click.stop="confirmRemove(f)" title="删除好友">×</button>
          </div>

          <div v-if="friends.length === 0" class="side-empty">
            <div class="empty-ico">👥</div>
            <p>还没有好友</p>
            <p class="hint">点击右上角「添加」搜索用户，发送好友申请</p>
          </div>
        </div>
      </aside>

      <!-- ============ 右侧：聊天区 ============ -->
      <main class="chat-panel" v-if="current">
        <header class="chat-head">
          <div class="chat-avatar">{{ (current.friendName || '?').charAt(0).toUpperCase() }}</div>
          <div class="chat-meta">
            <div class="chat-name">
              {{ current.friendName }}
              <span v-if="current.role === 1" class="role-badge">管理员</span>
            </div>
            <div class="chat-sub">@{{ current.username }}</div>
          </div>
          <button class="refresh-btn" @click="loadMessages" title="刷新">↻</button>
        </header>

        <div class="messages" ref="messagesRef">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="msg"
            :class="msg.senderId === user.id ? 'self' : 'other'"
          >
            <div class="bubble-avatar" v-if="msg.senderId !== user.id">
              {{ (current.friendName || '?').charAt(0).toUpperCase() }}
            </div>
            <div class="bubble-wrap">
              <div class="bubble">{{ msg.content }}</div>
              <div class="bubble-time">{{ formatTime(msg.createdAt) }}</div>
            </div>
          </div>

          <div v-if="messages.length === 0" class="chat-empty">
            <div class="empty-ico">💬</div>
            <p>开始和 {{ current.friendName }} 聊天吧</p>
          </div>
        </div>

        <div class="composer">
          <input
            v-model="inputText"
            @keyup.enter="doSend"
            placeholder="输入消息，回车发送…"
            class="composer-input"
          />
          <button @click="doSend" :disabled="!inputText.trim() || sending" class="send-btn">
            {{ sending ? '发送中' : '发送' }}
          </button>
        </div>
      </main>

      <!-- 未选择好友时的占位 -->
      <main class="chat-panel panel-empty" v-else>
        <div class="placeholder">
          <div class="empty-ico big">💬</div>
          <p>选择左侧好友开始聊天</p>
          <button v-if="friends.length === 0" class="btn-acid" @click="openAdd">
            去添加好友 →
          </button>
        </div>
      </main>
    </div>

    <!-- ============ 添加好友弹窗 ============ -->
    <transition name="fade">
      <div v-if="addVisible" class="modal-mask" @click.self="addVisible = false">
        <div class="modal">
          <header class="modal-head">
            <h3>添加好友</h3>
            <button class="modal-close" @click="addVisible = false">×</button>
          </header>

          <div class="modal-body">
            <div class="search-row">
              <input
                v-model="keyword"
                class="search-input"
                placeholder="输入用户名或昵称搜索"
                @keyup.enter="doSearch"
              />
              <button class="btn-acid" @click="doSearch" :disabled="searching">
                {{ searching ? '搜索中' : '搜索' }}
              </button>
            </div>

            <div class="search-result">
              <div v-if="searched && results.length === 0" class="no-result">
                没有找到匹配的用户，换个关键字试试
              </div>
              <div v-for="u in results" :key="u.id" class="result-item">
                <div class="result-avatar">{{ (u.nickname || u.username || '?').charAt(0).toUpperCase() }}</div>
                <div class="result-info">
                  <div class="result-name">
                    {{ u.nickname || u.username }}
                    <span v-if="u.role === 1" class="role-badge">管理员</span>
                  </div>
                  <div class="result-sub">@{{ u.username }}</div>
                </div>
                <div class="result-action">
                  <span v-if="u.isFriend" class="state friend">已是好友</span>
                  <span v-else-if="u.requested" class="state pending">已申请</span>
                  <button v-else-if="u.requestedMe" class="btn-mini acid" @click="sendReq(u)">
                    对方已申请，同意
                  </button>
                  <button v-else class="btn-mini" @click="sendReq(u)" :disabled="sendingReq === u.id">
                    {{ sendingReq === u.id ? '发送中' : '加好友' }}
                  </button>
                </div>
              </div>
            </div>

            <p class="modal-tip">
              发送申请后，对方在「好友」页会收到提示，同意后即可互相聊天。
            </p>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import {
  getFriends, sendChatMessage, getConversation,
  searchUsers, sendFriendRequest, getFriendRequests,
  acceptFriendRequest, rejectFriendRequest, removeFriend
} from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')

const friends = ref([])
const current = ref(null)
const messages = ref([])
const inputText = ref('')
const sending = ref(false)
const messagesRef = ref(null)

const incoming = ref([])
const showRequests = ref(false)

const addVisible = ref(false)
const keyword = ref('')
const results = ref([])
const searched = ref(false)
const searching = ref(false)
const sendingReq = ref(0)

let pollTimer = null

async function loadFriends() {
  if (!user.id) { router.push('/login'); return }
  const res = await getFriends(user.id)
  friends.value = res.data || []
  // 若当前会话的好友已被删除，清空选择
  if (current.value && !friends.value.some(f => f.friendId === current.value.friendId)) {
    current.value = null
    messages.value = []
  }
  if (!current.value && friends.value.length > 0) {
    selectFriend(friends.value[0])
  }
}

async function loadRequests() {
  if (!user.id) return
  try {
    const res = await getFriendRequests(user.id)
    incoming.value = res.data || []
    if (incoming.value.length && !showRequests.value) showRequests.value = true
  } catch (e) {
    // 静默失败，不打扰聊天
  }
}

async function selectFriend(f) {
  current.value = f
  await loadMessages()
  // 进入会话后刷新一次列表，已读数会变化
  const res = await getFriends(user.id)
  friends.value = res.data || []
}

async function loadMessages() {
  if (!current.value) return
  const res = await getConversation(user.id, current.value.friendId)
  const before = messages.value.length
  messages.value = res.data || []
  await nextTick()
  if (messages.value.length !== before || before === 0) scrollToBottom()
}

async function doSend() {
  if (!inputText.value.trim() || !current.value || sending.value) return
  const content = inputText.value.trim()
  inputText.value = ''
  sending.value = true
  try {
    const res = await sendChatMessage({
      senderId: user.id,
      receiverId: current.value.friendId,
      content
    })
    if (res.data && res.data.success === false) {
      toast.warning(res.data.message || '发送失败')
      inputText.value = content
      return
    }
    await loadMessages()
  } finally {
    sending.value = false
  }
}

// ---------------- 添加好友 ----------------
function openAdd() {
  addVisible.value = true
  keyword.value = ''
  results.value = []
  searched.value = false
  nextTick(() => document.querySelector('.search-input')?.focus())
}

async function doSearch() {
  const kw = keyword.value.trim()
  if (!kw) { toast.warning('请输入用户名或昵称'); return }
  searching.value = true
  try {
    const res = await searchUsers(user.id, kw)
    results.value = res.data || []
    searched.value = true
  } finally {
    searching.value = false
  }
}

async function sendReq(u) {
  sendingReq.value = u.id
  try {
    const res = await sendFriendRequest({
      fromUserId: user.id,
      toUserId: u.id,
      message: '你好，我想加你为好友'
    })
    const data = res.data || {}
    if (data.success) {
      toast.success(data.message || '好友申请已发送')
      // 自动互相同意的情况，直接刷新好友列表
      if (data.autoAccepted) {
        await loadFriends()
        addVisible.value = false
      } else {
        u.requested = true
      }
    } else {
      toast.warning(data.message || '申请失败')
    }
  } finally {
    sendingReq.value = 0
  }
}

// ---------------- 处理申请 ----------------
async function acceptReq(r) {
  const res = await acceptFriendRequest(user.id, r.id)
  const data = res.data || {}
  if (data.success) {
    toast.success('已添加为好友')
    await loadRequests()
    await loadFriends()
    if (incoming.value.length === 0) showRequests.value = false
  } else {
    toast.warning(data.message || '操作失败')
  }
}

async function rejectReq(r) {
  const res = await rejectFriendRequest(user.id, r.id)
  const data = res.data || {}
  if (data.success) {
    toast.success('已拒绝')
    await loadRequests()
  } else {
    toast.warning(data.message || '操作失败')
  }
}

async function confirmRemove(f) {
  // 用轻量确认替代原生 confirm，避免打断沉浸感
  if (!window.confirm(`确定删除好友「${f.friendName}」吗？`)) return
  const res = await removeFriend(user.id, f.friendId)
  if (res.data?.success) {
    toast.success('已删除好友')
    current.value = null
    messages.value = []
    await loadFriends()
  }
}

// ---------------- 工具 ----------------
function scrollToBottom() {
  if (messagesRef.value) {
    messagesRef.value.scrollTop = messagesRef.value.scrollHeight
  }
}

function formatTime(t) {
  if (!t) return ''
  const d = new Date(t)
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

function shortTime(t) {
  if (!t) return ''
  const d = new Date(t)
  const now = new Date()
  const sameDay = d.toDateString() === now.toDateString()
  if (sameDay) return formatTime(t)
  return `${d.getMonth() + 1}/${d.getDate()}`
}

onMounted(() => {
  if (!user.id) { router.push('/login'); return }
  loadFriends()
  loadRequests()
  // 轮询：好友列表 + 申请 + 当前会话，3 秒一次
  pollTimer = setInterval(() => {
    loadFriends()
    loadRequests()
    if (current.value) loadMessages()
  }, 3000)
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
})
</script>

<style scoped>
.chat-page {
  min-height: 100vh;
  background: var(--ink);
}
.chat-container {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 22px 24px;
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 20px;
  height: calc(100vh - 110px);
}
@media (max-width: 900px) {
  .chat-container { grid-template-columns: 1fr; height: auto; }
}

/* ---------- 左侧 ---------- */
.side {
  background: var(--ink-3);
  border: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 16px 14px;
  border-bottom: 1px solid var(--line);
}
.side-title { display: flex; align-items: baseline; gap: 8px; }
.side-no {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--acid);
  letter-spacing: 1.5px;
}
.side-title h3 {
  font-family: var(--font-display);
  font-size: 17px;
  margin: 0;
  letter-spacing: 0.5px;
  text-transform: uppercase;
  color: var(--text);
}
.count {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--ink);
  background: var(--acid);
  padding: 1px 7px;
  font-weight: 700;
}
.add-btn {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 7px 13px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.add-btn:hover { background: var(--acid); color: var(--ink); }

/* 申请提示条 */
.req-banner {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 10px 16px;
  background: rgba(217, 164, 65, 0.09);
  border-bottom: 1px solid rgba(217, 164, 65, 0.22);
  cursor: pointer;
  font-size: 12.5px;
  color: var(--acid);
}
.req-banner:hover { background: rgba(217, 164, 65, 0.15); }
.req-dot {
  width: 7px; height: 7px;
  border-radius: 50%;
  background: var(--acid);
  box-shadow: 0 0 8px var(--acid-glow);
  animation: pulse 1.8s infinite;
}
@keyframes pulse { 0%,100%{opacity:1} 50%{opacity:.3} }
.req-text { flex: 1; }
.req-arrow { font-size: 11px; opacity: 0.75; }

.req-list { border-bottom: 1px solid var(--line); }
.req-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 14px;
  border-bottom: 1px solid var(--line);
}
.req-avatar {
  width: 32px; height: 32px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  color: var(--acid);
  font-weight: 700;
  font-size: 13px;
  flex-shrink: 0;
}
.req-info { flex: 1; min-width: 0; }
.req-name { font-size: 13px; font-weight: 600; color: var(--text); }
.req-msg {
  font-size: 11.5px;
  color: var(--text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.req-actions { display: flex; gap: 6px; flex-shrink: 0; }
.mini {
  padding: 5px 10px;
  border: 1px solid var(--line-strong);
  background: transparent;
  color: var(--text-2);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.mini.accept:hover { background: var(--acid); color: var(--ink); border-color: var(--acid); }
.mini.reject:hover { background: var(--hot); color: #fff; border-color: var(--hot); }

/* 好友列表 */
.friend-list { flex: 1; overflow-y: auto; min-height: 0; }
.friend-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 12px 15px;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
  position: relative;
  transition: background 0.18s;
}
.friend-item:hover { background: var(--ink-4); }
.friend-item.active {
  background: rgba(217, 164, 65, 0.08);
  border-left: 2px solid var(--acid);
  padding-left: 13px;
}
.avatar {
  width: 38px; height: 38px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  color: var(--text);
  font-weight: 700;
  font-size: 15px;
  flex-shrink: 0;
}
.friend-item.active .avatar { background: var(--acid); color: var(--ink); }
.friend-info { flex: 1; min-width: 0; }
.friend-top { display: flex; justify-content: space-between; gap: 6px; }
.friend-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.friend-time {
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
  flex-shrink: 0;
}
.friend-bottom {
  display: flex;
  justify-content: space-between;
  gap: 6px;
  margin-top: 3px;
}
.friend-last {
  font-size: 11.5px;
  color: var(--text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.unread {
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  background: var(--hot);
  color: #fff;
  font-family: var(--font-mono);
  font-size: 10px;
  line-height: 17px;
  text-align: center;
  font-weight: 700;
  flex-shrink: 0;
}
.del-btn {
  position: absolute;
  right: 8px;
  top: 50%;
  transform: translateY(-50%);
  width: 20px; height: 20px;
  border: none;
  background: transparent;
  color: var(--text-4);
  font-size: 16px;
  cursor: pointer;
  opacity: 0;
  transition: all 0.18s;
}
.friend-item:hover .del-btn { opacity: 1; }
.del-btn:hover { color: var(--hot); }

.side-empty {
  padding: 46px 24px;
  text-align: center;
}
.empty-ico { font-size: 34px; margin-bottom: 10px; opacity: 0.7; }
.empty-ico.big { font-size: 54px; margin-bottom: 16px; }
.side-empty p { color: var(--text-3); font-size: 13px; margin: 4px 0; }
.side-empty .hint { font-size: 11.5px; color: var(--text-4); line-height: 1.7; }

/* ---------- 右侧聊天 ---------- */
.chat-panel {
  background: var(--ink-3);
  border: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.chat-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  border-bottom: 1px solid var(--line);
}
.chat-avatar {
  width: 38px; height: 38px;
  display: flex; align-items: center; justify-content: center;
  background: var(--acid);
  color: var(--ink);
  font-weight: 800;
  font-size: 15px;
}
.chat-meta { flex: 1; }
.chat-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--text);
  display: flex;
  align-items: center;
  gap: 7px;
}
.role-badge {
  font-family: var(--font-mono);
  font-size: 9.5px;
  padding: 1px 6px;
  background: rgba(0, 229, 255, 0.14);
  color: var(--electric);
  border: 1px solid rgba(0, 229, 255, 0.35);
  font-weight: 700;
}
.chat-sub {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  margin-top: 2px;
}
.refresh-btn {
  width: 30px; height: 30px;
  border: 1px solid var(--line-strong);
  background: transparent;
  color: var(--text-3);
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
}
.refresh-btn:hover { border-color: var(--acid); color: var(--acid); }

.messages {
  flex: 1;
  overflow-y: auto;
  padding: 20px 18px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
}
.msg { display: flex; gap: 9px; max-width: 76%; }
.msg.self { align-self: flex-end; flex-direction: row-reverse; }
.bubble-avatar {
  width: 30px; height: 30px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  color: var(--text-2);
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}
.bubble-wrap { display: flex; flex-direction: column; }
.msg.self .bubble-wrap { align-items: flex-end; }
.bubble {
  padding: 10px 14px;
  font-size: 13.5px;
  line-height: 1.7;
  word-break: break-word;
}
.msg.other .bubble {
  background: var(--ink-4);
  color: var(--text);
  border-left: 2px solid var(--line-strong);
}
.msg.self .bubble {
  background: var(--acid);
  color: var(--ink);
  font-weight: 500;
}
.bubble-time {
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
  margin-top: 4px;
}
.chat-empty, .placeholder {
  margin: auto;
  text-align: center;
  color: var(--text-3);
  font-size: 13.5px;
}
.placeholder p { margin: 0 0 20px; }

.composer {
  display: flex;
  gap: 10px;
  padding: 14px 18px;
  border-top: 1px solid var(--line);
}
.composer-input {
  flex: 1;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 12px 15px;
  font-size: 13.5px;
  outline: none;
  font-family: inherit;
  transition: border-color 0.2s;
}
.composer-input:focus { border-color: var(--acid); }
.composer-input::placeholder { color: var(--text-3); }
.send-btn {
  background: var(--acid);
  border: none;
  color: var(--ink);
  padding: 12px 26px;
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 1.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.send-btn:hover:not(:disabled) { background: #fff; box-shadow: 0 0 22px var(--acid-glow); }
.send-btn:disabled { opacity: 0.4; cursor: not-allowed; }

/* ---------- 添加好友弹窗 ---------- */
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
  width: 540px;
  max-width: 100%;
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
}
.modal-head h3 {
  font-family: var(--font-display);
  font-size: 18px;
  margin: 0;
  letter-spacing: 0.5px;
  text-transform: uppercase;
  color: var(--text);
}
.modal-close {
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 22px;
  cursor: pointer;
  line-height: 1;
  transition: color 0.2s;
}
.modal-close:hover { color: var(--hot); }
.modal-body { padding: 20px 22px 22px; }
.search-row { display: flex; gap: 10px; margin-bottom: 16px; }
.search-input {
  flex: 1;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 11px 14px;
  font-size: 13.5px;
  outline: none;
  font-family: inherit;
}
.search-input:focus { border-color: var(--acid); }
.search-input::placeholder { color: var(--text-3); }
.search-result { max-height: 320px; overflow-y: auto; }
.no-result {
  text-align: center;
  color: var(--text-3);
  font-size: 13px;
  padding: 28px 0;
}
.result-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 12px;
  border: 1px solid var(--line);
  margin-bottom: 8px;
  transition: border-color 0.2s;
}
.result-item:hover { border-color: var(--line-strong); }
.result-avatar {
  width: 36px; height: 36px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  color: var(--acid);
  font-weight: 700;
  font-size: 14px;
  flex-shrink: 0;
}
.result-info { flex: 1; min-width: 0; }
.result-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text);
  display: flex;
  align-items: center;
  gap: 6px;
}
.result-sub {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  margin-top: 2px;
}
.btn-mini {
  padding: 7px 14px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
  white-space: nowrap;
}
.btn-mini:hover:not(:disabled) { background: var(--acid); color: var(--ink); }
.btn-mini:disabled { opacity: 0.5; cursor: not-allowed; }
.btn-mini.acid { background: var(--acid); color: var(--ink); }
.state {
  font-family: var(--font-mono);
  font-size: 11px;
  padding: 5px 10px;
  white-space: nowrap;
}
.state.friend { color: var(--acid); border: 1px solid rgba(217, 164, 65, 0.35); }
.state.pending { color: var(--text-3); border: 1px solid var(--line-strong); }
.modal-tip {
  font-size: 11.5px;
  color: var(--text-4);
  line-height: 1.8;
  margin: 14px 0 0;
  padding-top: 13px;
  border-top: 1px solid var(--line);
}
.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>