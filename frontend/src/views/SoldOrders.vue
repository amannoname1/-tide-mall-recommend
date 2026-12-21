<template>
  <div class="so-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <div>
          <span class="page-no">SOLD ORDERS</span>
          <h1 class="page-title">我卖出的</h1>
          <p class="page-sub">别人买了你的商品，在这里发货</p>
        </div>
        <div>
          <RouterLink class="link-btn" to="/returns?seller=1">处理售后 →</RouterLink>
          <button class="link-btn" @click="$router.push('/my-listings')">我的上架 →</button>
        </div>
      </header>

      <!-- 待办提示 -->
      <div class="todo-bar" v-if="pendingShip > 0">
        <span class="tb-icon">!</span>
        <span>有 <em>{{ pendingShip }}</em> 个订单等待你发货</span>
      </div>

      <!-- 订单列表 -->
      <div class="order-list" v-if="list.length">
        <div v-for="o in list" :key="o.id" class="order-card">
          <div class="oc-head">
            <div class="oc-left">
              <span class="oc-no">{{ o.orderNo }}</span>
              <span class="oc-time">{{ fmtTime(o.createdAt) }}</span>
            </div>
            <span class="oc-status" :class="statusClass(o.status)">{{ statusText(o.status) }}</span>
          </div>

          <div class="oc-body">
            <!-- 商品 -->
            <div class="oc-items">
              <div v-for="it in o.items" :key="it.productId" class="oc-item"
                   @click="$router.push('/product/' + it.productId)">
                <img :src="it.image" :alt="it.productName" />
                <div class="oi-info">
                  <div class="oi-name">{{ it.productName }}</div>
                  <div v-if="it.sizeLabel">尺码 {{ it.sizeLabel }}</div>
                  <div class="oi-price">¥{{ it.price }} × {{ it.quantity }}</div>
                </div>
              </div>
            </div>

            <!-- 买家与金额 -->
            <div class="oc-side">
              <div class="side-row">
                <span class="sr-label">买家</span>
                <span class="sr-value">{{ o.buyerName }}</span>
              </div>
              <div class="side-row">
                <span class="sr-label">我的收入</span>
                <span class="sr-value accent">¥{{ o.myAmount }}</span>
              </div>
            </div>
          </div>

          <div class="oc-foot">
            <button class="act" @click="$router.push('/product/' + (o.items[0] && o.items[0].productId))">
              查看商品
            </button>
            <button v-if="o.canShip" class="act primary" :disabled="shipping === o.id"
                    @click="doShip(o)">
              {{ shipping === o.id ? '发货中…' : '确认发货' }}
            </button>
            <span v-if="o.status === 2" class="foot-note">已发货，等待买家确认收货</span>
            <span v-if="o.status === 3" class="foot-note">交易已完成</span>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">◈</div>
        <p>还没有卖出任何商品</p>
        <button class="link-btn" @click="$router.push('/sell')">去发布商品</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getSoldOrders, shipOrder } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')
const list = ref([])
const shipping = ref(null)

const pendingShip = computed(() => list.value.filter(o => o.canShip).length)

async function load() {
  if (!user.id) { router.push('/login'); return }
  try {
    const res = await getSoldOrders(user.id)
    list.value = res.data || []
  } catch (e) {
    list.value = []
  }
}

function statusText(s) {
  return { 0: '待付款', 1: '待发货', 2: '已发货', 3: '已完成', 4: '已取消' }[s] || '未知'
}

function statusClass(s) {
  return { 0: 'wait', 1: 'todo', 2: 'doing', 3: 'done', 4: 'dead' }[s] || ''
}

async function doShip(o) {
  if (!window.confirm('确认已发货？买家会收到发货通知')) return
  shipping.value = o.id
  try {
    const res = await shipOrder(user.id, o.id)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '发货成功')
      await load()
    } else {
      toast.warning(d.message || '发货失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发货失败')
  } finally {
    shipping.value = null
  }
}

function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(load)
</script>

<style scoped>
.so-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 960px; margin: 0 auto; padding: 36px 24px 80px; }

