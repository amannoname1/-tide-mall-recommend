<template>
  <div>
    <NavBar />
    <div class="drops-page">
      <div class="drops-header">
        <span class="drops-no">00</span>
        <h1 class="drops-title">DROPS / 限量发售</h1>
        <span class="drops-sub">LIMITED EDITION · RAFFLE SYSTEM</span>
      </div>

      <!-- 状态筛选 -->
      <div class="filter-bar">
        <button
          v-for="tab in tabs"
          :key="tab.value"
          class="filter-btn"
          :class="{ active: currentTab === tab.value }"
          @click="currentTab = tab.value; loadDrops()"
        >
          {{ tab.label }}
        </button>
        <button class="filter-btn my-btn" @click="showMyDrops = !showMyDrops">
          {{ showMyDrops ? '返回发售列表' : '我的抽签' }}
        </button>
      </div>

      <!-- 发售列表 -->
      <div v-if="!showMyDrops" class="drops-grid">
        <div v-for="d in drops" :key="d.id" class="drop-card" :class="'status-' + d.status">
          <div class="drop-img" @click="$router.push('/product/' + d.productId)">
            <el-image :src="d.productImage" fit="cover">
              <template #error><div class="img-error">{{ d.styleTag || 'TIDE' }}</div></template>
            </el-image>
            <div class="drop-status-badge">
              <span v-if="d.status === 0" class="badge upcoming">即将开始</span>
              <span v-else-if="d.status === 1" class="badge live">
                <span class="live-dot"></span> 抽签中
              </span>
              <span v-else class="badge ended">已结束</span>
            </div>
          </div>
          <div class="drop-body">
            <div class="drop-style">{{ d.styleTag }}</div>
            <h3 class="drop-title">{{ d.title }}</h3>
            <div class="drop-price">¥{{ d.productPrice }}</div>
            <div class="drop-meta">
              <div class="meta-item">
                <span class="meta-label">发售数量</span>
                <span class="meta-value">{{ d.totalStock }} 件</span>
              </div>
              <div class="meta-item">
                <span class="meta-label">已参与</span>
                <span class="meta-value">{{ d.participantCount }} 人</span>
              </div>
              <div class="meta-item">
                <span class="meta-label">剩余名额</span>
                <!-- 剩余名额来自 Redis 实时值，比“总数-已参与”更准确 -->
                <span class="meta-value" :class="{ highlight: d.remainStock > 0, sold: d.remainStock === 0 }">
                  {{ d.remainStock != null ? d.remainStock : (d.totalStock - d.participantCount) }} 个
                </span>
              </div>
            </div>
            <div class="drop-time">
              <div><span>开始:</span> {{ formatTime(d.startTime) }}</div>
              <div><span>开奖:</span> {{ formatTime(d.drawTime) }}</div>
            </div>
            <button
              class="drop-action"
              :class="{ disabled: d.status !== 1, joined: joinedMap[d.id] }"
              @click="joinDrop(d)"
              :disabled="d.status !== 1 || joinedMap[d.id]"
            >
              <span v-if="d.status === 0">未开始</span>
              <span v-else-if="d.status === 2">已结束</span>
              <span v-else-if="joinedMap[d.id]">已参与抽签 ✓</span>
              <span v-else>立即参与抽签</span>
            </button>

            <button v-if="d.status === 0" class="result-btn" :disabled="reminded[d.id]" @click="remindDrop(d)">
              {{ reminded[d.id] ? '已订阅开售提醒' : '开售时提醒我' }}
            </button>

            <!-- 中签公示：开奖后可见名单 -->
            <button
              v-if="d.status === 2"
              class="result-btn"
              @click="showResult(d)"
            >查看中签名单 →</button>
          </div>
        </div>
      </div>

      <!-- 我的抽签 -->
      <div v-else class="my-drops">
        <div v-if="myDrops.length === 0" class="empty">
          <div class="empty-icon">🎟</div>
          <p>还没有参与过抽签</p>
        </div>
        <div v-for="d in myDrops" :key="d.id" class="my-drop-item">
          <div class="my-drop-info">
            <h4>{{ d.title }}</h4>
            <div class="my-drop-meta">
              <span>参与时间: {{ formatTime(d.participatedAt) }}</span>
              <span>开奖时间: {{ formatTime(d.drawTime) }}</span>
            </div>
          </div>
          <div class="my-drop-result">
            <el-tag v-if="d.status === 2" :type="d.isWinner === 1 ? 'success' : 'info'" size="large">
              {{ d.isWinner === 1 ? '🎉 中签！' : '未中签' }}
            </el-tag>
            <el-tag v-else type="warning" size="large">等待开奖</el-tag>
          </div>
        </div>
      </div>
    </div>

    <!-- ============ 中签公示弹窗（独立于卡片，不能嵌在图片插槽里） ============ -->
    <transition name="fade">
      <div v-if="result.open" class="rs-mask" @click.self="result.open = false">
        <div class="rs-modal">
          <header class="rs-head">
            <h3>中签公示</h3>
            <button class="rs-close" @click="result.open = false">×</button>
          </header>
          <div class="rs-body" v-if="result.data">
            <div class="rs-title">{{ result.data.title }}</div>

            <!-- 自己的结果：最显眼 -->
            <div class="rs-mine" :class="result.data.currentUserWinner ? 'win' : (result.data.currentUserJoined ? 'lose' : 'none')">
              <template v-if="result.data.currentUserWinner">
                <span class="rm-icon">✓</span>
                <span class="rm-text">恭喜！你已中签</span>
              </template>
              <template v-else-if="result.data.currentUserJoined">
                <span class="rm-icon">—</span>
                <span class="rm-text">很遗憾，本次未中签</span>
              </template>
              <template v-else>
                <span class="rm-icon">·</span>
                <span class="rm-text">你未参与本次活动</span>
              </template>
            </div>

            <div class="rs-stats">
              <span>名额 <em>{{ result.data.totalStock }}</em></span>
              <span>中签 <em>{{ result.data.winnerCount || 0 }}</em></span>
              <span>参与 <em>{{ result.data.participantCount || 0 }}</em></span>
            </div>

            <div class="rs-list" v-if="result.data.winners && result.data.winners.length">
              <div class="rs-list-head">中签名单</div>
              <div v-for="(w, i) in result.data.winners" :key="w.userId" class="rs-item">
                <span class="ri-no">{{ String(i + 1).padStart(2, '0') }}</span>
                <span class="ri-name">{{ w.nickname }}</span>
                <span class="ri-tag">中签</span>
              </div>
            </div>
            <div class="rs-empty" v-else>
              暂无中签记录
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, onMounted, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { toast } from '../utils/toast'
import NavBar from '../components/NavBar.vue'
import { getDrops, checkDrop, getMyDrops, participateDrop, getDropResult, subscribeStoreAlert } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || 'null')
const drops = ref([])
const myDrops = ref([])
const currentTab = ref(null)
const showMyDrops = ref(false)
const joinedMap = reactive({})
const reminded = reactive({})

