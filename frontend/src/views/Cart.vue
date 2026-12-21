<template>
  <div>
    <NavBar />
    <div class="cart-page">
      <h2>我的购物车</h2>
      <el-card v-if="items.length" shadow="never">
        <el-table :data="items" style="width: 100%">
          <el-table-column label="商品" min-width="300">
            <template #default="{ row }">
              <div class="goods-cell">
                <el-image :src="row.productImage" fit="cover" class="goods-img">
                  <template #error><div class="img-error">TIDE</div></template>
                </el-image>
                <div>
                  <div class="goods-name">{{ row.productName }}</div>
                  <div v-if="row.sizeLabel" class="goods-style">尺码 {{ row.sizeLabel }}</div>
                  <RouterLink v-else-if="!row.stock" :to="'/product/' + row.productId">查看库存或重新选码 ↗</RouterLink>
                  <div class="goods-style">{{ row.styleTag }}</div>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="单价" width="120">
            <template #default="{ row }">¥{{ row.price }}</template>
          </el-table-column>
          <el-table-column label="数量" width="150">
            <template #default="{ row }">
              <!--
                之前用 :model-value 单向绑定，没有监听变更事件，
                点 +/- 后值会立刻被 Vue 重置回去，表现为"数量改不了"。
                这里改为 :model-value + @change 显式写回，并把库存作为硬上限。
              -->
              <el-input-number
                :model-value="row.quantity"
                :min="1"
                :max="Math.max(row.stock, 1)"
                size="small"
                controls-position="right"
                @change="(v) => onQtyChange(row, v)"
              />
            </template>
          </el-table-column>
          <el-table-column label="小计" width="120">
            <template #default="{ row }">¥{{ (row.price * row.quantity).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button text type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="checkout-bar">
          <!-- 收货地址：下单必填，商家据此发货 -->
          <div class="addr-row">
            <span class="ar-label">收货地址</span>
            <div class="ar-list" v-if="addresses.length">
              <button
                v-for="a in addresses"
                :key="a.id"
                class="ar-item"
                :class="{ on: selectedAddress === a.id }"
                @click="selectedAddress = a.id"
              >
                <span class="ar-name">{{ a.receiver }}</span>
                <span class="ar-phone">{{ a.phone }}</span>
                <span class="ar-detail">
                  {{ a.province }}{{ a.city }}{{ a.district }}{{ a.detail }}
                </span>
                <span class="ar-default" v-if="a.isDefault === 1">默认</span>
              </button>
            </div>
            <button class="ar-add" @click="openAddrModal">
              {{ addresses.length ? '+ 新增地址' : '请先添加收货地址' }}
            </button>
          </div>

          <!-- 买家留言 -->
          <div class="remark-row" v-if="addresses.length">
            <span class="ar-label">买家留言</span>
            <input v-model="buyerRemark" class="rm-input" maxlength="100"
                   placeholder="选填，例如：请工作日送达" />
          </div>

          <!-- 优惠券选择 -->
          <div class="coupon-row" v-if="availableCoupons.length">
            <span class="cr-label">优惠券</span>
            <div class="cr-list">
              <button
                class="cr-item"
                :class="{ on: selectedCoupon === null }"
                @click="pickCoupon(null)"
              >不使用</button>
              <button
                v-for="c in availableCoupons"
                :key="c.id"
                class="cr-item"
                :class="{ on: selectedCoupon === c.id, disabled: !c.usable }"
                :disabled="!c.usable"
                @click="pickCoupon(c.id)"
              >
                <template v-if="c.usable">
                  减¥{{ Number(c.discountAmount).toFixed(0) }}
                </template>
                <template v-else>
                  {{ c.reason }}
                </template>
              </button>
            </div>
          </div>

          <div class="total-row">
            <div class="total">
              <template v-if="discountAmount > 0">
                原价 <s>¥{{ totalPrice.toFixed(2) }}</s>
                优惠 <span class="disc">-¥{{ discountAmount.toFixed(2) }}</span>
              </template>
              <span class="total-label">应付</span>
              <span class="total-price">¥{{ payable.toFixed(2) }}</span>
            </div>
            <button class="checkout-btn" @click="checkout">去结算</button>
          </div>
        </div>
      </el-card>
        <!-- 购物车空：下面推荐商品，别让页面空着 -->
        <div v-else class="empty-cart">
          <el-empty description="购物车还是空的，去逛逛吧">
            <button class="checkout-btn" @click="$router.push('/products')">去逛逛</button>
          </el-empty>
        </div>

        <!-- 猜你喜欢：买过就推荐相似商品，没买过推荐热门 -->
        <section class="rec-section" v-if="!items.length && recList.length">
          <div class="rec-head">
            <h3>{{ recIsPersonal ? '根据你的购买推荐' : '热门商品推荐' }}</h3>
            <span class="rec-sub">
              {{ recIsPersonal ? '和买过的商品风格相近' : '大家都爱买，先看看' }}
            </span>
          </div>
          <div class="rec-grid">
            <div v-for="p in recList" :key="p.id" class="rec-card"
                 @click="$router.push('/product/' + p.id)">
              <div class="rc-img"><img :src="p.image" :alt="p.name" loading="lazy" /></div>
              <div class="rc-name">{{ p.name }}</div>
              <div class="rc-price">¥{{ p.price }}</div>
            </div>
          </div>
        </section>
    </div>

    <!-- ============ 新增地址弹窗（放在根节点下，不能嵌进表格插槽） ============ -->
    <transition name="fade">
      <div v-if="addrModal" class="addr-mask" @click.self="addrModal = false">
        <div class="addr-modal">
          <header class="am-head">
            <h3>新增收货地址</h3>
            <button class="am-close" @click="addrModal = false">×</button>
          </header>
          <div class="am-body">
            <div class="am-row">
              <label class="am-field">
                <span>收货人 <em>*</em></span>
                <input v-model="addrForm.receiver" maxlength="20" placeholder="姓名" />
              </label>
              <label class="am-field">
                <span>手机号 <em>*</em></span>
                <input v-model="addrForm.phone" maxlength="11" placeholder="11 位手机号" />
              </label>
            </div>
            <div class="am-row three">
              <label class="am-field">
                <span>省 <em>*</em></span>
                <input v-model="addrForm.province" maxlength="20" placeholder="广东省" />
              </label>
              <label class="am-field">
                <span>市 <em>*</em></span>
                <input v-model="addrForm.city" maxlength="20" placeholder="广州市" />
              </label>
              <label class="am-field">
                <span>区 <em>*</em></span>
                <input v-model="addrForm.district" maxlength="20" placeholder="天河区" />
              </label>
            </div>
            <label class="am-field full">
              <span>详细地址 <em>*</em></span>
              <input v-model="addrForm.detail" maxlength="100" placeholder="街道、门牌号、楼层等" />
            </label>
            <div class="am-actions">
              <button class="am-btn" @click="addrModal = false">取消</button>
              <button class="am-btn primary" :disabled="savingAddr" @click="saveAddr">
                {{ savingAddr ? '保存中…' : '保存并使用' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { toast } from '../utils/toast'
import NavBar from '../components/NavBar.vue'
import { getCart, removeCart, createOrder, getAvailableCoupons, updateCartQuantity,
  getAddressList, createAddress, getOrders, getOrderItems, getByStyle,
  getHotRecommend } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || 'null')
const items = ref([])
// 优惠券
const availableCoupons = ref([])
const selectedCoupon = ref(null)

// 收货地址：下单必填，商家审核时据此确认能否送达
const addresses = ref([])
const selectedAddress = ref(null)
const buyerRemark = ref('')
const addrModal = ref(false)
const savingAddr = ref(false)
const addrForm = reactive({
  receiver: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 1
})

const totalPrice = computed(() =>
  items.value.reduce((sum, item) => sum + item.price * item.quantity, 0)
)

/** 当前选中券能减多少 */
const discountAmount = computed(() => {
  if (selectedCoupon.value === null) return 0
  const c = availableCoupons.value.find(x => x.id === selectedCoupon.value)
  return c && c.usable ? Number(c.discountAmount) : 0
})

/** 应付金额，最低 0.01（与后端口径一致） */
const payable = computed(() => Math.max(totalPrice.value - discountAmount.value, 0.01))

/**
 * 加载可用券。
 * 金额变化后需要重新拉取——因为券的可用性依赖订单金额（满减门槛）。
 */
async function loadCoupons() {
  if (!items.value.length) {
    availableCoupons.value = []
    return
  }
  try {
    const res = await getAvailableCoupons(user.id, totalPrice.value.toFixed(2))
    availableCoupons.value = res.data || []
    // 如果之前选的券现在不可用了，自动取消选择
    if (selectedCoupon.value !== null) {
      const cur = availableCoupons.value.find(c => c.id === selectedCoupon.value)
      if (!cur || !cur.usable) selectedCoupon.value = null
    }
  } catch (e) {
    availableCoupons.value = []
  }
}

function pickCoupon(id) {
  selectedCoupon.value = id
}

async function load() {
  const res = await getCart(user.id)
  items.value = res.data
  await Promise.all([loadCoupons(), loadAddresses()])
  // 购物车为空时加载推荐，避免页面空着没内容
  if (!items.value.length) {
    loadRecommend()
  }
}

/**
 * 加载收货地址，并自动选中默认地址。
 * 没有默认地址时选第一个，减少用户操作。
 */
async function loadAddresses() {
  try {
    const res = await getAddressList(user.id)
    addresses.value = res.data || []
    if (addresses.value.length && !selectedAddress.value) {
      const def = addresses.value.find(a => a.isDefault === 1)
      selectedAddress.value = def ? def.id : addresses.value[0].id
    }
  } catch (e) {
    addresses.value = []
  }
}

function openAddrModal() {
  addrForm.receiver = ''
  addrForm.phone = ''
  addrForm.province = ''
  addrForm.city = ''
  addrForm.district = ''
  addrForm.detail = ''
  addrModal.value = true
}

/**
 * 保存地址并立即选中，用户不需要二次操作。
 */
async function saveAddr() {
  if (!addrForm.receiver.trim()) { toast.warning('请填写收货人'); return }
  if (!/^1[3-9]\d{9}$/.test(addrForm.phone.trim())) { toast.warning('手机号格式不正确'); return }
  if (!addrForm.province.trim() || !addrForm.city.trim() || !addrForm.district.trim()) {
    toast.warning('请填写省市区'); return
  }
  if (addrForm.detail.trim().length < 5) { toast.warning('详细地址至少 5 个字'); return }

  savingAddr.value = true
  try {
    const res = await createAddress({ userId: user.id, ...addrForm })
    const newId = res.data && res.data.id
    addrModal.value = false
    toast.success('地址已保存')
    await loadAddresses()
    if (newId) selectedAddress.value = newId
  } catch (e) {
    toast.warning(e?.response?.data?.message || '保存失败')
  } finally {
    savingAddr.value = false
  }
}

async function remove(row) {
  await removeCart(user.id, row.id)
  toast.success('已删除')
  // 同步本地数量
  const local = JSON.parse(localStorage.getItem('cart_' + user.id) || '[]')
  localStorage.setItem('cart_' + user.id, JSON.stringify(local.filter(i => i.id !== row.productId)))
  load()
}

/**
 * 购物车数量变更。
 *
 * 三个要点：
 * 1. 立刻更新本地显示，保证"点了就有反应"；
 * 2. 超过库存时给出明确提示并夹到上限（而不是静默失败）；
 * 3. 输入有防抖，避免连续点 + 时发一堆请求。
 */
function onQtyChange(row, val) {
  let qty = Number(val)
  if (!qty || Number.isNaN(qty)) qty = 1
  qty = Math.floor(qty)

  // 库存上限校验：这是视频里反馈"加入购物车数量过多没提示"的问题
  const maxStock = Number(row.stock) || 0
  if (maxStock > 0 && qty > maxStock) {
    toast.warning(`库存仅剩 ${maxStock} 件，已为你调整为 ${maxStock}`)
    qty = maxStock
  }
  if (qty < 1) qty = 1

  row.quantity = qty
  scheduleSync(row)
}

/** 同一行商品的同步定时器，防抖 350ms */
const syncTimers = new Map()

function scheduleSync(row) {
  const key = row.id
  if (syncTimers.has(key)) clearTimeout(syncTimers.get(key))
  const timer = setTimeout(async () => {
    syncTimers.delete(key)
    try {
      // 用"覆盖数量"接口，而不是 add 的累加语义
      await updateCartQuantity(user.id, row.id, row.quantity)
    } catch (e) {
      const msg = e?.response?.data?.message || '数量同步失败，请刷新重试'
      toast.warning(msg)
      // 服务端拒绝时以服务端数据为准，避免界面与后端不一致
      load()
    }
  }, 350)
  syncTimers.set(key, timer)
}

async function checkout() {
  // 地址是硬性前置条件：没有地址商家无法发货
  if (!addresses.value.length) {
    toast.warning('请先添加收货地址')
    openAddrModal()
    return
  }
  if (!selectedAddress.value) {
    toast.warning('请选择收货地址')
    return
  }

  await ElMessageBox.confirm(
    '提交订单后请完成支付，商家收到通知后会尽快接单发货。确认提交订单？',
    '结算确认',
    { type: 'warning' }
  )

  try {
    const res = await createOrder({
      userId: user.id,
      userCouponId: selectedCoupon.value,
      addressId: selectedAddress.value,
      buyerRemark: buyerRemark.value
    })
    if (res.code === 200) {
      localStorage.removeItem('cart_' + user.id)
      toast.success('下单成功，请完成支付')
      // 先付款后接单：直接去支付页
      router.push('/pay/' + res.data)
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '下单失败')
  }
}

// ==================== 空购物车推荐 ====================
const recList = ref([])
/** 是否基于购买历史做的个性化推荐 */
const recIsPersonal = ref(false)

/**
 * 加载推荐商品。
 *
 * 策略：
 *   1. 有购买历史 → 找出买过的商品，取同风格的其他商品做"相似推荐"；
 *   2. 没有购买历史 → 退回热门商品。
 */
async function loadRecommend() {
  try {
    const orderRes = await getOrders(user.id)
    const orders = orderRes.data || []
    const finished = orders.filter(o => o.status === 3 || o.status === 2 || o.status === 1)

    if (finished.length) {
      // 收集买过的商品 id
      const boughtIds = new Set()
      const styles = new Set()
      for (const o of finished.slice(0, 8)) {
        try {
          const itRes = await getOrderItems(o.id)
          for (const it of (itRes.data || [])) {
            boughtIds.add(it.productId)
            if (it.styleTag) styles.add(it.styleTag)
          }
        } catch (e) { /* 忽略 */ }
      }

      if (styles.size) {
        // 按买过的风格取商品，排除已买过的
        const picked = []
        for (const st of styles) {
          try {
            const res = await getByStyle(st, 8)
            for (const p of (res.data || [])) {
              if (!boughtIds.has(p.id) && !picked.some(x => x.id === p.id)) picked.push(p)
              if (picked.length >= 8) break
            }
          } catch (e) { /* 忽略 */ }
          if (picked.length >= 8) break
        }
        if (picked.length) {
          recList.value = picked.slice(0, 8)
          recIsPersonal.value = true
          return
        }
      }
    }

    // 没买过 / 没匹配到 → 热门商品
    const hot = await getHotRecommend(8)
    // /recommend/hot 返回的是 {product:{...}} 嵌套结构，统一拍平成商品对象
    recList.value = (hot.data || [])
      .map(x => (x && x.product) ? x.product : x)
      .filter(x => x && x.id && x.image)
      .slice(0, 8)
    recIsPersonal.value = false
  } catch (e) {
    recList.value = []
  }
}

onMounted(load)
</script>

<style scoped>
.cart-page {
  max-width: 1100px;
  margin: 30px auto;
  padding: 0 20px;
}
.cart-page h2 {
  margin-bottom: 20px;
}
.goods-cell {
  display: flex;
  align-items: center;
  gap: 14px;
}
.goods-img {
  width: 64px;
  height: 64px;
  border-radius: 8px;
}
.img-error {
  width: 64px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--ink-2);
  color: var(--text-3);
}
.goods-name {
  font-weight: 600;
}
.goods-style {
  font-size: 12px;
  color: var(--hot);
  margin-top: 4px;
}
.checkout-bar {
  padding-top: 20px;
  border-top: 1px solid var(--line);
  margin-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* ===== 优惠券选择 ===== */
.coupon-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px 0;
  border-bottom: 1px dashed var(--line);
}
.cr-label {
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 1px;
  color: var(--text-3);
  flex-shrink: 0;
  padding-top: 9px;
}
.cr-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.cr-item {
  padding: 8px 15px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  font-family: inherit;
  cursor: pointer;
  transition: all 0.18s;
  white-space: nowrap;
}
.cr-item:hover:not(:disabled) {
  border-color: var(--acid);
  color: var(--acid);
}
.cr-item.on {
  background: rgba(217, 164, 65, 0.14);
  border-color: var(--acid);
  color: var(--acid);
  font-weight: 700;
}
/* 不可用的券：灰掉且光标禁用，并直接显示原因（如"差¥49可用"） */
.cr-item.disabled {
  border-style: dashed;
  color: var(--text-4);
  cursor: not-allowed;
  font-size: 11.5px;
}

