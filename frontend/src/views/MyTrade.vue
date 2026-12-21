<template>
  <div class="trade-page">
    <NavBar />

    <div class="container">
      <header class="page-head">
        <span class="page-no">TRADE</span>
        <h1 class="page-title">我的交易</h1>
        <p class="page-sub">求购单 · 挂单 · 撮合记录</p>
      </header>

      <!-- 分类标签 -->
      <div class="tabs">
        <button
          v-for="t in tabs"
          :key="t.value"
          class="tab"
          :class="{ active: activeTab === t.value }"
          @click="activeTab = t.value"
        >
          {{ t.label }}
          <span v-if="countOf(t.value) > 0" class="tab-count">{{ countOf(t.value) }}</span>
        </button>
      </div>

      <!-- 求购单 / 挂单列表 -->
      <div class="list" v-if="currentItems.length">
        <div v-for="it in currentItems" :key="it.id" class="item">
          <div class="item-img" @click="$router.push('/product/' + it.productId)">
            <el-image :src="it.productImage" fit="cover">
              <template #error><div class="img-err">{{ it.productId }}</div></template>
            </el-image>
          </div>
          <div class="item-body">
            <div class="item-name" @click="$router.push('/product/' + it.productId)">
              {{ it.productName }}
            </div>
            <div class="item-meta">
              <span class="price">¥{{ it.price }}</span>
              <span class="qty">× {{ it.quantity }}</span>
              <span class="time">{{ formatTime(it.createdAt) }}</span>
            </div>
          </div>
          <div class="item-right">
            <span class="status" :class="statusClass(it.status, activeTab)">
              {{ statusText(it.status, activeTab) }}
            </span>
            <button
              v-if="activeTab === 'ask' && it.status === 0"
              class="cancel-btn"
              @click="doCancel(it)"
            >
              取消求购
            </button>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">📋</div>
        <p v-if="activeTab === 'ask'">还没有求购单</p>
        <p v-else>还没有挂单</p>
        <button class="btn-acid" @click="$router.push('/products')">去逛逛 →</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getMyAsks, getMyListings, cancelAsk } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')

const asks = ref([])
const listings = ref([])
const activeTab = ref('ask')

const tabs = [
  { label: '我的求购', value: 'ask' },
  { label: '我的挂单', value: 'listing' }
]

const currentItems = computed(() => (activeTab.value === 'ask' ? asks.value : listings.value))

// 求购单状态：0待撮合 1已成交 2已取消
// 挂单状态：1在售 0已成交 2已撤单
function statusText(s, tab) {
  if (tab === 'ask') {
    return s === 0 ? '待撮合' : s === 1 ? '已成交' : '已取消'
  }
  return s === 1 ? '在售中' : s === 0 ? '已成交' : '已撤单'
}

function statusClass(s, tab) {
  if (tab === 'ask') {
    return s === 1 ? 'done' : s === 0 ? 'pending' : 'cancelled'
  }
  return s === 1 ? 'pending' : s === 0 ? 'done' : 'cancelled'
}

function countOf(tab) {
  return tab === 'ask' ? asks.value.length : listings.value.length
}

async function load() {
  if (!user.id) { router.push('/login'); return }
  const [a, l] = await Promise.all([
    getMyAsks(user.id).catch(() => ({ data: [] })),
    getMyListings(user.id).catch(() => ({ data: [] }))
  ])
  asks.value = a.data || []
  listings.value = l.data || []
}

async function doCancel(it) {
  const res = await cancelAsk(user.id, it.id)
  const d = res.data || {}
  if (d.success) {
    toast.success('已取消求购')
    await load()
  } else {
    toast.warning(d.message || '取消失败')
  }
}

function formatTime(t) {
  if (!t) return ''
  const d = new Date(t)
  const pad = n => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

onMounted(load)
</script>

<style scoped>
.trade-page {
  min-height: 100vh;
  background: var(--ink);
}
.container {
  max-width: 900px;
  margin: 0 auto;
  padding: 40px 24px 80px;
}
.page-head {
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 26px;
}
.page-no {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2px;
  color: var(--acid);
}
.page-title {
  font-family: var(--font-display);
  font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0;
  letter-spacing: -0.5px;
  text-transform: uppercase;
  color: var(--text);
}
.page-sub {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  margin: 8px 0 0;
  letter-spacing: 1.5px;
}

.tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 22px;
  border-bottom: 1px solid var(--line);
}
.tab {
  position: relative;
  padding: 11px 22px;
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
  transition: color 0.2s;
  display: flex;
  align-items: center;
  gap: 7px;
}
.tab:hover { color: var(--text); }
.tab.active { color: var(--acid); }
.tab.active::after {
  content: '';
  position: absolute;
  left: 12px; right: 12px; bottom: -1px;
  height: 2px;
  background: var(--acid);
  box-shadow: 0 0 10px var(--acid-glow);
}
.tab-count {
  font-family: var(--font-mono);
  font-size: 10px;
  background: var(--ink-4);
  color: var(--text-2);
  padding: 1px 6px;
}
.tab.active .tab-count {
  background: var(--acid);
  color: var(--ink);
}

.list { display: flex; flex-direction: column; gap: 10px; }
.item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 13px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  transition: border-color 0.2s;
}
.item:hover { border-color: var(--line-strong); }
.item-img {
  width: 64px; height: 64px;
  flex-shrink: 0;
  background: var(--ink-2);
  cursor: pointer;
  overflow: hidden;
}
.item-img :deep(.el-image),
.item-img :deep(.el-image__inner) { width: 100%; height: 100%; }
.img-err {
  width: 100%; height: 100%;
  display: flex; align-items: center; justify-content: center;
  font-size: 11px; color: var(--text-4);
}
.item-body { flex: 1; min-width: 0; }
.item-name {
  font-size: 14px;
  font-weight: 700;
  color: var(--text);
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.item-name:hover { color: var(--acid); }
.item-meta {
  display: flex;
  align-items: baseline;
  gap: 14px;
  margin-top: 7px;
}
.price {
  font-family: var(--font-display);
  font-size: 16px;
  color: var(--acid);
}
.qty {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--text-3);
}
.time {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  margin-left: auto;
}
.item-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  flex-shrink: 0;
}
.status {
  font-family: var(--font-mono);
  font-size: 10.5px;
  padding: 3px 10px;
  letter-spacing: 0.5px;
}
.status.pending { color: var(--electric); border: 1px solid rgba(0, 229, 255, 0.4); }
.status.done { color: var(--acid); border: 1px solid rgba(217, 164, 65, 0.4); }
.status.cancelled { color: var(--text-4); border: 1px solid var(--line); }
.cancel-btn {
  padding: 6px 13px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.cancel-btn:hover { border-color: var(--hot); color: var(--hot); }

.empty {
  text-align: center;
  padding: 80px 20px;
}
.empty-ico { font-size: 50px; opacity: 0.6; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; margin-bottom: 22px; }
</style>