async function remindDrop(drop) {
  if (!localStorage.getItem('token')) {
    router.push({ path: '/login', query: { redirect: '/drops' } })
    return
  }
  try {
    await subscribeStoreAlert({ kind: 'drop', subjectId: drop.id })
    reminded[drop.id] = true
    toast.success('开售后将在消息中心通知你')
  } catch {
    // 请求拦截器显示失败原因。
  }
}

// 中签公示弹窗状态
const result = reactive({ open: false, data: null })

/**
 * 查看中签名单。
 * 未开奖时后端只返回参与人数，不泄露名单；开奖后返回脱敏昵称。
 */
async function showResult(d) {
  result.open = true
  result.data = null
  try {
    const res = await getDropResult(d.id, user ? user.id : null)
    result.data = res.data
  } catch (e) {
    toast.warning('加载中签名单失败')
    result.open = false
  }
}

const tabs = [
  { label: '全部', value: null },
  { label: '进行中', value: 1 },
  { label: '未开始', value: 0 },
  { label: '已结束', value: 2 }
]

async function loadDrops() {
  const res = await getDrops(currentTab.value)
  drops.value = res.data
  // 检查参与状态
  if (user) {
    for (const d of drops.value) {
      const check = await checkDrop(d.id, user.id)
      joinedMap[d.id] = check.data
    }
  }
}

async function loadMyDrops() {
  if (!user) { router.push('/login'); return }
  const res = await getMyDrops(user.id)
  myDrops.value = res.data
}