/* ===== 金额区 ===== */
.total-row {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 20px;
}
.total {
  font-size: 14px;
  color: var(--text-2);
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}
.total s {
  color: var(--text-4);
  font-size: 13px;
}
.disc {
  color: var(--acid);
  font-family: var(--font-mono);
  font-size: 13px;
}
.total-label {
  color: var(--text-3);
  font-size: 13px;
}
.total-price {
  color: var(--acid);
  font-family: var(--font-display);
  font-size: 26px;
}

/* 结算按钮：统一主题色，替换 Element 默认蓝 */
.checkout-btn {
  padding: 12px 34px;
  background: var(--acid);
  border: none;
  color: var(--ink);
  font-size: 14px;
  font-weight: 800;
  letter-spacing: 1px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.checkout-btn:hover {
  background: #fff;
  box-shadow: 0 0 0 1px var(--acid), 0 8px 24px var(--acid-glow);
}

/* ===== 收货地址 ===== */
.addr-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px 0;
  border-bottom: 1px dashed var(--line);
}
.ar-label {
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 1px;
  color: var(--text-3);
  flex-shrink: 0;
  padding-top: 10px;
  min-width: 56px;
}
.ar-list { flex: 1; display: flex; flex-direction: column; gap: 8px; }
.ar-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 14px;
  background: transparent;
  border: 1px solid var(--line-strong);
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  transition: all 0.18s;
  flex-wrap: wrap;
}
.ar-item:hover { border-color: var(--acid); }
.ar-item.on {
  background: rgba(217, 164, 65, 0.1);
  border-color: var(--acid);
}
.ar-name { font-size: 13px; font-weight: 700; color: var(--text); }
.ar-phone { font-family: var(--font-mono); font-size: 12px; color: var(--text-2); }
.ar-detail {
  font-size: 12px;
  color: var(--text-3);
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ar-default {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--ink);
  background: var(--acid);
  padding: 1px 7px;
  flex-shrink: 0;
}
.ar-add {
  flex-shrink: 0;
  padding: 10px 18px;
  background: transparent;
  border: 1px dashed var(--line-strong);
  color: var(--text-3);
  font-size: 12px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
  white-space: nowrap;
}
.ar-add:hover { border-color: var(--acid); color: var(--acid); border-style: solid; }

