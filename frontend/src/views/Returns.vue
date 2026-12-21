<template>
  <div>
    <NavBar />
    <main class="returns">
      <header>
        <div><h1>退货与退款</h1><RouterLink to="/orders">返回我的订单 ↗</RouterLink></div>
        <nav aria-label="售后视图">
          <RouterLink to="/returns" :class="{ current: !seller }">我的申请</RouterLink>
          <RouterLink to="/returns?seller=1" :class="{ current: seller }">处理售后</RouterLink>
        </nav>
      </header>
      <form v-if="availableItems.length" class="return-form" @submit.prevent="submitRequest">
        <h2>申请退货</h2>
        <label>选择订单商品
          <select v-model="itemId" required>
            <option value="" disabled>请选择</option>
            <option v-for="item in availableItems" :key="item.id" :value="item.id">
              {{ item.productName }}{{ item.sizeLabel ? ' · ' + item.sizeLabel + ' 码' : '' }} ×{{ item.quantity }}
            </option>
          </select>
        </label>
        <label>退货原因 <textarea v-model="reason" required maxlength="300" rows="3"></textarea></label>
        <button :disabled="busy">提交申请</button>
      </form>
      <p v-if="loading" role="status">正在加载售后记录…</p>
      <p v-else-if="failed" role="status">售后记录加载失败。<button @click="load">重试</button></p>
      <p v-else-if="!cases.length">暂无售后记录</p>
      <article v-for="entry in cases" :key="entry.id" class="return-card">
        <div class="card-title"><h2>{{ entry.productName }}{{ entry.sizeLabel ? ' · ' + entry.sizeLabel + ' 码' : '' }}</h2>
          <strong>{{ statusLabels[entry.status] }}</strong></div>
        <p>订单 {{ entry.orderNo }}</p>
        <p>申请原因　{{ entry.reason }}</p>
        <p v-if="entry.decision">{{ entry.status === 'rejected' ? '拒绝原因' : '退货收件信息' }}　{{ entry.decision }}</p>
        <p v-if="entry.trackingNo">运单号　{{ entry.trackingNo }}</p>
        <p v-if="entry.refundAmount != null">已退回商城余额 ¥{{ entry.refundAmount }}</p>
        <div class="return-actions">
          <template v-if="seller && entry.status === 'requested'">
            <button @click="edit(entry, 'approve')">同意退货</button>
            <button @click="edit(entry, 'reject')">拒绝申请</button>
          </template>
          <button v-if="!seller && entry.status === 'approved'" @click="edit(entry, 'ship')">填写退货运单</button>
          <button v-if="seller && entry.status === 'shipped'" @click="edit(entry, 'refund')">确认收件并退款</button>
        </div>
      </article>
      <el-dialog v-model="dialog.open" :title="dialogLabels[dialog.type]" width="min(480px, 92vw)">
        <form class="return-form" @submit.prevent="submitAction">
          <p v-if="dialog.type === 'refund'">确认已收到退货后，将按原订单实付金额分摊退款。</p>
          <label v-else>{{ detailLabels[dialog.type] }}
            <textarea v-model="dialog.detail" required :maxlength="dialog.type === 'ship' ? 80 : 300" rows="3"></textarea>
          </label>
          <button :disabled="busy">确认提交</button>
        </form>
      </el-dialog>
    </main>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { getOrderItems, getOrderReturns, requestOrderReturn, updateOrderReturn } from '../api'
import { toast } from '../utils/toast'

const route = useRoute()
const seller = computed(() => route.query.seller === '1')
const cases = ref([])
const items = ref([])
const itemId = ref('')
const reason = ref('')
const loading = ref(false)
const failed = ref(false)
const busy = ref(false)
const dialog = reactive({ open: false, id: null, type: '', detail: '' })
const statusLabels = { requested: '待审核', approved: '待寄回', rejected: '申请未通过', shipped: '已寄回', refunded: '退款完成' }
const dialogLabels = { approve: '同意退货', reject: '拒绝申请', ship: '填写退货运单', refund: '确认退款' }
const detailLabels = { approve: '退货地址与收件信息', reject: '拒绝原因', ship: '运单号' }
const availableItems = computed(() => items.value.filter(item => !cases.value.some(entry => entry.itemId === item.id)))
let requestVersion = 0

async function load() {
  const version = ++requestVersion
  const order = route.query.order
  items.value = []
  cases.value = []
  failed.value = false
  loading.value = true
  try {
    const [returns, orderItems] = await Promise.all([
      getOrderReturns(seller.value),
      !seller.value && /^\d+$/.test(String(order || '')) ? getOrderItems(order) : null
    ])
    if (version !== requestVersion) return
    cases.value = returns.data || []
    items.value = orderItems?.data || []
  } catch {
    if (version === requestVersion) failed.value = true
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

async function submitRequest() {
  if (busy.value) return
  busy.value = true
  try {
    await requestOrderReturn(itemId.value, reason.value)
    itemId.value = ''
    reason.value = ''
    toast.success('已提交退货申请')
    await load()
  } catch {
    // 请求拦截器显示失败原因。
  } finally {
    busy.value = false
  }
}

function edit(entry, type) {
  Object.assign(dialog, { open: true, id: entry.id, type, detail: '' })
}

async function submitAction() {
  if (busy.value) return
  busy.value = true
  try {
    await updateOrderReturn(dialog.id, dialog.type, dialog.detail)
    dialog.open = false
    await load()
  } catch {
    // 请求拦截器显示失败原因。
  } finally {
    busy.value = false
  }
}

watch(() => route.fullPath, load, { immediate: true })
</script>

<style scoped>
.returns { width: min(calc(100% - 32px), 940px); margin: 26px auto; }
header, .card-title { display: flex; justify-content: space-between; flex-wrap: wrap; align-items: center; gap: 12px; }
header nav, .return-actions { display: flex; flex-wrap: wrap; gap: 12px; }
header a { color: var(--text); text-decoration-color: var(--acid); text-underline-offset: 4px; }
header a.current, .card-title strong { color: var(--acid); }
.return-card, .return-form { border: 1px solid var(--line); padding: 16px; margin-top: 16px; background: var(--ink-3); }
.return-card h2, .return-form h2 { margin: 0; font-size: 18px; }
.return-card p { margin: 8px 0; overflow-wrap: anywhere; }
.return-form, .return-form label { display: grid; gap: 10px; }
.return-form input, .return-form select, .return-form textarea { width: 100%; padding: 9px; color: var(--text); background: var(--ink); border: 1px solid var(--line); }
.returns button { justify-self: start; padding: 8px 12px; font: inherit; cursor: pointer; background: var(--acid); color: #181411; border: 0; }
</style>
