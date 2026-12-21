<template>
  <div class="center-page">
    <NavBar />

    <!-- ============ 头部：用户信息 ============ -->
    <div class="hero">
      <div class="hero-grid"></div>
      <div class="hero-inner">
        <div class="avatar">{{ (user.nickname || user.username || 'T')[0].toUpperCase() }}</div>
        <div class="hero-meta">
          <div class="hero-name">
            {{ user.nickname || user.username }}
            <span class="role-tag" :class="user.role === 1 ? 'admin' : (user.role === 2 ? 'merchant' : 'normal')">
              {{ user.role === 1 ? '管理员' : (user.role === 2 ? '商家' : 'Lv.' + level) }}
            </span>
          </div>
          <div class="hero-sub">
            <span>@{{ user.username }}</span>
            <span class="dot">·</span>
            <span>信誉良好</span>
          </div>
          <div class="hero-stats">
            <span><em>{{ stats.favorites }}</em> 收藏</span>
            <span><em>{{ stats.orders }}</em> 订单</span>
            <span><em>{{ stats.coupons }}</em> 优惠券</span>
            <span><em>{{ stats.posts }}</em> 动态</span>
          </div>
        </div>
        <button class="edit-btn" @click="openBody">编辑资料</button>
      </div>
    </div>

    <div class="container">
      <!-- ============ 订单概览 ============ -->
      <section class="panel">
        <div class="panel-head">
          <h3>我的订单</h3>
          <button class="more" @click="$router.push('/orders')">全部订单 →</button>
        </div>
        <div class="order-grid">
          <button v-for="o in orderEntries" :key="o.key" class="order-cell" @click="goOrders(o)">
            <span class="oc-icon">{{ o.icon }}</span>
            <span class="oc-label">{{ o.label }}</span>
            <span class="oc-count" v-if="o.count > 0">{{ o.count }}</span>
          </button>
        </div>
      </section>

      <!-- ============ 商家中心入口（仅商家可见） ============ -->
      <section class="panel merchant-panel" v-if="user.role === 2">
        <div class="panel-head">
          <h3>我的店铺</h3>
        </div>
        <button class="merchant-cta" @click="$router.push('/merchant')">
          <span class="mc-icon">◆</span>
          <span class="mc-text">
            <span class="mc-title">进入商家中心</span>
            <span class="mc-sub">审核订单 · 发优惠券 · 办限量活动</span>
          </span>
          <span class="mc-arrow">→</span>
        </button>
      </section>

      <!-- ============ 我出售（上架入口） ============ -->
      <section class="panel sell-panel">
        <div class="panel-head">
          <h3>我出售</h3>
          <button class="more" @click="$router.push('/my-listings')">管理全部 →</button>
        </div>

        <button class="sell-cta" @click="$router.push('/sell')">
          <span class="sc-icon">+</span>
          <span class="sc-text">
            <span class="sc-title">发布商品出售</span>
            <span class="sc-sub">填写完整信息即可上架，发布后立刻可被购买</span>
          </span>
          <span class="sc-arrow">→</span>
        </button>

        <!-- 卖家订单入口：有待发货时高亮提醒 -->
        <button class="sold-link" @click="$router.push('/sold-orders')">
          <span>我卖出的订单</span>
          <span v-if="pendingShip > 0" class="sl-badge">{{ pendingShip }} 待发货</span>
          <span v-else class="sl-arrow">→</span>
        </button>

        <!-- 商家账号入口：个人卖家和商家看到的状态不同 -->
        <button v-if="user.role === 2" class="sold-link merchant-link"
                @click="$router.push('/merchant')">
          <span>商家账号 · 商家中心</span>
          <span class="sl-arrow">→</span>
        </button>
        <button v-else-if="user.role === 0" class="sold-link apply-link"
                @click="$router.push('/apply-shop')">
          <span>申请商家账号</span>
          <span class="sl-hint">审核通过后可用商家后台</span>
        </button>

        <div class="mini-list sell-mini" v-if="myListings.length">
          <div v-for="it in myListings.slice(0, 3)" :key="it.id" class="mini-item"
               @click="$router.push('/product/' + it.id)">
            <img :src="it.image" alt="" />
            <div class="mi-info">
              <div class="mi-name">{{ it.name }}</div>
              <div class="mi-price">
                ¥{{ it.price }}
                <span class="mi-state" :class="it.isSoldOut ? 'sold' : (it.status === 0 ? 'off' : 'on')">
                  {{ it.isSoldOut ? '已售罄' : (it.status === 0 ? '已下架' : '在售') }}
                </span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- ============ 我的收藏 / 我的交易 ============ -->
      <div class="row-3">
        <section class="panel">
          <div class="panel-head">
            <h3>我的收藏</h3>
            <button class="more" @click="$router.push('/favorites')">全部 →</button>
          </div>
          <div class="mini-list" v-if="recentFavorites.length">
            <!-- 注意：收藏接口返回的是商品对象本身（name/image/price），
                 不是 favorite 包装对象，字段名要对准 -->
            <div v-for="f in recentFavorites" :key="f.id" class="mini-item"
                 @click="$router.push('/product/' + f.id)">
              <img :src="f.image" alt="" />
              <div class="mi-info">
                <div class="mi-name">{{ f.name }}</div>
                <div class="mi-price">¥{{ f.price }}</div>
              </div>
            </div>
          </div>
          <div class="panel-empty" v-else>还没有收藏，去逛逛吧</div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h3>我的交易</h3>
            <button class="more" @click="$router.push('/my-trade')">全部 →</button>
          </div>
          <div class="trade-stats">
            <div class="ts-item">
              <span class="ts-num">{{ stats.asks }}</span>
              <span class="ts-label">求购中</span>
            </div>
            <div class="ts-item">
              <span class="ts-num">{{ stats.listings }}</span>
              <span class="ts-label">挂单中</span>
            </div>
          </div>
          <div class="panel-empty" v-if="!stats.asks && !stats.listings">
            暂无求购或挂单记录
          </div>
        </section>

        <!-- 钱包 -->
        <section class="panel wallet">
          <div class="panel-head">
            <h3>我的钱包</h3>
          </div>
          <div class="wallet-balance">
            <span class="wb-label">账户余额</span>
            <div class="wb-value"><span class="yen">¥</span>{{ balance.toFixed(2) }}</div>
          </div>
          <button class="recharge-btn" @click="openRecharge">立即充值</button>
        </section>
      </div>

      <!-- ============ 尺码档案（重点） ============ -->
      <section class="panel size-panel">
        <div class="panel-head">
          <h3>我的尺码档案</h3>
          <button class="more" @click="openBody">编辑 →</button>
        </div>

        <div class="body-summary" v-if="bodyInfo.height || bodyInfo.weight">
          <div class="bs-item">
            <span class="bs-label">身高</span>
            <span class="bs-value">{{ bodyInfo.height || '—' }}<em>cm</em></span>
          </div>
          <div class="bs-item">
            <span class="bs-label">体重</span>
            <span class="bs-value">{{ bodyInfo.weight || '—' }}<em>kg</em></span>
          </div>
          <div class="bs-item">
            <span class="bs-label">体型</span>
            <span class="bs-value">{{ bodyInfo.bodyType || '未设置' }}</span>
          </div>
          <div class="bs-item">
            <span class="bs-label">推荐尺码</span>
            <span class="bs-value accent">{{ sizeAdvice }}</span>
          </div>
        </div>
        <div class="panel-empty" v-else>
          完善身高体重后，商品详情页会自动推荐适合你的尺码
        </div>

        <p class="size-note">
          尺码档案保存在你的账号里，浏览任意商品时系统会自动算出推荐尺码，
          并标注是否精确匹配。
        </p>
      </section>

      <!-- ============ 优惠券 ============ -->
      <section class="panel">
        <div class="panel-head">
          <h3>优惠券</h3>
          <button class="more" @click="$router.push('/my-coupons')">全部 →</button>
        </div>
        <div class="coupon-row" v-if="coupons.length">
          <div v-for="c in coupons.slice(0, 3)" :key="c.id" class="cp-card" @click="$router.push('/my-coupons')">
            <div class="cp-amount">
              <template v-if="c.type === 1"><span class="cur">¥</span>{{ Number(c.amount).toFixed(0) }}</template>
              <template v-else>{{ (Number(c.discount) * 10).toFixed(1) }}<span class="unit">折</span></template>
            </div>
            <div class="cp-info">
              <div class="cp-threshold" v-if="Number(c.threshold) > 0">满{{ Number(c.threshold).toFixed(0) }}可用</div>
              <div class="cp-threshold" v-else>无门槛</div>
              <div class="cp-expire">{{ String(c.expireAt).slice(0, 10) }} 到期</div>
            </div>
          </div>
          <button v-if="stats.coupons > 3" class="cp-more" @click="$router.push('/my-coupons')">
            +{{ stats.coupons - 3 }}
          </button>
        </div>
        <div class="panel-empty" v-else>
          还没有优惠券，<button class="link" @click="$router.push('/coupons')">去领券中心</button>
        </div>
      </section>

      <!-- ============ 我的动态 ============ -->
      <section class="panel" v-if="stats.posts > 0">
        <div class="panel-head">
          <h3>我的晒物</h3>
          <button class="more" @click="$router.push('/feed')">全部 →</button>
        </div>
        <div class="post-strip">
          <!-- 动态的图片字段是 images（可能逗号分隔），这里取第一张 -->
          <div v-for="p in posts.slice(0, 4)" :key="p.id" class="ps-item"
               @click="$router.push('/feed')">
            <img :src="firstImage(p)" alt="" />
            <span class="ps-likes">♥ {{ p.likeCount }}</span>
          </div>
        </div>
      </section>

      <!-- ============ 潮流偏好 ============ -->
      <section class="panel">
        <div class="panel-head">
          <h3>我的潮流偏好</h3>
          <span class="panel-note">影响个性化推荐结果</span>
        </div>
        <div class="style-tags">
          <button v-for="s in styles" :key="s" class="style-tag"
                  :class="{ on: styleTags.includes(s) }"
                  @click="toggleStyle(s)">{{ s }}</button>
        </div>
        <button class="save-btn" @click="savePreference">保存偏好</button>
      </section>

      <!-- ============ 快捷入口 ============ -->
      <section class="panel">
        <div class="panel-head"><h3>更多服务</h3></div>
        <div class="quick-grid">
          <button v-for="q in quickLinks" :key="q.path" class="quick-cell"
                  @click="$router.push(q.path)">
            <span class="q-icon">{{ q.icon }}</span>
            <span class="q-label">{{ q.label }}</span>
          </button>
        </div>
      </section>
    </div>

    <!-- ============ 编辑身体数据弹窗 ============ -->
    <transition name="fade">
      <div v-if="bodyModal" class="modal-mask" @click.self="bodyModal = false">
        <div class="modal">
          <header class="modal-head">
            <h3>编辑尺码档案</h3>
            <button class="modal-close" @click="bodyModal = false">×</button>
          </header>
          <div class="modal-body">
            <p class="modal-tip">填写后，浏览商品时系统会自动为你推荐尺码</p>

            <label class="field">
              <span class="field-label">身高 (cm)</span>
              <input v-model.number="bodyForm.height" class="field-input" type="number"
                     min="120" max="230" placeholder="例如 175" />
            </label>

            <label class="field">
              <span class="field-label">体重 (kg)</span>
              <input v-model.number="bodyForm.weight" class="field-input" type="number"
                     min="30" max="200" placeholder="例如 68" />
            </label>

            <div class="field">
              <span class="field-label">体型</span>
              <div class="body-picker">
                <button v-for="b in ['偏瘦', '标准', '偏壮']" :key="b" class="bp-btn"
                        :class="{ on: bodyForm.bodyType === b }"
                        @click="bodyForm.bodyType = b">{{ b }}</button>
              </div>
            </div>

            <!-- 实时预览推荐结果 -->
            <div class="body-preview" v-if="bodyForm.height && bodyForm.weight">
              <span class="bp-icon">◎</span>
              <div>
                <div class="bp-main">
                  上衣建议 <strong>{{ previewSize }}</strong>
                </div>
                <div class="bp-sub">基于身高体重与体型综合计算</div>
              </div>
            </div>

            <div class="modal-actions">
              <button class="act-btn" @click="bodyModal = false">取消</button>
              <button class="act-btn primary" :disabled="saving" @click="saveBody">
                {{ saving ? '保存中…' : '保存' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>

    <!-- ============ 充值弹窗 ============ -->
    <transition name="fade">
      <div v-if="rechargeModal" class="modal-mask" @click.self="rechargeModal = false">
        <div class="modal small">
          <header class="modal-head">
            <h3>账户充值</h3>
            <button class="modal-close" @click="rechargeModal = false">×</button>
          </header>
          <div class="modal-body">
            <div class="amount-chips">
              <button v-for="a in [100, 500, 1000, 2000]" :key="a" class="ac-btn"
                      :class="{ on: rechargeAmount === a }"
                      @click="rechargeAmount = a">¥{{ a }}</button>
            </div>
            <label class="field">
              <span class="field-label">自定义金额</span>
              <input v-model.number="rechargeAmount" class="field-input" type="number" min="1" />
            </label>
            <div class="modal-actions">
              <button class="act-btn" @click="rechargeModal = false">取消</button>
              <button class="act-btn primary" :disabled="recharging" @click="doRecharge">
                {{ recharging ? '充值中…' : '确认充值' }}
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
import {
  getUserInfo, getBalance, recharge, updatePreference, updateBody,
  getFavorites, getOrders, getMyCoupons, getMyPosts, getMyReviews,
  getMyAsks, getMyListings, getMyProducts, getSizeRecommend, getSoldOrders
} from '../api'

const router = useRouter()
const user = ref(JSON.parse(localStorage.getItem('user') || '{}'))

const styles = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']
const styleTags = ref([])
const balance = ref(0)

const favorites = ref([])
const orders = ref([])
const coupons = ref([])
const posts = ref([])
const reviews = ref([])
const asks = ref([])
const listings = ref([])
/** 我上架出售的商品 */
const myListings = ref([])
/** 我卖出的订单（卖家视角） */
const soldOrders = ref([])

/** 待发货数量：个人中心醒目标记，提醒卖家尽快处理 */
const pendingShip = computed(() => soldOrders.value.filter(o => o.canShip).length)

const bodyInfo = reactive({ height: null, weight: null, bodyType: '' })
const bodyModal = ref(false)
const bodyForm = reactive({ height: null, weight: null, bodyType: '' })
const saving = ref(false)

const rechargeModal = ref(false)
const rechargeAmount = ref(500)
const recharging = ref(false)

// ---- 统计 ----
const stats = computed(() => {
  const activeOrders = orders.value.filter(o => o.status !== 4)
  return {
    favorites: favorites.value.length,
    orders: activeOrders.length,
    coupons: coupons.value.length,
    posts: posts.value.length,
    reviews: reviews.value.length,
    asks: asks.value.filter(a => a.status === 0).length,
    listings: listings.value.filter(l => l.status === 1).length
  }
})

const recentFavorites = computed(() => favorites.value.slice(0, 3))

/** 订单状态入口（与订单页状态码对应） */
const orderEntries = computed(() => [
  { key: 'pay', icon: '💳', label: '待付款', status: 0,
    count: orders.value.filter(o => o.status === 0).length },
  { key: 'ship', icon: '📦', label: '待发货', status: 1,
    count: orders.value.filter(o => o.status === 1).length },
  { key: 'recv', icon: '🚚', label: '待收货', status: 2,
    count: orders.value.filter(o => o.status === 2).length },
  { key: 'review', icon: '✎', label: '待评价', status: 3,
    count: orders.value.filter(o => o.status === 3).length - reviews.value.length },
  { key: 'all', icon: '📋', label: '全部', status: null,
    count: orders.value.length }
])

function goOrders(entry) {
  router.push('/orders')
}

/** 动态图片字段是 images（逗号分隔），取第一张 */
function firstImage(p) {
  if (!p) return ''
  if (p.images) return String(p.images).split(',')[0]
  return p.productImage || ''
}

/** 等级：按订单数粗略计算，纯展示用 */
const level = computed(() => Math.min(Math.floor(stats.value.orders / 3) + 1, 9))

/** 尺码建议（用上衣基准商品计算） */
const sizeAdvice = ref('—')
const previewSize = ref('—')

const quickLinks = [
  { icon: '🎁', label: '领券中心', path: '/coupons' },
  { icon: '✦', label: '晒物社区', path: '/feed' },
  { icon: '◆', label: '鉴定验真', path: '/cert' },
  { icon: '🎟', label: '消息中心', path: '/messages' },
  { icon: '◈', label: 'AI 助手', path: '/ai' },
  { icon: '👥', label: '好友聊天', path: '/chat' }
]

function toggleStyle(s) {
  const i = styleTags.value.indexOf(s)
  if (i >= 0) styleTags.value.splice(i, 1)
  else styleTags.value.push(s)
}

async function savePreference() {
  await updatePreference({ styleTags: styleTags.value.join(',') })
  user.value.styleTags = styleTags.value.join(',')
  localStorage.setItem('user', JSON.stringify(user.value))
  toast.success('偏好已保存，推荐将更精准')
}

function openBody() {
  bodyForm.height = bodyInfo.height
  bodyForm.weight = bodyInfo.weight
  bodyForm.bodyType = bodyInfo.bodyType
  bodyModal.value = true
  updatePreview()
}

/** 本地预览：用上衣典型区间粗算，避免每次输入都请求接口 */
function updatePreview() {
  const h = bodyForm.height
  const w = bodyForm.weight
  if (!h || !w) { previewSize.value = '—'; return }
  let s = 'M'
  if (w < 55 && h < 168) s = 'S'
  else if (w < 63 && h < 176) s = 'M'
  else if (w < 74 && h < 183) s = 'L'
  else if (w < 86) s = 'XL'
  else s = '2XL'
  if (bodyForm.bodyType === '偏壮') {
    const up = { S: 'M', M: 'L', L: 'XL', XL: '2XL', '2XL': '2XL' }
    s = up[s] || s
  } else if (bodyForm.bodyType === '偏瘦') {
    const down = { S: 'S', M: 'S', L: 'M', XL: 'L', '2XL': 'XL' }
    s = down[s] || s
  }
  previewSize.value = s
}

async function saveBody() {
  if (!bodyForm.height || !bodyForm.weight) {
    toast.warning('请填写身高和体重')
    return
  }
  saving.value = true
  try {
    await updateBody({
      height: bodyForm.height,
      weight: bodyForm.weight,
      bodyType: bodyForm.bodyType
    })
    bodyInfo.height = bodyForm.height
    bodyInfo.weight = bodyForm.weight
    bodyInfo.bodyType = bodyForm.bodyType
    bodyModal.value = false
    toast.success('尺码档案已保存，商品页会自动推荐尺码')
    await loadSizeAdvice()
  } catch (e) {
    toast.warning(e?.response?.data?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

/**
 * 用真实商品计算推荐尺码，作为档案展示用。
 * 取商品 1（上衣类）作为基准。
 */
async function loadSizeAdvice() {
  if (!bodyInfo.height || !bodyInfo.weight) { sizeAdvice.value = '未设置'; return }
  try {
    const res = await getSizeRecommend(1, {
      height: bodyInfo.height,
      weight: bodyInfo.weight,
      bodyType: bodyInfo.bodyType || undefined
    })
    sizeAdvice.value = (res.data && res.data.recommended) || '—'
  } catch (e) {
    sizeAdvice.value = '—'
  }
}

function openRecharge() {
  rechargeAmount.value = 500
  rechargeModal.value = true
}

async function doRecharge() {
  if (!rechargeAmount.value || rechargeAmount.value <= 0) {
    toast.warning('请输入有效金额')
    return
  }
  recharging.value = true
  try {
    const res = await recharge(rechargeAmount.value)
    balance.value = Number(res.data || 0)
    rechargeModal.value = false
    toast.success('充值成功')
  } catch (e) {
    toast.warning('充值失败')
  } finally {
    recharging.value = false
  }
}

/** 并发加载所有板块数据，任一失败不影响其他 */
async function loadAll() {
  const uid = user.value.id
  if (!uid) { router.push('/login'); return }

  // 用户信息（拿到最新的身高体重）
  try {
    const res = await getUserInfo()
    if (res.data) {
      user.value = { ...user.value, ...res.data }
      localStorage.setItem('user', JSON.stringify(user.value))
      bodyInfo.height = res.data.height
      bodyInfo.weight = res.data.weight
      bodyInfo.bodyType = res.data.bodyType
      if (res.data.styleTags) {
        styleTags.value = res.data.styleTags.split(',').filter(Boolean)
      }
    }
  } catch (e) { /* 忽略 */ }

  // 每个板块独立 try/catch：任一接口失败都不能让整页白屏
  const safe = (fn) => fn().catch(err => {
    console.warn('[profile] 加载失败', err)
  })

  await Promise.all([
    safe(async () => { const r = await getBalance(); balance.value = Number(r.data || 0) }),
    safe(async () => { const r = await getFavorites(uid); favorites.value = r.data || [] }),
    safe(async () => { const r = await getOrders(uid); orders.value = r.data || [] }),
    safe(async () => { const r = await getMyCoupons(uid, 0); coupons.value = r.data || [] }),
    safe(async () => { const r = await getMyPosts(uid); posts.value = r.data || [] }),
    safe(async () => { const r = await getMyReviews(uid); reviews.value = r.data || [] }),
    safe(async () => { const r = await getMyAsks(uid); asks.value = r.data || [] }),
    safe(async () => { const r = await getMyListings(uid); listings.value = r.data || [] }),
    safe(async () => { const r = await getMyProducts(uid); myListings.value = r.data || [] }),
    safe(async () => { const r = await getSoldOrders(uid); soldOrders.value = r.data || [] })
  ])

  try { await loadSizeAdvice() } catch (e) { /* 忽略 */ }
}

onMounted(loadAll)
</script>

<style scoped>
.center-page { min-height: 100vh; background: var(--ink); }

/* ===== 头部 Hero ===== */
.hero {
  position: relative;
  background: linear-gradient(135deg, #1c1713 0%, #0f0c0a 60%);
  border-bottom: 1px solid var(--line);
  overflow: hidden;
}
.hero-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255,255,255,0.03) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255,255,255,0.03) 1px, transparent 1px);
  background-size: 44px 44px;
  pointer-events: none;
}
.hero-inner {
  position: relative;
  max-width: 1180px;
  margin: 0 auto;
  padding: 30px 24px 32px;
  display: flex;
  align-items: center;
  gap: 22px;
  flex-wrap: wrap;
}
.avatar {
  width: 78px; height: 78px;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  border: 2px solid var(--acid);
  color: var(--acid);
  font-family: var(--font-display);
  font-size: 32px;
  flex-shrink: 0;
}
.hero-meta { flex: 1; min-width: 220px; }
.hero-name {
  font-family: var(--font-display);
  font-size: 24px;
  color: var(--text);
  display: flex;
  align-items: center;
  gap: 11px;
  flex-wrap: wrap;
}
.role-tag {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.5px;
  padding: 2px 9px;
  border: 1px solid;
}
.role-tag.normal { color: var(--acid); border-color: rgba(217,164,65,0.45); }
.role-tag.admin { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.role-tag.merchant { color: var(--acid); border-color: var(--acid); background: rgba(217,164,65,0.14); }
.hero-sub {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 7px;
  display: flex;
  gap: 7px;
}
.dot { color: var(--text-4); }
.hero-stats {
  display: flex;
  gap: 22px;
  margin-top: 14px;
  flex-wrap: wrap;
}
.hero-stats span {
  font-size: 12px;
  color: var(--text-3);
}
.hero-stats em {
  font-style: normal;
  font-family: var(--font-display);
  font-size: 17px;
  color: var(--acid);
  margin-right: 4px;
}
.edit-btn {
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
.edit-btn:hover { background: var(--acid); color: var(--ink); }

/* ===== 通用面板 ===== */
.container {
  max-width: 1180px;
  margin: 0 auto;
  padding: 24px 24px 80px;
}
.panel {
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 20px 22px;
  margin-bottom: 16px;
}
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}
.panel-head h3 {
  font-size: 15px;
  font-weight: 700;
  color: var(--text);
  margin: 0;
}
.panel-note {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-4);
  letter-spacing: 0.5px;
}
.more {
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  transition: color 0.2s;
}
.more:hover { color: var(--acid); }
.panel-empty {
  font-size: 12.5px;
  color: var(--text-4);
  padding: 14px 0;
}
.link {
  background: none;
  border: none;
  color: var(--acid);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  text-decoration: underline;
  text-underline-offset: 3px;
}

/* ===== 订单入口 ===== */
.order-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
}
@media (max-width: 700px) { .order-grid { grid-template-columns: repeat(3, 1fr); } }
.order-cell {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 8px;
  background: transparent;
  border: 1px solid var(--line);
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.order-cell:hover {
  border-color: var(--acid);
  background: rgba(217,164,65,0.05);
}
.oc-icon { font-size: 22px; line-height: 1; }
.oc-label { font-size: 12.5px; color: var(--text-2); }
.oc-count {
  position: absolute;
  top: 8px;
  right: 8px;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  background: var(--hot);
  color: #fff;
  font-family: var(--font-mono);
  font-size: 9.5px;
  line-height: 17px;
  text-align: center;
  font-weight: 700;
}

/* ===== 三列 ===== */
.row-3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}
@media (max-width: 900px) { .row-3 { grid-template-columns: 1fr; } }
.row-3 .panel { margin-bottom: 0; }

.mini-list { display: flex; flex-direction: column; gap: 10px; }
.mini-item {
  display: flex;
  align-items: center;
  gap: 11px;
  cursor: pointer;
}
.mini-item img {
  width: 44px; height: 44px;
  object-fit: cover;
  background: var(--ink-2);
  flex-shrink: 0;
}
.mi-info { flex: 1; min-width: 0; }
.mi-name {
  font-size: 12.5px;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.mi-price {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--acid);
  margin-top: 3px;
}

.trade-stats { display: flex; gap: 30px; padding: 6px 0 12px; }
.ts-item { display: flex; flex-direction: column; gap: 5px; }
.ts-num {
  font-family: var(--font-display);
  font-size: 26px;
  color: var(--acid);
}
.ts-label { font-size: 11.5px; color: var(--text-3); }

/* 钱包 */
.wallet { display: flex; flex-direction: column; }
.wb-label {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1px;
  color: var(--text-4);
}
.wb-value {
  font-family: var(--font-display);
  font-size: 32px;
  color: var(--text);
  margin: 8px 0 16px;
}
.wb-value .yen { font-size: 17px; color: var(--text-3); margin-right: 3px; }
.recharge-btn {
  margin-top: auto;
  padding: 10px;
  background: var(--acid);
  border: none;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 800;
  cursor: pointer;
  font-family: inherit;
  transition: background 0.2s;
}
.recharge-btn:hover { background: #fff; }

/* ===== 我出售 ===== */
.sell-panel { border-left: 2px solid var(--acid); }
.sell-cta {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 18px;
  background: rgba(217, 164, 65, 0.07);
  border: 1px dashed rgba(217, 164, 65, 0.45);
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  transition: all 0.2s;
}
.sell-cta:hover {
  background: rgba(217, 164, 65, 0.14);
  border-style: solid;
  border-color: var(--acid);
}
.sc-icon {
  width: 34px; height: 34px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 19px; font-weight: 300; line-height: 1;
}
.sc-text { flex: 1; display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.sc-title { font-size: 13.5px; font-weight: 700; color: var(--acid); }
.sc-sub { font-size: 11.5px; color: var(--text-3); }
.sc-arrow { color: var(--acid); font-size: 16px; flex-shrink: 0; }
.sell-mini { margin-top: 14px; }

/* 卖家订单入口 */
.sold-link {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  padding: 12px 18px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.sold-link:hover { border-color: var(--acid); color: var(--acid); }
.sl-arrow { color: var(--acid); }
.sl-badge {
  font-family: var(--font-mono);
  font-size: 10.5px;
  padding: 3px 10px;
  background: var(--hot);
  color: #fff;
  font-weight: 700;
}

/* 上架商品的在售状态标记 */
.mi-state {
  font-family: var(--font-mono);
  font-size: 9.5px;
  padding: 1px 6px;
  margin-left: 6px;
  border: 1px solid;
}
.mi-state.on { color: var(--acid); border-color: rgba(217, 164, 65, 0.4); }
.mi-state.sold { color: var(--text-4); border-color: var(--line); }
.mi-state.off { color: var(--hot); border-color: rgba(194, 90, 58, 0.4); }

/* ===== 尺码档案 ===== */
.size-panel { border-left: 2px solid var(--acid); }
.body-summary {
  display: flex;
  gap: 40px;
  flex-wrap: wrap;
  padding: 6px 0 4px;
}
.bs-item { display: flex; flex-direction: column; gap: 6px; }
.bs-label {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1px;
  color: var(--text-4);
}
.bs-value {
  font-size: 19px;
  font-weight: 700;
  color: var(--text);
}
.bs-value em {
  font-style: normal;
  font-size: 11px;
  color: var(--text-4);
  margin-left: 3px;
}
.bs-value.accent { color: var(--acid); font-family: var(--font-mono); }
.size-note {
  font-size: 11.5px;
  color: var(--text-4);
  line-height: 1.7;
  margin: 16px 0 0;
  padding-top: 12px;
  border-top: 1px solid var(--line);
}

/* ===== 优惠券 ===== */
.coupon-row { display: flex; gap: 12px; flex-wrap: wrap; }
.cp-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 16px;
  background: rgba(217,164,65,0.07);
  border: 1px solid rgba(217,164,65,0.28);
  cursor: pointer;
  transition: all 0.2s;
}
.cp-card:hover { border-color: var(--acid); }
.cp-amount {
  font-family: var(--font-display);
  font-size: 22px;
  color: var(--acid);
  display: flex;
  align-items: baseline;
  gap: 2px;
}
.cp-amount .cur { font-size: 12px; }
.cp-amount .unit { font-size: 11px; }
.cp-info { display: flex; flex-direction: column; gap: 3px; }
.cp-threshold { font-size: 11.5px; color: var(--text-2); }
.cp-expire { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); }
.cp-more {
  padding: 11px 16px;
  background: transparent;
  border: 1px dashed var(--line-strong);
  color: var(--text-3);
  font-family: var(--font-mono);
  font-size: 12px;
  cursor: pointer;
}
.cp-more:hover { border-color: var(--acid); color: var(--acid); }

/* ===== 动态条 ===== */
.post-strip { display: flex; gap: 12px; flex-wrap: wrap; }
.ps-item {
  position: relative;
  width: 96px; height: 96px;
  cursor: pointer;
  overflow: hidden;
  background: var(--ink-2);
}
.ps-item img { width: 100%; height: 100%; object-fit: cover; transition: transform 0.3s; }
.ps-item:hover img { transform: scale(1.06); }
.ps-likes {
  position: absolute;
  bottom: 0; left: 0; right: 0;
  padding: 3px 6px;
  background: linear-gradient(transparent, rgba(0,0,0,0.82));
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: #fff;
  text-align: right;
}

/* ===== 风格标签 ===== */
.style-tags { display: flex; gap: 9px; flex-wrap: wrap; margin-bottom: 16px; }
.style-tag {
  padding: 8px 18px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.style-tag:hover { border-color: var(--acid); color: var(--acid); }
.style-tag.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}
.save-btn {
  padding: 9px 24px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.save-btn:hover { background: var(--acid); color: var(--ink); }

/* ===== 快捷入口 ===== */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 10px;
}
@media (max-width: 800px) { .quick-grid { grid-template-columns: repeat(3, 1fr); } }
.quick-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 15px 6px;
  background: transparent;
  border: 1px solid var(--line);
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.quick-cell:hover { border-color: var(--acid); background: rgba(217,164,65,0.05); }
.q-icon { font-size: 19px; color: var(--acid); line-height: 1; }
.q-label { font-size: 12px; color: var(--text-2); }

/* ===== 弹窗 ===== */
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(4,4,6,0.86);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: 20px;
}
.modal {
  width: 440px;
  max-width: 100%;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
  max-height: 90vh;
  overflow-y: auto;
}
.modal.small { width: 380px; }
.modal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 17px 22px;
  border-bottom: 1px solid var(--line);
}
.modal-head h3 {
  font-family: var(--font-display);
  font-size: 16px;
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
.modal-tip {
  font-size: 12px;
  color: var(--text-3);
  margin: 0 0 18px;
  line-height: 1.6;
}
.field { display: block; margin-bottom: 16px; }
.field-label {
  display: block;
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 1px;
  color: var(--text-3);
  margin-bottom: 8px;
}
.field-input {
  width: 100%;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 11px 13px;
  font-size: 14px;
  outline: none;
  font-family: inherit;
  box-sizing: border-box;
  transition: border-color 0.2s;
}
.field-input:focus { border-color: var(--acid); }

.body-picker { display: flex; gap: 9px; }
.bp-btn {
  flex: 1;
  padding: 10px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.bp-btn:hover { border-color: var(--acid); color: var(--acid); }
.bp-btn.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }

.body-preview {
  display: flex;
  gap: 12px;
  padding: 13px 15px;
  background: rgba(217,164,65,0.09);
  border: 1px solid rgba(217,164,65,0.3);
  margin-bottom: 4px;
}
.bp-icon { color: var(--acid); font-size: 16px; }
.bp-main { font-size: 13px; color: var(--text-2); }
.bp-main strong {
  color: var(--acid);
  font-family: var(--font-mono);
  font-size: 17px;
  margin-left: 3px;
}
.bp-sub { font-size: 11px; color: var(--text-4); margin-top: 4px; }

.amount-chips { display: flex; gap: 9px; margin-bottom: 16px; }
.ac-btn {
  flex: 1;
  padding: 11px 0;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-family: var(--font-mono);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.18s;
}
.ac-btn:hover { border-color: var(--acid); color: var(--acid); }
.ac-btn.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}
.act-btn {
  padding: 9px 20px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.act-btn:hover { border-color: var(--acid); color: var(--acid); }
.act-btn.primary {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}
.act-btn.primary:hover { background: #fff; }
.act-btn:disabled { opacity: 0.6; cursor: not-allowed; }

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

/* ===== 商家中心入口 ===== */
.merchant-panel { border-left: 2px solid var(--acid); }
.merchant-cta {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 20px;
  background: linear-gradient(90deg, rgba(217,164,65,0.16), rgba(217,164,65,0.04));
  border: 1px solid rgba(217,164,65,0.45);
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  transition: all 0.2s;
}
.merchant-cta:hover {
  background: linear-gradient(90deg, rgba(217,164,65,0.26), rgba(217,164,65,0.08));
  border-color: var(--acid);
}
.mc-icon {
  width: 40px; height: 40px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--acid); color: var(--ink);
  font-size: 18px;
}
.mc-text { flex: 1; display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.mc-title { font-size: 14.5px; font-weight: 700; color: var(--acid); }
.mc-sub { font-size: 11.5px; color: var(--text-3); }
.mc-arrow { color: var(--acid); font-size: 17px; flex-shrink: 0; }

/* ===== 商家账号入口（我出售区块内） ===== */
.sold-link.merchant-link {
  border-left: 2px solid var(--acid);
  background: rgba(217, 164, 65, 0.06);
}
.sold-link.merchant-link > span:first-child {
  color: var(--acid);
  font-weight: 700;
}
.sold-link.apply-link > span:first-child { color: var(--text-2); }
.sl-hint {
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
}
</style>