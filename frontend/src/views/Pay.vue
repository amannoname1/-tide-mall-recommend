<template>
  <div>
    <NavBar />
    <div class="pay-wrap">
      <!-- 支付成功遮罩 -->
      <transition name="fade">
        <div v-if="paid" class="pay-success-mask">
          <div class="success-box">
            <div class="success-ring">
              <svg viewBox="0 0 52 52" class="checkmark">
                <circle cx="26" cy="26" r="24" fill="none" class="check-circle" />
                <path fill="none" d="M14 27l8 8 16-16" class="check-path" />
              </svg>
            </div>
            <div class="success-title">支付成功</div>
            <div class="success-sub">订单 {{ orderNo }} 已完成支付</div>
            <div class="success-amount">-¥{{ amount.toFixed(2) }}</div>
            <el-button class="goto-btn" @click="$router.replace('/orders')">查看我的订单</el-button>
          </div>
        </div>
      </transition>

      <div class="pay-card">
        <div class="pay-head">
          <div class="pay-title">确认支付</div>
          <div class="order-no">订单号：{{ orderNo }}</div>
        </div>

        <div class="amount-block">
          <div class="amount-label">支付金额</div>
          <div class="amount-value"><span class="yen">¥</span>{{ amount.toFixed(2) }}</div>
          <div class="amount-glow"></div>
        </div>

        <div class="pay-methods">
          <div class="method-title">选择支付方式</div>
          <div
            v-for="m in methods"
            :key="m.type"
            class="method-item"
            :class="{ active: payType === m.type, disabled: m.type === 'balance' && balance < amount }"
            @click="selectMethod(m.type)"
          >
            <span class="method-icon" :style="{ background: m.bg, color: m.color }">{{ m.icon }}</span>
            <div class="method-info">
              <div class="method-name">{{ m.name }}</div>
              <div class="method-desc">{{ m.desc }}</div>
            </div>
            <span v-if="m.type === 'balance'" class="balance-tip">余额 ¥{{ balance.toFixed(2) }}</span>
            <span v-else class="method-tag">沙箱</span>
            <span class="method-radio" :class="{ on: payType === m.type }"></span>
          </div>
          <div v-if="payType === 'balance' && balance < amount" class="balance-warn">
            余额不足，还差 ¥{{ (amount - balance).toFixed(2) }}，请先前往个人中心充值
          </div>
        </div>

        <button class="pay-btn" :disabled="paying || (payType === 'balance' && balance < amount)" @click="doPay">
          <span v-if="!paying">立即支付 ¥{{ amount.toFixed(2) }}</span>
          <span v-else class="paying">支付中<span class="dots"><i>.</i><i>.</i><i>.</i></span></span>
        </button>
        <div class="pay-foot">TIDE PAY · 安全支付 · 本系统为沙箱模拟，不会真实扣款</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { toast } from '../utils/toast'
import NavBar from '../components/NavBar.vue'
import { getOrders, getBalance, payOrder } from '../api'

const route = useRoute()
const user = JSON.parse(localStorage.getItem('user') || 'null')
const orderId = route.params.orderId

const orderNo = ref('')
const amount = ref(0)
const balance = ref(0)
const payType = ref('balance')
const paying = ref(false)
const paid = ref(false)

const methods = [
  { type: 'balance', icon: '¥', name: '账户余额', desc: '使用 TIDE 账户余额支付', bg: 'linear-gradient(135deg,#ff9a3c,var(--hot))', color: '#fff' },
  { type: 'alipay', icon: '支', name: '支付宝', desc: '沙箱模拟 · 推荐支付宝支付', bg: 'linear-gradient(135deg,#1677ff,#36cfc9)', color: '#fff' },
  { type: 'wechat', icon: '微', name: '微信支付', desc: '沙箱模拟 · 扫码/拉起支付', bg: 'linear-gradient(135deg,#07c160,#52c41a)', color: '#fff' }
]

function selectMethod(t) {
  if (t === 'balance' && balance.value < amount.value) return
  payType.value = t
}

