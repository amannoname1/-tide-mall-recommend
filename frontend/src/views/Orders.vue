<template>
  <div>
    <NavBar />
    <div class="orders-page">
      <header class="page-head">
        <span class="page-no">MY ORDERS</span>
        <h2 class="page-title">我的订单</h2>
        <p class="page-sub">订单状态 · 物流追踪 · 商品评价</p>
      </header>

      <div v-for="order in orders" :key="order.id" class="order-card">
        <!-- 订单头 -->
        <div class="order-head">
          <div class="oh-left">
            <span class="order-no">{{ order.orderNo }}</span>
            <span class="order-time">{{ formatTime(order.createdAt) }}</span>
          </div>
          <div class="oh-right">
            <span class="status-badge" :class="'st-' + order.status">
              {{ statusText(order.status) }}
            </span>
          </div>
        </div>

        <!-- 订单主体 -->
        <div class="order-body">
          <div class="ob-info">
            <div class="info-item">
              <span class="il">合计</span>
              <span class="iv price">¥{{ order.totalAmount }}</span>
            </div>
            <div class="info-item" v-if="Number(order.discountAmount) > 0">
              <span class="il">已优惠</span>
              <span class="iv disc">-¥{{ order.discountAmount }}</span>
            </div>
            <div class="info-item">
              <span class="il">当前进度</span>
              <span class="iv">{{ orderProgress[order.id] || '—' }}</span>
            </div>
          </div>

          <div class="ob-actions">
            <button class="act-btn" @click="showItems(order)">
              {{ itemOrder === order.id ? '收起商品' : '查看商品' }}
            </button>
            <RouterLink v-if="order.status === 3" class="act-btn" :to="{ path: '/returns', query: { order: order.id } }">申请售后</RouterLink>
            <button v-if="order.status === 0" class="act-btn primary" @click="goPay(order.id)">
              去支付
            </button>
            <!-- 买家确认收货：C2C 闭环最后一环 -->
            <!-- 签收：必须先由商家标记"运输完成"，买家才能确认收货 -->
            <button v-if="order.status === 2 && arrivedMap[order.id]"
                    class="act-btn primary" @click="doConfirm(order)">
              确认收货
            </button>
            <button v-else-if="order.status === 2"
                    class="act-btn done" disabled>
              等待商家标记送达
            </button>
            <button class="act-btn" @click="toggleTimeline(order.id)">
              {{ expanded[order.id] ? '收起物流' : '查看物流' }}
            </button>
            <!-- 评价：已评过的显示"已评价"且不可再点 -->
            <button v-if="order.status >= 1 && order.status <= 3 && !allReviewed(order)"
                    class="act-btn primary"
                    @click="goReview(order)">
              评价商品
            </button>
            <button v-else-if="order.status >= 1 && order.status <= 3 && allReviewed(order)"
                    class="act-btn done" disabled>
              已评价 ✓
            </button>
            <!-- 取消：仅待付款/已付款可取消 -->
            <button v-if="order.status === 0 || order.status === 1"
                    class="act-btn danger"
                    @click="doCancel(order)">
              取消订单
            </button>
          </div>
        </div>

        <ul v-if="itemOrder === order.id" class="order-products">
          <li v-for="item in orderProducts" :key="item.id">
            {{ item.productName }}{{ item.sizeLabel ? ' · ' + item.sizeLabel + ' 码' : '' }} ×{{ item.quantity }}
          </li>
        </ul>

        <!-- 物流时间轴 -->
        <transition name="slide">
          <div v-if="expanded[order.id]" class="timeline-wrap">
            <div class="tl-head">
              <span class="tl-title">物流追踪</span>
              <span class="tl-sub" v-if="timelines[order.id]">
                {{ timelines[order.id].finished ? '已完成' : '运输中' }}
              </span>
            </div>

            <div class="timeline" v-if="timelines[order.id]">
              <div v-for="(n, i) in timelines[order.id].nodes" :key="i"
                   class="tl-node"
                   :class="{ done: n.done, current: n.current }">
                <div class="tl-dot">
                  <span v-if="n.done">✓</span>
                  <span v-else-if="n.current">●</span>
                </div>
                <div class="tl-line" v-if="i < timelines[order.id].nodes.length - 1"></div>
                <div class="tl-content">
                  <div class="tl-name">
                    {{ n.title }}
                    <span v-if="n.current" class="tl-current-tag">进行中</span>
                  </div>
                  <div class="tl-desc">{{ n.detail || n.description }}</div>
                  <div class="tl-meta" v-if="n.time">
                    {{ formatTime(n.time) }}
                    <span v-if="n.operator"> · {{ n.operator }}</span>
                  </div>
                </div>
              </div>
            </div>

            <div class="tl-loading" v-else>加载中…</div>
          </div>
        </transition>
      </div>

      <div class="empty" v-if="orders.length === 0">
        <div class="empty-ico">📦</div>
        <p>还没有订单</p>
        <button class="act-btn primary" @click="$router.push('/products')">去逛逛</button>
      </div>
    </div>

    <!-- ============ 评价弹窗 ============ -->
    <transition name="fade">
      <div v-if="reviewModal.open" class="modal-mask" @click.self="closeReview">
        <div class="modal">
          <header class="modal-head">
            <h3>评价商品</h3>
            <button class="modal-close" @click="closeReview">×</button>
          </header>

          <div class="modal-body">
            <div class="rv-product">
              订单号 {{ reviewModal.orderNo }}
            </div>

            <label class="field">
              <span class="field-label">商品</span>
              <select v-model="reviewModal.productId" class="field-select">
                <option v-for="it in reviewModal.items" :key="it.productId" :value="it.productId">
                  {{ it.productName }}
                </option>
              </select>
            </label>

            <div class="field">
              <span class="field-label">评分</span>
              <div class="star-picker">
                <button v-for="i in 5" :key="i" class="star-btn"
                        :class="{ on: i <= reviewModal.rating }"
                        @click="reviewModal.rating = i">★</button>
                <span class="star-text">{{ ratingText }}</span>
              </div>
            </div>

            <label class="field">
              <span class="field-label">评价内容</span>
              <textarea v-model="reviewModal.content" class="field-textarea" rows="4"
                        maxlength="500" placeholder="说说这件商品怎么样？版型、面料、上身效果…"></textarea>
              <span class="field-count">{{ reviewModal.content.length }}/500</span>
            </label>

            <div class="modal-actions">
              <button class="act-btn" @click="closeReview">取消</button>
              <button class="act-btn primary" :disabled="reviewModal.submitting" @click="submitReview">
                {{ reviewModal.submitting ? '提交中…' : '提交评价' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getOrders, getOrderItems, getLogisticsTimeline, createReview, cancelOrder,
  confirmReceive, getReviewedProducts } from '../api'

const router = useRouter()
const orders = ref([])
const itemOrder = ref(null)
const orderProducts = ref([])

async function showItems(order) {
  if (itemOrder.value === order.id) {
    itemOrder.value = null
    return
  }
  itemOrder.value = order.id
  orderProducts.value = []
  const response = await getOrderItems(order.id).catch(() => null)
  if (itemOrder.value === order.id && response) orderProducts.value = response.data || []
}
const user = JSON.parse(localStorage.getItem('user') || 'null')

const expanded = reactive({})
const timelines = reactive({})
// 每个订单当前的进度文字（物流时间轴里的"进行中"节点）
const orderProgress = reactive({})

const statusMap = {
  0: { text: '待付款', cls: 'st-0' },
  1: { text: '已付款', cls: 'st-1' },
  2: { text: '已发货', cls: 'st-2' },
  3: { text: '已完成', cls: 'st-3' },
  4: { text: '已取消', cls: 'st-4' }
}
function statusText(s) { return (statusMap[s] || {}).text || '未知' }

function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

function goPay(id) {
  router.push(`/pay/${id}`)
}

/**
 * 展开/收起物流时间轴。
 * 首次展开时才请求接口，避免一次加载全部订单的物流数据。
 */
async function toggleTimeline(orderId) {
  if (expanded[orderId]) {
    expanded[orderId] = false
    return
  }
  expanded[orderId] = true
  if (timelines[orderId]) return

  try {
    const res = await getLogisticsTimeline(orderId)
    timelines[orderId] = res.data
    if (!res.data.finished && res.data.current) {
      orderProgress[orderId] = res.data.current
    } else if (res.data.finished) {
      orderProgress[orderId] = '交易完成'
    }
  } catch (e) {
    timelines[orderId] = { nodes: [], finished: false }
  }
}

// ---------------- 评价 ----------------
const reviewModal = reactive({
  open: false,
  orderId: null,
  orderNo: '',
  items: [],
  productId: null,
  rating: 5,
  content: '',
  submitting: false
})

const ratingText = computed(() => {
  const m = { 1: '很差', 2: '较差', 3: '一般', 4: '满意', 5: '非常满意' }
  return m[reviewModal.rating] || ''
})

async function goReview(order) {
  let items = []
  try {
    const res = await getOrderItems(order.id)
    items = [...new Map((res.data || []).map(item => [item.productId, item])).values()]
  } catch (e) {
    items = []
  }
  if (!items.length) {
    toast.warning('该订单没有可评价的商品')
    return
  }
  reviewModal.orderId = order.id
  reviewModal.orderNo = order.orderNo
  reviewModal.items = items
  reviewModal.productId = items[0].productId
  reviewModal.rating = 5
  reviewModal.content = ''
  reviewModal.open = true
}

function closeReview() {
  reviewModal.open = false
}

/**
 * 买家确认收货。
 * 确认后订单完成，货款结算给卖家，物流时间轴补齐签收节点。
 */
async function doConfirm(order) {
  if (!window.confirm('确认已收到商品？确认后订单将完成，货款结算给卖家')) return
  try {
    const res = await confirmReceive(user.id, order.id)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '已确认收货')
      await reload()
    } else {
      toast.warning(d.message || '操作失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '操作失败')
  }
}

/**
 * 重新加载订单与物流状态（操作后统一刷新，避免局部状态不一致）
 */
async function reload() {
  const r = await getOrders(user.id)
  orders.value = r.data || []
  for (const o of orders.value) {
    try {
      const lr = await getLogisticsTimeline(o.id)
      if (lr.data) {
        timelines[o.id] = lr.data
        orderProgress[o.id] = lr.data.finished ? '交易完成' : (lr.data.current || '—')
      }
    } catch (e) { /* 忽略单个订单 */ }
  }
}

/**
 * 取消订单。
 * 二次确认后调用后端，后端会回滚库存、退回余额与优惠券。
 */
async function doCancel(order) {
  const tip = order.status === 1
    ? '该订单已支付，取消后款项将退回余额，确认取消？'
    : '确认取消该订单？'
  if (!window.confirm(tip)) return

  try {
    const res = await cancelOrder(user.id, order.id)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '订单已取消')
      // 统一走 reload，保证状态与物流同步
      await reload()
    } else {
      toast.warning(d.message || '取消失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '取消失败')
  }
}

async function submitReview() {
  if (!reviewModal.content.trim()) {
    toast.warning('请填写评价内容')
    return
  }
  reviewModal.submitting = true
  try {
    const res = await createReview({
      userId: user.id,
      orderId: reviewModal.orderId,
      productId: reviewModal.productId,
      rating: reviewModal.rating,
      content: reviewModal.content
    })
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '评价成功')
      reviewModal.open = false
      // 刷新"已评价"标记，按钮立刻变灰
      await loadReviewed()
    } else {
      toast.warning(d.message || '评价失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '评价失败')
  } finally {
    reviewModal.submitting = false
  }
}

/** 已评价的订单 id 集合：用来把"评价商品"变成"已评价" */
const reviewedOrders = ref(new Set())

/** 哪些订单已由商家标记"运输完成"：没标记就不允许签收 */
const arrivedMap = reactive({})

/**
 * 从物流时间轴判断订单是否已运输完成。
 * 只有商家标记"运输完成"后，买家才能点确认收货。
 */
async function loadArrived(orders) {
  for (const o of (orders || [])) {
    if (o.status !== 2) continue
    try {
      const res = await getLogisticsTimeline(o.id)
      const d = res.data || {}
      const nodes = d.nodes || []
      arrivedMap[o.id] = nodes.some(n => n.node === 'arrived' && n.done)
    } catch (e) {
      arrivedMap[o.id] = false
    }
  }
}

/**
 * 统计每个订单已评价的商品。
 *
 * 订单列表接口不返回 items，所以这里分别取「订单商品」和「已评商品」，
 * 数量相等就说明这单评完了 —— 只用来决定按钮文案，不必精确到每件商品。
 */
async function loadReviewed() {
  const s = new Set()
  for (const o of orders.value) {
    // 只有可评价状态才需要查
    if (o.status < 1 || o.status > 3) continue
    try {
      const [itemsRes, reviewedRes] = await Promise.all([
        getOrderItems(o.id),
        getReviewedProducts(user.id, o.id)
      ])
      const itemCount = new Set((itemsRes.data || []).map(item => item.productId)).size
      const reviewedCount = (reviewedRes.data || []).length
      if (itemCount > 0 && reviewedCount >= itemCount) {
        s.add(String(o.id))
      }
    } catch (e) {
      // 单条失败忽略
    }
  }
  reviewedOrders.value = s
}

/** 该订单是否已全部评价 */
function allReviewed(order) {
  return reviewedOrders.value.has(String(order.id))
}

onMounted(async () => {
  const res = await getOrders(user.id)
  orders.value = res.data || []
  // 预取每个订单的当前进度，直接在卡片上显示"运输中/待付款"等
  for (const o of orders.value) {
    try {
      const lr = await getLogisticsTimeline(o.id)
      if (lr.data) {
        timelines[o.id] = lr.data
        orderProgress[o.id] = lr.data.finished ? '交易完成' : (lr.data.current || '—')
      }
    } catch (e) {
      // 单个订单失败不影响其他订单展示
    }
  }

  // 标记运输完成的订单（决定能否签收）
  await loadArrived(orders.value)

  // 统计哪些订单已评价
  await loadReviewed()
})
</script>

<style scoped>
.order-products { margin: 0 20px 16px; padding-left: 20px; line-height: 1.75; }
a.act-btn { text-decoration: none; }
.orders-page {
  max-width: 1000px;
  margin: 0 auto;
  padding: 36px 24px 80px;
  min-height: 100vh;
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
  font-size: clamp(24px, 4vw, 36px);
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

/* 订单卡 */
.order-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  margin-bottom: 14px;
  transition: border-color 0.2s;
}
.order-card:hover {
  border-color: var(--line-strong);
}
.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border-bottom: 1px solid var(--line);
  gap: 12px;
  flex-wrap: wrap;
}
.oh-left {
  display: flex;
  align-items: baseline;
  gap: 14px;
  flex-wrap: wrap;
}
.order-no {
  font-family: var(--font-mono);
  font-size: 12.5px;
  color: var(--text-2);
  letter-spacing: 0.5px;
}
.order-time {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
.status-badge {
  font-family: var(--font-mono);
  font-size: 10.5px;
  padding: 4px 11px;
  letter-spacing: 0.5px;
  border: 1px solid;
}
.st-0 { color: var(--hot); border-color: rgba(194, 90, 58, 0.5); }
.st-1 { color: var(--acid); border-color: rgba(217, 164, 65, 0.5); }
.st-2 { color: var(--electric); border-color: rgba(123, 163, 196, 0.5); }
.st-3 { color: var(--acid); border-color: rgba(217, 164, 65, 0.5); }
.st-4 { color: var(--text-4); border-color: var(--line); }

.order-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px;
  gap: 16px;
  flex-wrap: wrap;
}
.ob-info {
  display: flex;
  gap: 32px;
  flex-wrap: wrap;
}
.info-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.il {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1px;
  color: var(--text-4);
}
.iv {
  font-size: 13.5px;
  color: var(--text-2);
  font-weight: 600;
}
.iv.price {
  font-family: var(--font-display);
  font-size: 19px;
  color: var(--acid);
}
.ob-actions {
  display: flex;
  gap: 9px;
  flex-wrap: wrap;
}

