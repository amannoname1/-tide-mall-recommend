<template>
  <div class="coupon-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <span class="page-no">COUPON CENTER</span>
        <h1 class="page-title">领券中心</h1>
        <p class="page-sub">先领券，再下单，更划算</p>
      </header>

      <!-- 我的券包入口 -->
      <div class="my-entry" v-if="isLogin" @click="goMy">
        <div class="me-left">
          <span class="me-icon">◈</span>
          <div>
            <div class="me-title">我的券包</div>
            <div class="me-sub">查看已领的优惠券与使用状态</div>
          </div>
        </div>
        <span class="me-count" v-if="myUnused > 0">{{ myUnused }} 张可用</span>
        <span class="me-arrow">→</span>
      </div>

      <!-- 券列表 -->
      <div class="coupon-grid">
        <div
          v-for="c in coupons"
          :key="c.id"
          class="coupon-card"
          :class="{ 'sold-out': c.soldOut, claimed: c.claimed }"
        >
          <!-- 左侧面额区 -->
          <div class="cc-left">
            <template v-if="c.type === 1">
              <div class="cc-amount"><span class="cur">¥</span>{{ fmt(c.amount) }}</div>
              <div class="cc-cond" v-if="Number(c.threshold) > 0">满{{ fmt(c.threshold) }}可用</div>
              <div class="cc-cond" v-else>无门槛</div>
            </template>
            <template v-else>
              <div class="cc-amount"><span class="num">{{ (Number(c.discount) * 10).toFixed(1) }}</span><span class="unit">折</span></div>
              <div class="cc-cond">最高减¥{{ fmt(c.maxDiscount) }}</div>
            </template>
            <div class="cc-scope" v-if="c.styleScope">{{ c.styleScope }}专用</div>
            <div class="cc-scope" v-else>全场通用</div>
          </div>

          <!-- 右侧信息区 -->
          <div class="cc-right">
            <div class="cc-name">{{ c.name }}</div>
            <div class="cc-desc">{{ c.description }}</div>
            <div class="cc-meta">
              <span v-if="c.remain !== null">剩余 {{ c.remain }} 张</span>
              <span v-else>不限量</span>
              <span v-if="c.endAt">· {{ fmtDate(c.endAt) }} 截止</span>
            </div>
            <button
              class="cc-btn"
              :disabled="c.claimed || c.soldOut || claiming === c.id"
              @click="doClaim(c)"
            >
              {{ c.soldOut ? '已抢光' : c.claimed ? '已领取' : claiming === c.id ? '领取中…' : '立即领取' }}
            </button>
          </div>

          <!-- 已领标记 -->
          <div class="cc-stamp" v-if="c.claimed">已领</div>
        </div>
      </div>

      <div class="empty" v-if="coupons.length === 0">
        <div class="empty-ico">🎟</div>
        <p>暂无可领取的优惠券</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getCouponCenter, claimCoupon, getMyCoupons } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || 'null')
const isLogin = computed(() => !!localStorage.getItem('token'))

const coupons = ref([])
const claiming = ref(null)
const myUnused = ref(0)

async function load() {
  const res = await getCouponCenter(user?.id)
  coupons.value = res.data || []
  if (isLogin.value) {
    try {
      const mine = await getMyCoupons(user.id, 0)
      myUnused.value = (mine.data || []).length
    } catch (e) { myUnused.value = 0 }
  }
}

async function doClaim(c) {
  if (!isLogin.value) {
    toast.warning('请先登录')
    router.push({ path: '/login', query: { redirect: '/coupons' } })
    return
  }
  claiming.value = c.id
  try {
    const res = await claimCoupon(user.id, c.id)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '领取成功')
      await load()
    } else {
      toast.warning(d.message || '领取失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '领取失败')
  } finally {
    claiming.value = null
  }
}

function goMy() {
  router.push('/my-coupons')
}

function fmt(n) {
  return Number(n || 0).toFixed(0)
}
function fmtDate(t) {
  if (!t) return ''
  return String(t).slice(0, 10)
}

onMounted(load)
</script>

<style scoped>
.coupon-page {
  min-height: 100vh;
  background: var(--ink);
}
.container {
  max-width: 1100px;
  margin: 0 auto;
  padding: 40px 24px 80px;
}
.page-head {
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

/* 我的券包入口 */
.my-entry {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 20px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  border-left: 2px solid var(--acid);
  margin-bottom: 26px;
  cursor: pointer;
  transition: all 0.2s;
}
.my-entry:hover {
  border-color: var(--acid);
  background: rgba(217, 164, 65, 0.05);
}
.me-left {
  display: flex;
  align-items: center;
  gap: 13px;
  flex: 1;
}
.me-icon {
  font-size: 20px;
  line-height: 1;
  flex-shrink: 0;
  width: 26px;
  text-align: center;
  color: var(--acid);
}
.me-title {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--text);
}
.me-sub {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 3px;
}
.me-count {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--acid);
  padding: 3px 10px;
  border: 1px solid rgba(217, 164, 65, 0.4);
}
.me-arrow {
  color: var(--acid);
  font-size: 16px;
}

/* 券卡片 */
.coupon-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 16px;
}
@media (max-width: 780px) {
  .coupon-grid { grid-template-columns: 1fr; }
}

.coupon-card {
  position: relative;
  display: flex;
  background: var(--ink-3);
  border: 1px solid var(--line);
  overflow: hidden;
  transition: all 0.22s;
}
.coupon-card:hover {
  border-color: rgba(217, 164, 65, 0.5);
  transform: translateY(-2px);
}
.coupon-card.claimed {
  opacity: 0.55;
}
.coupon-card.sold-out {
  opacity: 0.4;
}

/* 左侧面额 */
.cc-left {
  width: 148px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 20px 10px;
  background: rgba(217, 164, 65, 0.09);
  border-right: 1px dashed rgba(217, 164, 65, 0.35);
}
.cc-amount {
  font-family: var(--font-display);
  font-size: 34px;
  color: var(--acid);
  line-height: 1;
  display: flex;
  align-items: baseline;
  gap: 2px;
}
.cc-amount .cur { font-size: 17px; }
.cc-amount .num { font-size: 34px; }
.cc-amount .unit { font-size: 16px; }
.cc-cond {
  font-size: 11.5px;
  color: var(--text-3);
}
.cc-scope {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.5px;
  color: var(--acid);
  padding: 2px 8px;
  border: 1px solid rgba(217, 164, 65, 0.3);
  margin-top: 3px;
}

/* 右侧信息 */
.cc-right {
  flex: 1;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}
.cc-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--text);
}
.cc-desc {
  font-size: 12px;
  color: var(--text-3);
  line-height: 1.6;
}
.cc-meta {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  display: flex;
  gap: 7px;
}
.cc-btn {
  margin-top: auto;
  align-self: flex-start;
  padding: 8px 24px;
  background: var(--acid);
  border: none;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 800;
  letter-spacing: 0.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.cc-btn:hover:not(:disabled) {
  background: #fff;
}
.cc-btn:disabled {
  background: var(--ink-4);
  color: var(--text-4);
  cursor: not-allowed;
}

/* 已领印章 */
.cc-stamp {
  position: absolute;
  top: 14px;
  right: -28px;
  transform: rotate(38deg);
  background: var(--ink-4);
  color: var(--text-3);
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1px;
  padding: 3px 34px;
  border: 1px solid var(--line-strong);
}

.empty {
  text-align: center;
  padding: 80px 20px;
}
.empty-ico { font-size: 50px; opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; }
</style>