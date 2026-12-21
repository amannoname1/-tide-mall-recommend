<template>
  <div class="mc-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <span class="page-no">MY COUPONS</span>
        <h1 class="page-title">我的券包</h1>
        <p class="page-sub">未使用 · 已使用 · 已过期</p>
        <button class="grab-btn" @click="$router.push('/coupons')">去领券 →</button>
      </header>

      <!-- 状态标签 -->
      <div class="tabs">
        <button v-for="t in tabs" :key="String(t.value)"
                class="tab" :class="{ on: activeTab === t.value }"
                @click="switchTab(t.value)">
          {{ t.label }}
          <span class="tab-count" v-if="countOf(t.value) > 0">{{ countOf(t.value) }}</span>
        </button>
      </div>

      <!-- 券列表 -->
      <div class="list" v-if="list.length">
        <div v-for="c in list" :key="c.id" class="item" :class="'st-' + c.status">
          <div class="it-left">
            <template v-if="c.type === 1">
              <div class="it-amount"><span class="cur">¥</span>{{ Number(c.amount).toFixed(0) }}</div>
              <div class="it-cond" v-if="Number(c.threshold) > 0">满{{ Number(c.threshold).toFixed(0) }}可用</div>
              <div class="it-cond" v-else>无门槛</div>
            </template>
            <template v-else>
              <div class="it-amount"><span class="num">{{ (Number(c.discount) * 10).toFixed(1) }}</span><span class="unit">折</span></div>
              <div class="it-cond">最高减¥{{ Number(c.maxDiscount).toFixed(0) }}</div>
            </template>
          </div>

          <div class="it-body">
            <div class="it-name">{{ c.name }}</div>
            <div class="it-meta">
              <span class="it-scope">{{ c.styleScope || '全场通用' }}</span>
              <span class="it-date">有效期至 {{ fmtDate(c.expireAt) }}</span>
            </div>
            <div class="it-status">
              <span v-if="c.status === 0" class="badge ok">可使用</span>
              <span v-else-if="c.status === 1" class="badge used">已使用</span>
              <span v-else class="badge exp">已过期</span>
            </div>
          </div>

          <div class="it-action" v-if="c.status === 0">
            <button class="use-btn" @click="goShopping">去使用</button>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">🎟</div>
        <p>暂无{{ tabLabel }}优惠券</p>
        <button class="grab-btn" @click="$router.push('/coupons')">去领券</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { getMyCoupons } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')

const all = ref([])
const activeTab = ref(0)

const tabs = [
  { label: '未使用', value: 0 },
  { label: '已使用', value: 1 },
  { label: '已过期', value: 2 }
]

const tabLabel = computed(() => {
  const t = tabs.find(x => x.value === activeTab.value)
  return t ? t.label : ''
})

/** 按状态过滤。注意 activeTab 为 null 时显示全部 */
const list = computed(() => {
  if (activeTab.value === null) return all.value
  return all.value.filter(c => c.status === activeTab.value)
})

function countOf(v) {
  return all.value.filter(c => c.status === v).length
}

function switchTab(v) {
  activeTab.value = v
}

async function load() {
  if (!user.id) { router.push('/login'); return }
  const res = await getMyCoupons(user.id)
  all.value = res.data || []
}

function goShopping() {
  router.push('/products')
}

function fmtDate(t) {
  if (!t) return ''
  return String(t).slice(0, 10)
}

onMounted(load)
</script>

<style scoped>
.mc-page {
  min-height: 100vh;
  background: var(--ink);
}
.container {
  max-width: 900px;
  margin: 0 auto;
  padding: 40px 24px 80px;
}
.page-head {
  position: relative;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 24px;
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
  color: var(--text);
}
.page-sub {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  margin: 8px 0 0;
  letter-spacing: 1.5px;
}
.grab-btn {
  position: absolute;
  right: 0;
  top: 8px;
  padding: 9px 20px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.grab-btn:hover {
  background: var(--acid);
  color: var(--ink);
}

.tabs {
  display: flex;
  gap: 4px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 22px;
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
  display: flex;
  align-items: center;
  gap: 7px;
  transition: color 0.2s;
}
.tab:hover { color: var(--text); }
.tab.on { color: var(--acid); }
.tab.on::after {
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
.tab.on .tab-count {
  background: var(--acid);
  color: var(--ink);
}

/* 券条目 */
.list { display: flex; flex-direction: column; gap: 12px; }
.item {
  display: flex;
  align-items: stretch;
  background: var(--ink-3);
  border: 1px solid var(--line);
  overflow: hidden;
  transition: border-color 0.2s;
}
.item:hover { border-color: var(--line-strong); }
.item.st-1, .item.st-2 { opacity: 0.55; }

.it-left {
  width: 122px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  background: rgba(217, 164, 65, 0.09);
  border-right: 1px dashed rgba(217, 164, 65, 0.3);
}
.st-1 .it-left, .st-2 .it-left {
  background: var(--ink-4);
  border-right-color: var(--line);
}
.it-amount {
  font-family: var(--font-display);
  font-size: 27px;
  color: var(--acid);
  line-height: 1;
  display: flex;
  align-items: baseline;
  gap: 2px;
}
.st-1 .it-amount, .st-2 .it-amount { color: var(--text-4); }
.it-amount .cur { font-size: 14px; }
.it-amount .unit { font-size: 13px; }
.it-cond {
  font-size: 11px;
  color: var(--text-3);
}

.it-body {
  flex: 1;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}
.it-name {
  font-size: 14px;
  font-weight: 700;
  color: var(--text);
}
.it-meta {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
}
.it-scope {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.5px;
  color: var(--acid);
  padding: 2px 8px;
  border: 1px solid rgba(217, 164, 65, 0.3);
}
.it-date {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
.badge {
  font-family: var(--font-mono);
  font-size: 10px;
  padding: 2px 9px;
  letter-spacing: 0.5px;
}
.badge.ok { color: var(--acid); border: 1px solid rgba(217, 164, 65, 0.4); }
.badge.used { color: var(--text-4); border: 1px solid var(--line); }
.badge.exp { color: var(--text-4); border: 1px solid var(--line); }

.it-action {
  display: flex;
  align-items: center;
  padding-right: 18px;
}
.use-btn {
  padding: 8px 18px;
  background: var(--acid);
  border: none;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: background 0.2s;
}
.use-btn:hover { background: #fff; }

.empty {
  text-align: center;
  padding: 80px 20px;
}
.empty-ico { font-size: 50px; opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; margin-bottom: 22px; }
</style>