/* 通用按钮 */
.act-btn {
  padding: 8px 18px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.act-btn:hover {
  border-color: var(--acid);
  color: var(--acid);
}
.act-btn.primary {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}
.act-btn.primary:hover {
  background: #fff;
  color: var(--ink);
}
/* 危险操作（取消订单） */
.act-btn.danger {
  border-color: rgba(194, 90, 58, 0.5);
  color: var(--hot);
}
.act-btn.danger:hover {
  background: rgba(194, 90, 58, 0.12);
  border-color: var(--hot);
  color: var(--hot);
}
.iv.disc {
  color: var(--acid);
  font-family: var(--font-mono);
  font-size: 13px;
}

/* 物流时间轴 */
.timeline-wrap {
  padding: 18px 18px 22px;
  border-top: 1px solid var(--line);
  background: var(--ink-2);
}
.tl-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 20px;
}
.tl-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text);
}
.tl-sub {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--acid);
  letter-spacing: 0.5px;
}
.timeline {
  position: relative;
  padding-left: 8px;
}
.tl-node {
  position: relative;
  padding-left: 32px;
  padding-bottom: 22px;
}
.tl-node:last-child {
  padding-bottom: 0;
}
.tl-dot {
  position: absolute;
  left: 0;
  top: 1px;
  width: 18px;
  height: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line-strong);
  background: var(--ink-3);
  font-size: 10px;
  color: var(--text-4);
  z-index: 1;
}
.tl-node.done .tl-dot {
  border-color: var(--acid);
  background: var(--acid);
  color: var(--ink);
  font-weight: 900;
}
.tl-node.current .tl-dot {
  border-color: var(--acid);
  color: var(--acid);
  box-shadow: 0 0 0 3px var(--acid-glow);
}
.tl-line {
  position: absolute;
  left: 8px;
  top: 20px;
  bottom: 0;
  width: 1px;
  background: var(--line-strong);
}
.tl-node.done .tl-line {
  background: rgba(217, 164, 65, 0.45);
}
.tl-content {
  padding-bottom: 2px;
}
.tl-name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text-4);
  display: flex;
  align-items: center;
  gap: 9px;
}
.tl-node.done .tl-name {
  color: var(--text);
}
.tl-node.current .tl-name {
  color: var(--acid);
}
.tl-current-tag {
  font-family: var(--font-mono);
  font-size: 9px;
  padding: 1px 7px;
  border: 1px solid var(--acid);
  color: var(--acid);
  letter-spacing: 0.5px;
}
.tl-desc {
  font-size: 12px;
  color: var(--text-4);
  margin-top: 5px;
  line-height: 1.6;
}
.tl-node.done .tl-desc {
  color: var(--text-3);
}
.tl-meta {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-4);
  margin-top: 5px;
}
.tl-loading {
  font-size: 12px;
  color: var(--text-4);
  padding: 10px 0;
}