async function joinDrop(d) {
  if (!user) { router.push('/login'); return }
  // 后端已改为返回结构化结果（含成功标志、提示语、实时剩余名额），
  // 前端据此区分"已参与 / 名额已满 / 活动已结束 / 成功"，而不是笼统提示。
  const res = await participateDrop(d.id, user.id)
  const data = res.data || {}
  if (data.success) {
    toast.success(data.message || '参与抽签成功！开奖后请查看结果')
    joinedMap[d.id] = true
    d.participantCount = (d.participantCount || 0) + 1
    if (typeof data.remainStock === 'number') d.remainStock = data.remainStock
  } else {
    toast.warning(data.message || '参与失败，请稍后再试')
    // 名额已满时刷新剩余名额，让用户看到真实状态
    if (typeof data.remainStock === 'number') d.remainStock = data.remainStock
    // 若提示"已参与过"，说明本地状态过期，同步修正
    if ((data.message || '').includes('已经参与')) joinedMap[d.id] = true
  }
}

function formatTime(t) {
  if (!t) return '-'
  return t.replace('T', ' ').substring(0, 16)
}

onMounted(() => {
  loadDrops()
  loadMyDrops()
})
</script>

<style scoped>
.drops-page {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 44px 24px 80px;
}
.drops-header {
  display: flex;
  align-items: baseline;
  gap: 16px;
  margin-bottom: 28px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}
.drops-no {
  font-family: var(--font-mono);
  font-size: 13px;
  font-weight: 700;
  color: var(--acid);
  letter-spacing: 2px;
}
.drops-title {
  font-family: var(--font-display);
  font-size: clamp(26px, 3.4vw, 38px);
  font-weight: 900;
  letter-spacing: -0.5px;
  color: var(--text);
  text-transform: uppercase;
}
.drops-sub {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  letter-spacing: 2px;
}
.filter-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 28px;
  flex-wrap: wrap;
}
.filter-btn {
  padding: 9px 20px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 13px;
  letter-spacing: 0.5px;
  cursor: pointer;
  transition: all 0.2s;
  font-family: inherit;
}
.filter-btn:hover { border-color: var(--acid); color: var(--acid); }
.filter-btn.active {
  background: var(--acid);
  color: var(--ink);
  border-color: var(--acid);
  font-weight: 800;
}
.filter-btn.my-btn {
  margin-left: auto;
  background: transparent;
  border-color: var(--electric);
  color: var(--electric);
}
.filter-btn.my-btn:hover {
  background: var(--electric);
  color: var(--ink);
}
.drops-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 24px;
}
.drop-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  overflow: hidden;
  transition: all 0.3s cubic-bezier(0.2, 0.8, 0.2, 1);
}
.drop-card:hover {
  transform: translateY(-5px);
  border-color: var(--acid);
  box-shadow: 0 0 0 1px var(--acid), 0 24px 55px rgba(0, 0, 0, 0.65);
}
.drop-img {
  position: relative;
  aspect-ratio: 4/3;
  background: var(--ink-2);
  cursor: pointer;
  overflow: hidden;
}
.drop-img :deep(.el-image) { width: 100%; height: 100%; }
.img-error {
  width: 100%; height: 100%;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-2);
  color: var(--text-3);
  font-family: var(--font-display);
  font-size: 16px;
  letter-spacing: 3px;
}
.drop-status-badge {
  position: absolute;
  top: 12px;
  left: 12px;
}
.badge {
  padding: 4px 12px;
  font-family: var(--font-mono);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 1.2px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.badge.upcoming { background: rgba(255, 255, 255, 0.14); color: var(--text); }
.badge.live { background: var(--hot); color: #fff; }
.live-dot {
  width: 6px; height: 6px;
  background: #fff;
  border-radius: 50%;
  animation: pulse 1.2s infinite;
}
@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.3; }
}
.badge.ended { background: rgba(255, 255, 255, 0.1); color: var(--text-3); }
.drop-body { padding: 20px; }
.drop-style {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--acid);
  letter-spacing: 1.5px;
  margin-bottom: 8px;
  text-transform: uppercase;
}
.drop-title {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 8px;
  line-height: 1.4;
  color: var(--text);
}
.drop-price {
  font-family: var(--font-display);
  font-size: 22px;
  color: var(--acid);
  margin-bottom: 14px;
}
.drop-meta {
  display: flex;
  justify-content: space-between;
  padding: 13px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
  margin-bottom: 13px;
}
.meta-item { text-align: center; flex: 1; }
.meta-label {
  display: block;
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-3);
  letter-spacing: 1px;
  margin-bottom: 5px;
}
.meta-value {
  font-size: 14px;
  font-weight: 700;
  font-family: var(--font-mono);
  color: var(--text);
}
.meta-value.highlight { color: var(--acid); }
/* 名额售罄：用警示色，让用户一眼看出不能再参与 */
.meta-value.sold { color: var(--hot); }
.drop-time {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-3);
  line-height: 1.9;
  margin-bottom: 14px;
}
.drop-time span { color: var(--text-4); margin-right: 4px; }
.drop-action {
  width: 100%;
  padding: 13px;
  background: var(--acid);
  color: var(--ink);
  border: none;
  font-size: 13.5px;
  font-weight: 800;
  letter-spacing: 2px;
  cursor: pointer;
  transition: all 0.22s;
  font-family: inherit;
}
.drop-action:hover:not(:disabled) {
  background: #fff;
  box-shadow: 0 0 26px var(--acid-glow);
}
.drop-action.disabled {
  background: var(--ink-4);
  color: var(--text-3);
  cursor: not-allowed;
}
/* 已参与：用中性色，避免与"成功"语义的绿色混淆 */
.drop-action.joined {
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
}
.my-drops { max-width: 860px; }
.my-drop-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  margin-bottom: 12px;
}
.my-drop-info h4 {
  font-size: 15px;
  margin-bottom: 8px;
  color: var(--text);
}
.my-drop-meta {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--text-3);
  display: flex;
  gap: 20px;
}
.empty {
  text-align: center;
  padding: 80px 0;
  color: var(--text-3);
  font-family: var(--font-mono);
  letter-spacing: 2px;
}
.empty-icon { font-size: 44px; margin-bottom: 16px; }

