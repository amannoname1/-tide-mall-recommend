<template>
  <div class="merchant-page">
    <NavBar />

    <!-- 店铺头 -->
    <div class="m-hero">
      <div class="m-hero-bg" :style="heroBg"></div>
      <div class="m-hero-mask"></div>
      <div class="m-hero-inner">
        <div class="m-logo">
          <img v-if="shop && shop.logo" :src="shop.logo" alt="" />
          <span v-else>M</span>
        </div>
        <div class="m-meta">
          <h1>{{ shop ? shop.name : '商家中心' }}<span class="m-tag">商家后台</span></h1>
          <p class="m-sub">{{ shop ? shop.description : '申请开店后即可在这里经营' }}</p>
          <RouterLink class="merchant-returns" to="/returns?seller=1">处理退货与退款 ↗</RouterLink>
        </div>
        <div class="m-quick">
          <div class="mq-item">
            <span class="mq-num">{{ pendingAudit }}</span>
            <span class="mq-label">待审核</span>
          </div>
          <div class="mq-item">
            <span class="mq-num">{{ toShip }}</span>
            <span class="mq-label">待发货</span>
          </div>
          <div class="mq-item">
            <span class="mq-num">{{ coupons.length }}</span>
            <span class="mq-label">在投券</span>
          </div>
          <div class="mq-item">
            <span class="mq-num">{{ activities.length }}</span>
            <span class="mq-label">活动</span>
          </div>
        </div>
      </div>
    </div>

    <div class="container">
      <!-- 标签页 -->
      <div class="mtabs">
        <button v-for="t in tabs" :key="t.key" class="mtab"
                :class="{ on: tab === t.key }" @click="switchTab(t.key)">
          {{ t.label }}
          <span class="mtab-badge" v-if="t.key === 'orders' && pendingAudit > 0">{{ pendingAudit }}</span>
        </button>
      </div>

      <!-- ============ 订单审核 ============ -->
      <div v-if="tab === 'orders'">
        <div class="empty-tip" v-if="!soldOrders.length">
          <div class="et-icon">◈</div>
          <p>还没有订单</p>
        </div>

        <div class="order-list" v-else>
          <div v-for="o in sortedOrders" :key="o.id" class="ocard" :class="{ urgent: o.canAudit }">
            <div class="oc-head">
              <div class="oc-left">
                <span class="oc-no">{{ o.orderNo }}</span>
                <span class="oc-time">{{ fmtTime(o.createdAt) }}</span>
              </div>
              <span class="oc-state" :class="stateClass(o)">{{ stateText(o) }}</span>
            </div>

            <div class="oc-body">
              <div class="oc-items">
                <div v-for="it in o.items" :key="it.productId" class="oc-item">
                  <img :src="it.image" alt="" />
                  <div class="oi-info">
                    <div class="oi-name">{{ it.productName }}</div>
                    <div class="oi-price">¥{{ it.price }} × {{ it.quantity }}</div>
                  </div>
                </div>
              </div>

              <!-- 收货信息：商家审核的主要依据 -->
              <div class="oc-addr">
                <div class="oa-label">收货信息</div>
                <div class="oa-name">{{ o.receiverName || '—' }} {{ o.receiverPhone || '' }}</div>
                <div class="oa-text">{{ o.receiverAddr || '无地址' }}</div>
                <div class="oa-remark" v-if="o.buyerRemark">买家留言：{{ o.buyerRemark }}</div>
              </div>
            </div>

            <div class="oc-foot">
              <span class="oc-amount">订单金额 <em>¥{{ o.myAmount }}</em></span>
              <template v-if="o.canAudit">
                <button class="btn danger" @click="doAudit(o, false)">拒单</button>
                <button class="btn primary" @click="doAudit(o, true)">确认接单</button>
              </template>
              <template v-else-if="o.canShip">
                <button class="btn primary" @click="doShip(o)">确认发货</button>
              </template>
              <!-- 已发货：运输进度由商家掌握，标记完成后买家才能签收 -->
              <template v-else-if="o.canArrive">
                <button class="btn primary" @click="doArrive(o)">标记运输完成</button>
              </template>
              <span class="foot-hint" v-else>{{ hintText(o) }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- ============ 优惠券 ============ -->
      <div v-if="tab === 'coupons'">
        <div class="sec-block">
          <div class="sb-head">
            <h3>发放优惠券</h3>
            <span class="sb-note">从平台预设档位中选，只需设置数量与有效期</span>
          </div>

          <div class="preset-grid">
            <button v-for="p in presets" :key="p.key" class="preset"
                    :class="{ on: couponForm.presetKey === p.key }"
                    @click="couponForm.presetKey = p.key">
              <div class="pr-name">{{ p.name }}</div>
              <div class="pr-desc">{{ p.desc }}</div>
            </button>
          </div>

          <div class="form-row">
            <label class="ff">
              <span>发行数量</span>
              <input v-model.number="couponForm.totalCount" type="number" min="1" max="2000" />
              <span class="fh">1 - 2000 张</span>
            </label>
            <label class="ff">
              <span>有效天数</span>
              <input v-model.number="couponForm.validDays" type="number" min="1" max="90" />
              <span class="fh">1 - 90 天</span>
            </label>
            <button class="btn primary big" :disabled="issuing" @click="doIssue">
              {{ issuing ? '发布中…' : '发布优惠券' }}
            </button>
          </div>
        </div>

        <div class="sec-block">
          <div class="sb-head"><h3>我发的券</h3></div>
          <div class="coupon-list" v-if="coupons.length">
            <div v-for="c in coupons" :key="c.id" class="ccard" :class="{ off: c.status === 0 }">
              <div class="cc-amount">
                <template v-if="c.type === 1"><em>¥</em>{{ Number(c.amount).toFixed(0) }}</template>
                <template v-else>{{ (Number(c.discount) * 10).toFixed(1) }}<em>折</em></template>
              </div>
              <div class="cc-info">
                <div class="cc-name">{{ c.name }}</div>
                <div class="cc-meta">
                  满{{ Number(c.threshold).toFixed(0) }}可用 ·
                  发行 {{ c.totalCount }} 张 · 已领 {{ c.issuedCount }} 张
                  <span class="cc-rate">领取率 {{ c.claimRate }}%</span>
                </div>
              </div>
              <button class="btn small" @click="toggleCoupon(c)">
                {{ c.status === 1 ? '停用' : '启用' }}
              </button>
            </div>
          </div>
          <div class="empty-tip" v-else><p>还没有发布优惠券</p></div>
        </div>
      </div>

      <!-- ============ 限量活动 ============ -->
      <div v-if="tab === 'activity'">
        <div class="sec-block">
          <div class="sb-head">
            <h3>发起限量发售</h3>
            <span class="sb-note">限量数不能超过商品库存</span>
          </div>

          <label class="ff full">
            <span>活动标题</span>
            <input v-model="actForm.title" maxlength="50" placeholder="例如：国潮新品限量首发" />
          </label>

          <label class="ff full">
            <span>选择商品</span>
            <select v-model="actForm.productId">
              <option :value="null">请选择商品</option>
              <option v-for="p in myProducts" :key="p.id" :value="p.id">
                {{ p.name }}（库存 {{ p.stock }}）
              </option>
            </select>
          </label>

          <div class="form-row">
            <label class="ff">
              <span>限量数量</span>
              <input v-model.number="actForm.totalQty" type="number" min="1" max="500" />
            </label>
            <label class="ff">
              <span>活动时长（小时）</span>
              <input v-model.number="actForm.durationHours" type="number" min="1" max="720" />
            </label>
            <button class="btn primary big" :disabled="creatingAct" @click="doCreateAct">
              {{ creatingAct ? '创建中…' : '发起活动' }}
            </button>
          </div>
        </div>

        <div class="sec-block">
          <div class="sb-head"><h3>我的活动</h3></div>
          <div class="act-list" v-if="activities.length">
            <div v-for="a in activities" :key="a.id" class="acard" :class="{ done: a.status === 0 || a.expired }">
              <img class="ac-img" :src="a.cover" alt="" />
              <div class="ac-info">
                <div class="ac-title">{{ a.title }}</div>
                <div class="ac-meta">
                  {{ a.productName }} · 限量 {{ a.totalQty }} 件
                </div>
                <div class="ac-time">截止 {{ fmtTime(a.endAt) }}</div>
              </div>
              <span class="ac-state" :class="(a.status === 0 || a.expired) ? 'over' : 'live'">
                {{ (a.status === 0 || a.expired) ? '已结束' : '进行中' }}
              </span>
              <button v-if="a.status === 1 && !a.expired" class="btn small" @click="doCloseAct(a)">结束</button>
            </div>
          </div>
          <div class="empty-tip" v-else><p>还没有活动</p></div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import {
  getMyShop, getSoldOrders, auditOrder, shipOrder, getPendingAudit,
  getCouponPresets, issueCoupon, getMerchantCoupons, setMerchantCouponStatus,
  getMerchantProducts, createActivity, getMerchantActivities, closeActivity,
  markOrderArrived
} from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')

const tabs = [
  { key: 'orders', label: '订单审核' },
  { key: 'coupons', label: '优惠券' },
  { key: 'activity', label: '限量活动' }
]
const tab = ref('orders')

const shop = ref(null)
const soldOrders = ref([])
const pendingAudit = ref(0)
const coupons = ref([])
const presets = ref([])
const myProducts = ref([])
const activities = ref([])
const issuing = ref(false)
const creatingAct = ref(false)

const couponForm = reactive({ presetKey: 'standard', totalCount: 200, validDays: 30 })
const actForm = reactive({ title: '', productId: null, totalQty: 10, durationHours: 72 })

/** 待发货数量 */
const toShip = computed(() => soldOrders.value.filter(o => o.canShip).length)

/** 待审核的排前面，商家一眼看到要处理的 */
const sortedOrders = computed(() => {
  return [...soldOrders.value].sort((a, b) => {
    const wa = a.canAudit ? 0 : (a.canShip ? 1 : 2)
    const wb = b.canAudit ? 0 : (b.canShip ? 1 : 2)
    if (wa !== wb) return wa - wb
    return b.id - a.id
  })
})

const heroBg = computed(() => {
  const img = shop.value && (shop.value.banner || shop.value.logo)
  return img
    ? { backgroundImage: `url(${img})`, backgroundSize: 'cover', backgroundPosition: 'center', filter: 'blur(20px) brightness(0.4)' }
    : { background: 'linear-gradient(135deg,#1c1713,#0f0c0a)' }
})

function stateText(o) {
  if (o.auditStatus === 0) return '待审核'
  if (o.auditStatus === 2) return '已拒单'
  if (o.status === 0) return '待付款'
  if (o.status === 1) return '待发货'
  if (o.status === 2) return '已发货'
  if (o.status === 3) return '已完成'
  return '未知'
}

function stateClass(o) {
  if (o.auditStatus === 0) return 'urgent'
  if (o.auditStatus === 2) return 'dead'
  if (o.status === 1) return 'todo'
  if (o.status === 2) return 'doing'
  if (o.status === 3) return 'done'
  return ''
}

function hintText(o) {
  if (o.auditStatus === 2) return '已拒单，订单已关闭'
  if (o.status === 0 && o.auditStatus === 1) return '等待买家付款'
  if (o.status === 2) return '已发货，等待买家确认收货'
  if (o.status === 3) return '交易已完成'
  return ''
}

async function load() {
  if (!user.id) { router.push('/login'); return }

  try {
    const s = await getMyShop(user.id)
    shop.value = s.data
  } catch (e) { shop.value = null }

  if (!shop.value) {
    toast.warning('你还不是商家，请先申请开店')
    router.push('/apply-shop')
    return
  }

  try {
    const r = await getSoldOrders(user.id)
    soldOrders.value = r.data || []
  } catch (e) { soldOrders.value = [] }

  try {
    const p = await getPendingAudit(user.id)
    pendingAudit.value = Number(p.data || 0)
  } catch (e) { pendingAudit.value = 0 }

  try {
    const c = await getMerchantCoupons(user.id)
    coupons.value = c.data || []
  } catch (e) { coupons.value = [] }

  try {
    const p = await getCouponPresets()
    presets.value = p.data || []
    if (presets.value.length && !couponForm.presetKey) {
      couponForm.presetKey = presets.value[0].key
    }
  } catch (e) { presets.value = [] }

  try {
    const mp = await getMerchantProducts(user.id)
    myProducts.value = mp.data || []
  } catch (e) { myProducts.value = [] }

  try {
    const a = await getMerchantActivities(user.id)
    activities.value = a.data || []
  } catch (e) { activities.value = [] }
}

function switchTab(k) {
  tab.value = k
}

async function doAudit(o, pass) {
  const tip = pass
    ? '确认接单？接单后买家才能付款'
    : '确认拒单？订单将关闭，库存会退回'
  if (!window.confirm(tip)) return

  let remark = ''
  if (!pass) {
    remark = window.prompt('请填写拒单理由（会展示给买家）', '该商品暂时缺货') || '商家无法履行该订单'
  }

  try {
    const res = await auditOrder(user.id, o.id, pass, remark)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '操作成功')
      await load()
    } else {
      toast.warning(d.message || '操作失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '操作失败')
  }
}

/**
 * 标记运输完成。
 * 本系统没有真实物流对接，运输进度由商家掌握 ——
 * 标记后买家才能签收，这样"签收"才算真正确认收到货。
 */
async function doArrive(o) {
  if (!window.confirm('确认包裹已送达？标记后买家即可签收')) return
  try {
    const res = await markOrderArrived(user.id, o.id)
    if ((res.data || {}).success) {
      toast.success((res.data || {}).message || '已标记运输完成')
      await loadOrders()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '操作失败')
  }
}

async function doShip(o) {
  if (!window.confirm('确认已发货？')) return
  try {
    const res = await shipOrder(user.id, o.id)
    if ((res.data || {}).success) {
      toast.success('发货成功')
      await load()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发货失败')
  }
}

async function doIssue() {
  if (!couponForm.presetKey) { toast.warning('请选择券档位'); return }
  issuing.value = true
  try {
    const res = await issueCoupon({
      ownerId: user.id,
      presetKey: couponForm.presetKey,
      totalCount: couponForm.totalCount,
      validDays: couponForm.validDays
    })
    if ((res.data || {}).success) {
      toast.success('优惠券已发布')
      await load()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发券失败')
  } finally {
    issuing.value = false
  }
}

async function toggleCoupon(c) {
  try {
    const next = c.status === 1 ? 0 : 1
    const res = await setMerchantCouponStatus(user.id, c.id, next)
    if ((res.data || {}).success) {
      toast.success((res.data || {}).message || '操作成功')
      await load()
    }
  } catch (e) {
    toast.warning('操作失败')
  }
}

async function doCreateAct() {
  if (!actForm.title.trim()) { toast.warning('请填写活动标题'); return }
  if (!actForm.productId) { toast.warning('请选择商品'); return }
  creatingAct.value = true
  try {
    const res = await createActivity({
      ownerId: user.id,
      title: actForm.title,
      productId: actForm.productId,
      totalQty: actForm.totalQty,
      durationHours: actForm.durationHours
    })
    if ((res.data || {}).success) {
      toast.success('活动已上线')
      actForm.title = ''
      actForm.productId = null
      await load()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '创建失败')
  } finally {
    creatingAct.value = false
  }
}

async function doCloseAct(a) {
  if (!window.confirm('确认结束该活动？')) return
  try {
    const res = await closeActivity(user.id, a.id)
    if ((res.data || {}).success) {
      toast.success('活动已结束')
      await load()
    }
  } catch (e) {
    toast.warning('操作失败')
  }
}

function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(load)
</script>

<style scoped>
.merchant-returns { display: inline-block; margin-top: 8px; color: var(--acid); }
.merchant-page { min-height: 100vh; background: var(--ink); }

/* 头部 */
.m-hero { position: relative; height: 170px; overflow: hidden; border-bottom: 1px solid var(--line); }
.m-hero-bg { position: absolute; inset: -20px; }
.m-hero-mask { position: absolute; inset: 0; background: linear-gradient(180deg, rgba(15,12,10,0.4), rgba(15,12,10,0.94)); }
.m-hero-inner {
  position: relative; max-width: 1180px; margin: 0 auto; height: 100%;
  padding: 0 24px; display: flex; align-items: center; gap: 20px; flex-wrap: wrap;
}
.m-logo {
  width: 72px; height: 72px; flex-shrink: 0; display: flex; align-items: center;
  justify-content: center; background: var(--ink-3); border: 2px solid var(--acid);
  color: var(--acid); font-family: var(--font-display); font-size: 26px; overflow: hidden;
}
.m-logo img { width: 100%; height: 100%; object-fit: cover; }
.m-meta { flex: 1; min-width: 200px; }
.m-meta h1 {
  font-family: var(--font-display); font-size: 24px; color: var(--text);
  margin: 0; display: flex; align-items: center; gap: 11px; flex-wrap: wrap;
}
.m-tag {
  font-family: var(--font-mono); font-size: 9px; letter-spacing: 0.5px;
  color: var(--acid); border: 1px solid var(--acid); padding: 2px 8px;
}
.m-sub { font-size: 12px; color: var(--text-3); margin: 8px 0 0; }
.m-quick { display: flex; gap: 26px; }
.mq-item { display: flex; flex-direction: column; gap: 4px; align-items: center; }
.mq-num { font-family: var(--font-display); font-size: 22px; color: var(--acid); }
.mq-label { font-size: 10.5px; color: var(--text-4); }

.container { max-width: 1180px; margin: 0 auto; padding: 22px 24px 80px; }

/* 标签 */
.mtabs { display: flex; gap: 4px; border-bottom: 1px solid var(--line); margin-bottom: 20px; }
.mtab {
  position: relative; padding: 11px 24px; background: none; border: none;
  color: var(--text-3); font-size: 13.5px; font-weight: 600; cursor: pointer;
  font-family: inherit; display: flex; align-items: center; gap: 7px;
}
.mtab:hover { color: var(--text); }
.mtab.on { color: var(--acid); }
.mtab.on::after {
  content: ''; position: absolute; left: 12px; right: 12px; bottom: -1px;
  height: 2px; background: var(--acid); box-shadow: 0 0 10px var(--acid-glow);
}
.mtab-badge {
  font-family: var(--font-mono); font-size: 9.5px; background: var(--hot);
  color: #fff; padding: 1px 6px; font-weight: 700;
}

/* 订单卡片 */
.order-list { display: flex; flex-direction: column; gap: 13px; }
.ocard {
  background: var(--ink-3); border: 1px solid var(--line); transition: border-color 0.2s;
}
.ocard.urgent { border-left: 2px solid var(--hot); }
.oc-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 12px 18px; border-bottom: 1px solid var(--line);
}
.oc-left { display: flex; align-items: center; gap: 13px; flex-wrap: wrap; }
.oc-no { font-family: var(--font-mono); font-size: 12px; color: var(--text-2); }
.oc-time { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); }
.oc-state { font-family: var(--font-mono); font-size: 10.5px; padding: 3px 11px; border: 1px solid; }
.oc-state.urgent { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.oc-state.todo { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.oc-state.doing { color: var(--electric); border-color: rgba(123,163,196,0.5); }
.oc-state.done { color: var(--text-3); border-color: var(--line-strong); }
.oc-state.dead { color: var(--text-4); border-color: var(--line); }

.oc-body { display: flex; gap: 20px; padding: 15px 18px; flex-wrap: wrap; }
.oc-items { flex: 1.4; min-width: 220px; display: flex; flex-direction: column; gap: 11px; }
.oc-item { display: flex; gap: 12px; }
.oc-item img { width: 56px; height: 56px; object-fit: cover; background: var(--ink-2); flex-shrink: 0; }
.oi-info { display: flex; flex-direction: column; gap: 5px; justify-content: center; min-width: 0; }
.oi-name { font-size: 13px; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.oi-price { font-family: var(--font-mono); font-size: 11.5px; color: var(--text-3); }

.oc-addr {
  flex: 1; min-width: 220px; padding: 11px 14px;
  background: var(--ink-2); border: 1px solid var(--line);
}
.oa-label { font-family: var(--font-mono); font-size: 9.5px; letter-spacing: 1px; color: var(--text-4); margin-bottom: 7px; }
.oa-name { font-size: 13px; color: var(--text); font-weight: 600; }
.oa-text { font-size: 12px; color: var(--text-3); line-height: 1.6; margin-top: 5px; }
.oa-remark {
  font-size: 11.5px; color: var(--acid); margin-top: 8px; padding-top: 7px;
  border-top: 1px dashed var(--line);
}

.oc-foot {
  display: flex; align-items: center; justify-content: flex-end; gap: 10px;
  padding: 12px 18px; border-top: 1px solid var(--line); flex-wrap: wrap;
}
.oc-amount { margin-right: auto; font-size: 12px; color: var(--text-3); }
.oc-amount em { font-style: normal; font-family: var(--font-display); font-size: 18px; color: var(--acid); margin-left: 6px; }
.foot-hint { font-family: var(--font-mono); font-size: 11px; color: var(--text-4); }

/* 按钮 */
.btn {
  padding: 8px 20px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.18s; white-space: nowrap;
}
.btn:hover { border-color: var(--acid); color: var(--acid); }
.btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.btn.primary:hover { background: #fff; }
.btn.danger { border-color: rgba(194,90,58,0.5); color: var(--hot); }
.btn.danger:hover { background: rgba(194,90,58,0.14); border-color: var(--hot); }
.btn.small { padding: 6px 14px; font-size: 11.5px; }
.btn.big { padding: 11px 30px; }
.btn:disabled { opacity: 0.6; cursor: not-allowed; }

/* 区块 */
.sec-block {
  background: var(--ink-3); border: 1px solid var(--line);
  padding: 20px 22px; margin-bottom: 16px;
}
.sb-head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; margin-bottom: 16px; flex-wrap: wrap; }
.sb-head h3 { font-size: 15px; font-weight: 700; color: var(--text); margin: 0; }
.sb-note { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }

/* 券预设 */
.preset-grid { display: grid; grid-template-columns: repeat(5, 1fr); gap: 10px; margin-bottom: 18px; }
@media (max-width: 900px) { .preset-grid { grid-template-columns: repeat(3, 1fr); } }
.preset {
  padding: 14px 10px; background: transparent; border: 1px solid var(--line-strong);
  cursor: pointer; font-family: inherit; text-align: center; transition: all 0.18s;
}
.preset:hover { border-color: var(--acid); }
.preset.on { background: rgba(217,164,65,0.14); border-color: var(--acid); }
.pr-name { font-size: 14px; font-weight: 700; color: var(--text); }
.preset.on .pr-name { color: var(--acid); }
.pr-desc { font-size: 10.5px; color: var(--text-4); margin-top: 6px; }

.form-row { display: flex; gap: 14px; align-items: flex-end; flex-wrap: wrap; }
.ff { display: flex; flex-direction: column; gap: 7px; min-width: 130px; }
.ff.full { width: 100%; margin-bottom: 14px; min-width: 0; }
.ff span { font-family: var(--font-mono); font-size: 10px; letter-spacing: 1px; color: var(--text-3); }
.ff input, .ff select {
  background: var(--ink-4); border: 1px solid var(--line-strong); color: var(--text);
  padding: 10px 12px; font-size: 13.5px; font-family: inherit; outline: none;
  transition: border-color 0.2s;
}
.ff input:focus, .ff select:focus { border-color: var(--acid); }
.fh { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); }

/* 券列表 */
.coupon-list { display: flex; flex-direction: column; gap: 11px; }
.ccard {
  display: flex; align-items: center; gap: 16px; padding: 13px 16px;
  background: var(--ink-2); border: 1px solid var(--line);
}
.ccard.off { opacity: 0.5; }
.cc-amount {
  font-family: var(--font-display); font-size: 24px; color: var(--acid);
  display: flex; align-items: baseline; gap: 2px; min-width: 70px;
}
.cc-amount em { font-size: 12px; font-style: normal; }
.cc-info { flex: 1; min-width: 0; }
.cc-name { font-size: 13.5px; font-weight: 700; color: var(--text); }
.cc-meta { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); margin-top: 5px; }
.cc-rate { color: var(--acid); margin-left: 8px; }

/* 活动 */
.act-list { display: flex; flex-direction: column; gap: 11px; }
.acard {
  display: flex; align-items: center; gap: 14px; padding: 12px 15px;
  background: var(--ink-2); border: 1px solid var(--line);
}
.acard.done { opacity: 0.55; }
.ac-img { width: 54px; height: 54px; object-fit: cover; flex-shrink: 0; background: var(--ink-3); }
.ac-info { flex: 1; min-width: 0; }
.ac-title { font-size: 13.5px; font-weight: 700; color: var(--text); }
.ac-meta { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-3); margin-top: 5px; }
.ac-time { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); margin-top: 4px; }
.ac-state {
  font-family: var(--font-mono); font-size: 10px; padding: 3px 10px; border: 1px solid; flex-shrink: 0;
}
.ac-state.live { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.ac-state.over { color: var(--text-4); border-color: var(--line); }

.empty-tip { text-align: center; padding: 60px 20px; }
.et-icon { font-size: 34px; color: var(--acid); opacity: 0.4; margin-bottom: 12px; }
.empty-tip p { color: var(--text-4); font-size: 13px; }
</style>