.page-head {
  display: flex; align-items: flex-end; justify-content: space-between;
  gap: 20px; padding-bottom: 20px; border-bottom: 1px solid var(--line);
  margin-bottom: 20px; flex-wrap: wrap;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; letter-spacing: 1px; }
.link-btn {
  padding: 9px 20px; background: transparent; border: 1px solid var(--acid);
  color: var(--acid); font-size: 12.5px; font-weight: 700; cursor: pointer;
  font-family: inherit; transition: all 0.2s;
}
.link-btn:hover { background: var(--acid); color: var(--ink); }

/* 待办提示 */
.todo-bar {
  display: flex; align-items: center; gap: 11px; padding: 13px 18px;
  background: rgba(217,164,65,0.1); border: 1px solid rgba(217,164,65,0.4);
  margin-bottom: 18px; font-size: 13px; color: var(--text-2);
}
.tb-icon {
  width: 19px; height: 19px; flex-shrink: 0; display: flex;
  align-items: center; justify-content: center; background: var(--acid);
  color: var(--ink); font-size: 12px; font-weight: 800;
}
.todo-bar em { font-style: normal; font-family: var(--font-mono); color: var(--acid); font-size: 15px; }

/* 订单卡片 */
.order-list { display: flex; flex-direction: column; gap: 14px; }
.order-card { background: var(--ink-3); border: 1px solid var(--line); }
.oc-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 13px 18px; border-bottom: 1px solid var(--line); gap: 12px;
}
.oc-left { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; }
.oc-no { font-family: var(--font-mono); font-size: 12px; color: var(--text-2); }
.oc-time { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); }
.oc-status {
  font-family: var(--font-mono); font-size: 10.5px; padding: 3px 11px;
  border: 1px solid; flex-shrink: 0;
}
.oc-status.wait { color: var(--text-4); border-color: var(--line-strong); }
.oc-status.todo { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.oc-status.doing { color: var(--electric); border-color: rgba(123,163,196,0.5); }
.oc-status.done { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.oc-status.dead { color: var(--text-4); border-color: var(--line); }

.oc-body { display: flex; gap: 20px; padding: 16px 18px; flex-wrap: wrap; }
.oc-items { flex: 1; min-width: 240px; display: flex; flex-direction: column; gap: 12px; }
.oc-item { display: flex; gap: 13px; cursor: pointer; }
.oc-item img {
  width: 62px; height: 62px; object-fit: cover;
  background: var(--ink-2); flex-shrink: 0;
}
.oi-info { display: flex; flex-direction: column; gap: 6px; justify-content: center; min-width: 0; }
.oi-name {
  font-size: 13.5px; font-weight: 600; color: var(--text);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.oc-item:hover .oi-name { color: var(--acid); }
.oi-price { font-family: var(--font-mono); font-size: 11.5px; color: var(--text-3); }

.oc-side {
  display: flex; flex-direction: column; gap: 11px;
  justify-content: center; flex-shrink: 0; min-width: 130px;
}
.side-row { display: flex; align-items: baseline; gap: 10px; }
.sr-label { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }
.sr-value { font-size: 13px; color: var(--text-2); margin-left: auto; }
.sr-value.accent { color: var(--acid); font-family: var(--font-mono); font-size: 16px; }

.oc-foot {
  display: flex; align-items: center; justify-content: flex-end; gap: 10px;
  padding: 12px 18px; border-top: 1px solid var(--line); flex-wrap: wrap;
}
.act {
  padding: 8px 20px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12px; cursor: pointer; font-family: inherit;
  transition: all 0.18s;
}
.act:hover { border-color: var(--acid); color: var(--acid); }
.act.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.act.primary:hover:not(:disabled) { background: #fff; }
.act:disabled { opacity: 0.6; cursor: not-allowed; }
.foot-note { font-family: var(--font-mono); font-size: 11px; color: var(--text-4); }

.empty { text-align: center; padding: 90px 20px; }
.empty-ico { font-size: 44px; color: var(--acid); opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; margin-bottom: 22px; }
</style>