/* ===== 查看中签名单按钮 ===== */
.result-btn {
  width: 100%;
  margin-top: 8px;
  padding: 9px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.result-btn:hover { background: var(--acid); color: var(--ink); }

/* ===== 中签公示弹窗 ===== */
.rs-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(4, 4, 6, 0.88);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.rs-modal {
  width: 480px;
  max-width: 100%;
  max-height: 85vh;
  overflow-y: auto;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
}
.rs-head {
  position: sticky;
  top: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 22px;
  border-bottom: 1px solid var(--line);
  background: var(--ink-3);
  z-index: 1;
}
.rs-head h3 { font-family: var(--font-display); font-size: 16px; margin: 0; color: var(--text); }
.rs-close { background: none; border: none; color: var(--text-3); font-size: 22px; cursor: pointer; line-height: 1; }
.rs-close:hover { color: var(--hot); }
.rs-body { padding: 20px 22px 24px; }
.rs-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--text);
  margin-bottom: 16px;
}

/* 自己中签/未中签 */
.rs-mine {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 15px 17px;
  margin-bottom: 16px;
  border: 1px solid;
}
.rs-mine.win {
  background: rgba(217, 164, 65, 0.13);
  border-color: var(--acid);
}
.rs-mine.lose {
  background: rgba(255, 255, 255, 0.03);
  border-color: var(--line-strong);
}
.rs-mine.none {
  background: transparent;
  border-color: var(--line);
}
.rm-icon {
  width: 24px; height: 24px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 800;
}
.rs-mine.win .rm-icon { background: var(--acid); color: var(--ink); }
.rs-mine.lose .rm-icon, .rs-mine.none .rm-icon { border: 1px solid var(--line-strong); color: var(--text-4); }
.rm-text { font-size: 14px; font-weight: 700; color: var(--text); }
.rs-mine.lose .rm-text, .rs-mine.none .rm-text { color: var(--text-3); font-weight: 500; }

.rs-stats {
  display: flex;
  gap: 24px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 16px;
}
.rs-stats span { font-size: 12px; color: var(--text-3); }
.rs-stats em {
  font-style: normal;
  font-family: var(--font-display);
  font-size: 18px;
  color: var(--acid);
  margin-left: 6px;
}

.rs-list-head {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1.5px;
  color: var(--text-4);
  margin-bottom: 11px;
}
.rs-item {
  display: flex;
  align-items: center;
  gap: 13px;
  padding: 11px 4px;
  border-bottom: 1px solid var(--line);
}
.ri-no {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-4);
  width: 22px;
}
.ri-name { flex: 1; font-size: 13px; color: var(--text); }
.ri-tag {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--ink);
  background: var(--acid);
  padding: 1px 8px;
}
.rs-empty {
  text-align: center;
  padding: 40px 20px;
  font-size: 12.5px;
  color: var(--text-4);
}

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