async function loadOrder() {
  const res = await getOrders(user.id)
  const order = (res.data || []).find((o) => String(o.id) === String(orderId))
  if (!order) {
    toast.error('订单不存在')
    return
  }
  if (order.status !== 0) {
    toast.warning('该订单已完成支付')
    setTimeout(() => { location.href = '/orders' }, 1200)
    return
  }
  orderNo.value = order.orderNo
  amount.value = Number(order.totalAmount)
}

async function doPay() {
  paying.value = true
  try {
    const res = await payOrder({ userId: user.id, orderId, payType: payType.value })
    if (res.code === 200) {
      balance.value = Number(res.data.balance || balance.value)
      paid.value = true
    }
  } catch (e) {
    toast.error(e.response?.data?.message || '支付失败')
  } finally {
    paying.value = false
  }
}

onMounted(async () => {
  try {
    const b = await getBalance()
    balance.value = Number(b.data)
  } catch (e) { /* 未登录时忽略 */ }
  await loadOrder()
})
</script>

<style scoped>
.pay-wrap {
  min-height: calc(100vh - 60px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 20px 60px;
  background:
    radial-gradient(1200px 600px at 15% -10%, rgba(255, 77, 79, 0.18), transparent 60%),
    radial-gradient(900px 500px at 90% 110%, rgba(255, 138, 43, 0.14), transparent 60%),
    linear-gradient(160deg, #0f0c0a 0%, #17120e 55%, #20150f 100%);
}

.pay-card {
  width: 520px;
  max-width: 94vw;
  border-radius: 24px;
  padding: 34px 36px 28px;
  background: rgba(255, 255, 255, 0.045);
  border: 1px solid rgba(255, 255, 255, 0.09);
  backdrop-filter: blur(18px);
  box-shadow: 0 24px 70px rgba(0, 0, 0, 0.55), inset 0 1px 0 rgba(255, 255, 255, 0.06);
  position: relative;
  overflow: hidden;
}
.pay-card::before {
  content: '';
  position: absolute;
  top: -140px;
  right: -140px;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 77, 79, 0.22), transparent 70%);
  pointer-events: none;
}

.pay-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}
.pay-title {
  color: #fff;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: 1px;
}
.order-no {
  color: rgba(255, 255, 255, 0.45);
  font-size: 12px;
  font-family: 'SF Mono', Consolas, monospace;
}

.amount-block {
  margin: 28px 0 8px;
  text-align: center;
  position: relative;
}
.amount-label {
  color: rgba(255, 255, 255, 0.5);
  font-size: 13px;
  letter-spacing: 4px;
}
.amount-value {
  margin-top: 6px;
  font-family: var(--font-display);
  font-size: 54px;
  line-height: 1.1;
  background: linear-gradient(120deg, var(--acid) 10%, #e8c87a 55%, #b8763c 95%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  font-family: 'SF Pro Display', 'PingFang SC', sans-serif;
}
.yen {
  font-size: 28px;
  margin-right: 4px;
}
.amount-glow {
  margin: 18px auto 0;
  width: 70%;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(255, 77, 79, 0.5), transparent);
}

.pay-methods {
  margin-top: 24px;
}
.method-title {
  color: rgba(255, 255, 255, 0.55);
  font-size: 13px;
  margin-bottom: 12px;
  letter-spacing: 2px;
}
.method-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  margin-bottom: 10px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.08);
  cursor: pointer;
  transition: all 0.25s;
}
.method-item:hover {
  background: rgba(255, 255, 255, 0.09);
  transform: translateX(4px);
}
.method-item.active {
  border-color: rgba(255, 77, 79, 0.7);
  background: rgba(255, 77, 79, 0.1);
  box-shadow: 0 0 22px rgba(255, 77, 79, 0.15), inset 0 0 22px rgba(255, 77, 79, 0.05);
}
.method-item.disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.method-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  font-weight: 800;
  flex-shrink: 0;
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.35);
}
.method-info {
  flex: 1;
}
.method-name {
  color: #fff;
  font-size: 15px;
  font-weight: 600;
}
.method-desc {
  color: rgba(255, 255, 255, 0.4);
  font-size: 12px;
  margin-top: 2px;
}
.balance-tip {
  color: var(--acid);
  font-size: 13px;
  font-weight: 700;
  font-family: 'SF Mono', Consolas, monospace;
}
.method-tag {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.35);
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 4px;
  padding: 1px 6px;
}
.method-radio {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: 2px solid rgba(255, 255, 255, 0.25);
  position: relative;
  flex-shrink: 0;
  transition: all 0.2s;
}
.method-radio.on {
  border-color: var(--hot);
}
.method-radio.on::after {
  content: '';
  position: absolute;
  inset: 3px;
  border-radius: 50%;
  background: var(--hot);
  box-shadow: 0 0 10px rgba(255, 77, 79, 0.8);
}
.balance-warn {
  margin-top: 6px;
  color: #ff7875;
  font-size: 12.5px;
  background: rgba(255, 77, 79, 0.08);
  border-radius: 8px;
  padding: 8px 12px;
}