/* 空状态 */
.empty {
  text-align: center;
  padding: 80px 20px;
}
.empty-ico {
  font-size: 50px;
  opacity: 0.6;
  margin-bottom: 14px;
}
.empty p {
  color: var(--text-3);
  font-size: 14px;
  margin-bottom: 22px;
}

/* 评价弹窗 */
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(4, 4, 6, 0.85);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: 20px;
}
.modal {
  width: 520px;
  max-width: 100%;
  max-height: 90vh;
  overflow-y: auto;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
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
  font-size: 17px;
  margin: 0;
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

.rv-product {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-4);
  margin-bottom: 16px;
}
.field {
  display: block;
  margin-bottom: 18px;
  position: relative;
}
.field-label {
  display: block;
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 1.2px;
  color: var(--text-3);
  margin-bottom: 8px;
  text-transform: uppercase;
}
.field-select,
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
.field-select:focus,
.field-textarea:focus { border-color: var(--acid); }
.field-textarea { resize: vertical; line-height: 1.7; }
.field-count {
  position: absolute;
  right: 10px;
  bottom: 8px;
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-4);
}

.star-picker {
  display: flex;
  align-items: center;
  gap: 6px;
}
.star-btn {
  background: none;
  border: none;
  font-size: 26px;
  color: var(--text-4);
  cursor: pointer;
  padding: 0 2px;
  transition: color 0.15s, transform 0.15s;
}
.star-btn:hover { transform: scale(1.15); }
.star-btn.on { color: var(--acid); }
.star-text {
  margin-left: 10px;
  font-size: 13px;
  color: var(--acid);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

.slide-enter-active, .slide-leave-active { transition: all 0.25s ease; }
.slide-enter-from, .slide-leave-to { opacity: 0; transform: translateY(-8px); }
.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

/* 已评价按钮：灰态不可点 */
.act-btn.done {
  color: var(--text-4);
  border-color: var(--line);
  cursor: default;
  opacity: 0.7;
}
</style>