/* 买家留言 */
.remark-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
  border-bottom: 1px dashed var(--line);
}
.remark-row .ar-label { padding-top: 0; }
.rm-input {
  flex: 1;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 9px 13px;
  font-size: 13px;
  outline: none;
  font-family: inherit;
}
.rm-input:focus { border-color: var(--acid); }

/* 地址弹窗 */
.addr-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(4, 4, 6, 0.86);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.addr-modal {
  width: 560px;
  max-width: 100%;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
}
.am-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 22px;
  border-bottom: 1px solid var(--line);
}
.am-head h3 { font-family: var(--font-display); font-size: 16px; margin: 0; color: var(--text); }
.am-close { background: none; border: none; color: var(--text-3); font-size: 22px; cursor: pointer; line-height: 1; }
.am-close:hover { color: var(--hot); }
.am-body { padding: 20px 22px 22px; }
.am-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 14px; }
.am-row.three { grid-template-columns: repeat(3, 1fr); }
@media (max-width: 560px) { .am-row, .am-row.three { grid-template-columns: 1fr; } }
.am-field { display: flex; flex-direction: column; gap: 7px; }
.am-field.full { width: 100%; }
.am-field span { font-family: var(--font-mono); font-size: 10px; letter-spacing: 1px; color: var(--text-3); }
.am-field span em { color: var(--hot); font-style: normal; }
.am-field input {
  width: 100%;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 10px 12px;
  font-size: 13.5px;
  outline: none;
  font-family: inherit;
  box-sizing: border-box;
  transition: border-color 0.2s;
}
.am-field input:focus { border-color: var(--acid); }
.am-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}
.am-btn {
  padding: 9px 22px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.am-btn:hover { border-color: var(--acid); color: var(--acid); }
.am-btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.am-btn.primary:hover { background: #fff; }
.am-btn:disabled { opacity: 0.6; cursor: not-allowed; }

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

/* ===== 空购物车推荐 ===== */
.rec-section {
  margin-top: 34px;
  padding-top: 26px;
  border-top: 1px solid var(--line);
}
.rec-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}
.rec-head h3 {
  font-family: var(--font-display);
  font-size: 18px;
  color: var(--text);
  margin: 0;
}
.rec-sub {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-4);
}
.rec-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 12px;
}
.rec-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.2s;
  overflow: hidden;
}
.rec-card:hover {
  border-color: var(--acid);
  transform: translateY(-2px);
}
.rc-img { aspect-ratio: 1; background: var(--ink-2); overflow: hidden; }
.rc-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.rc-name {
  font-size: 12px;
  color: var(--text-2);
  padding: 9px 11px 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.rc-price {
  font-family: var(--font-display);
  font-size: 15px;
  color: var(--acid);
  padding: 6px 11px 12px;
}
</style>