.pay-btn {
  width: 100%;
  margin-top: 26px;
  padding: 16px 0;
  border: none;
  border-radius: 14px;
  font-size: 17px;
  font-weight: 800;
  letter-spacing: 2px;
  color: #fff;
  background: linear-gradient(120deg, var(--hot), var(--acid) 55%, var(--acid));
  box-shadow: 0 10px 30px rgba(255, 77, 79, 0.4);
  cursor: pointer;
  transition: all 0.25s;
  font-family: inherit;
}
.pay-btn:hover:not(:disabled) {
  transform: translateY(-2px);
  box-shadow: 0 14px 38px rgba(255, 77, 79, 0.55);
}
.pay-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.paying {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}
.dots i {
  font-style: normal;
  animation: blink 1.2s infinite;
}
.dots i:nth-child(2) { animation-delay: 0.2s; }
.dots i:nth-child(3) { animation-delay: 0.4s; }
@keyframes blink {
  0%, 60%, 100% { opacity: 0.2; }
  30% { opacity: 1; }
}
.pay-foot {
  margin-top: 16px;
  text-align: center;
  color: rgba(255, 255, 255, 0.28);
  font-size: 11.5px;
  letter-spacing: 1px;
}

/* 支付成功 */
.pay-success-mask {
  position: fixed;
  inset: 0;
  z-index: 999;
  background: rgba(8, 8, 12, 0.85);
  backdrop-filter: blur(14px);
  display: flex;
  align-items: center;
  justify-content: center;
}
.success-box {
  text-align: center;
  animation: pop 0.5s cubic-bezier(0.34, 1.56, 0.64, 1);
}
@keyframes pop {
  from { transform: scale(0.7); opacity: 0; }
  to { transform: scale(1); opacity: 1; }
}
.success-ring {
  width: 110px;
  height: 110px;
  margin: 0 auto 26px;
  position: relative;
}
.checkmark {
  width: 100%;
  height: 100%;
}
.check-circle {
  stroke: rgba(255, 255, 255, 0.12);
  stroke-width: 2;
}
.check-path {
  stroke: #d9a441;
  stroke-width: 4;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-dasharray: 48;
  stroke-dashoffset: 48;
  animation: draw 0.55s ease-out 0.15s forwards;
  filter: drop-shadow(0 0 10px rgba(45, 217, 122, 0.8));
}
@keyframes draw {
  to { stroke-dashoffset: 0; }
}
.success-title {
  color: #fff;
  font-size: 26px;
  font-weight: 800;
  letter-spacing: 2px;
}
.success-sub {
  color: rgba(255, 255, 255, 0.5);
  font-size: 13px;
  margin-top: 10px;
}
.success-amount {
  margin: 16px 0 30px;
  font-size: 30px;
  font-weight: 900;
  background: linear-gradient(120deg, #d9a441, #e8c87a);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.goto-btn {
  width: 220px;
  padding: 14px 0;
  border-radius: 12px;
  background: linear-gradient(120deg, var(--hot), var(--acid));
  border: none;
  color: #fff;
  font-weight: 700;
  font-size: 15px;
  letter-spacing: 1px;
  box-shadow: 0 10px 28px rgba(255, 77, 79, 0.4);
}
.goto-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 14px 36px rgba(255, 77, 79, 0.55);
}
.fade-enter-active, .fade-leave-active { transition: opacity 0.3s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
