<template>
  <div class="ml-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <div>
          <span class="page-no">MY LISTINGS</span>
          <h1 class="page-title">我的上架</h1>
          <p class="page-sub">管理你出售的商品</p>
        </div>
        <button class="sell-btn" @click="$router.push('/sell')">+ 发布商品</button>
      </header>

      <!-- 统计 -->
      <div class="stat-row" v-if="list.length">
        <div class="st-item">
          <span class="st-num">{{ list.length }}</span>
          <span class="st-label">全部</span>
        </div>
        <div class="st-item">
          <span class="st-num">{{ countBy('on') }}</span>
          <span class="st-label">在售</span>
        </div>
        <div class="st-item">
          <span class="st-num">{{ countBy('sold') }}</span>
          <span class="st-label">已售罄</span>
        </div>
        <div class="st-item">
          <span class="st-num">{{ countBy('off') }}</span>
          <span class="st-label">已下架</span>
        </div>
      </div>

      <!-- 列表 -->
      <div class="item-list" v-if="list.length">
        <div v-for="it in list" :key="it.id" class="item" :class="{ off: it.status === 0 }">
          <div class="it-img" @click="openProduct(it)">
            <img :src="it.image" :alt="it.name" />
            <span class="it-cond" v-if="it.conditionLevel">{{ it.conditionLevel }}</span>
            <div class="it-soldout" v-if="it.isSoldOut">已售罄</div>
            <div class="it-off" v-else-if="it.status === 0">已下架</div>
          </div>

          <div class="it-body">
            <div class="it-name" @click="openProduct(it)">{{ it.name }}</div>
            <div class="it-meta">
              <span class="mtag" v-if="it.styleTag">{{ it.styleTag }}</span>
              <span class="mtag" v-if="it.category">{{ it.category }}</span>
              <span class="mtxt">{{ fmtDate(it.createdAt) }} 上架</span>
            </div>
            <div class="it-nums">
              <div class="num-item">
                <span class="n-label">售价</span>
                <span class="n-value accent">¥{{ it.price }}</span>
              </div>
              <div class="num-item">
                <span class="n-label">库存</span>
                <span class="n-value">{{ it.stock }}</span>
              </div>
              <div class="num-item">
                <span class="n-label">已卖出</span>
                <span class="n-value">{{ it.sales }}</span>
              </div>
            </div>
          </div>

          <div class="it-actions">
            <button class="act" @click="openProduct(it)">查看</button>
            <button v-if="it.status === 1 && !it.isSoldOut" class="act danger"
                    @click="toggle(it, 0)">下架</button>
            <button v-if="it.status === 0" class="act primary"
                    @click="toggle(it, 1)">重新上架</button>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">◈</div>
        <p>你还没有上架任何商品</p>
        <button class="sell-btn" @click="$router.push('/sell')">去发布第一件</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getMyProducts, setListingStatus } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')
const list = ref([])

async function load() {
  if (!user.id) { router.push('/login'); return }
  try {
    const res = await getMyProducts(user.id)
    list.value = res.data || []
  } catch (e) {
    list.value = []
  }
}

function countBy(kind) {
  if (kind === 'on') return list.value.filter(x => x.status === 1 && !x.isSoldOut).length
  if (kind === 'sold') return list.value.filter(x => x.isSoldOut).length
  if (kind === 'off') return list.value.filter(x => x.status === 0).length
  return list.value.length
}

function openProduct(it) {
  router.push('/product/' + it.id)
}

async function toggle(it, status) {
  const tip = status === 0 ? '确认下架该商品？下架后买家将看不到它' : '确认重新上架？'
  if (!window.confirm(tip)) return
  try {
    const res = await setListingStatus(user.id, it.id, status)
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

function fmtDate(t) {
  if (!t) return ''
  return String(t).slice(0, 10)
}

onMounted(load)
</script>

<style scoped>
.ml-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 1000px; margin: 0 auto; padding: 36px 24px 80px; }

.page-head {
  display: flex; align-items: flex-end; justify-content: space-between;
  gap: 20px; padding-bottom: 20px; border-bottom: 1px solid var(--line);
  margin-bottom: 22px; flex-wrap: wrap;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; letter-spacing: 1.5px; }
.sell-btn {
  padding: 10px 22px; background: var(--acid); border: none; color: var(--ink);
  font-size: 13px; font-weight: 800; cursor: pointer; font-family: inherit;
  transition: all 0.2s;
}
.sell-btn:hover { background: #fff; box-shadow: 0 0 0 1px var(--acid), 0 6px 20px var(--acid-glow); }

/* 统计条 */
.stat-row {
  display: flex; gap: 34px; padding: 16px 22px;
  background: var(--ink-3); border: 1px solid var(--line); margin-bottom: 16px;
}
.st-item { display: flex; flex-direction: column; gap: 5px; }
.st-num { font-family: var(--font-display); font-size: 22px; color: var(--acid); }
.st-label { font-size: 11.5px; color: var(--text-3); }

/* 商品项 */
.item-list { display: flex; flex-direction: column; gap: 12px; }
.item {
  display: flex; gap: 16px; padding: 15px;
  background: var(--ink-3); border: 1px solid var(--line);
  transition: border-color 0.2s;
}
.item:hover { border-color: rgba(217,164,65,0.4); }
.item.off { opacity: 0.6; }

.it-img {
  position: relative; width: 108px; height: 108px; flex-shrink: 0;
  background: var(--ink-2); overflow: hidden; cursor: pointer;
}
.it-img img { width: 100%; height: 100%; object-fit: cover; transition: transform 0.3s; }
.it-img:hover img { transform: scale(1.05); }
.it-cond {
  position: absolute; top: 6px; left: 6px; font-family: var(--font-mono);
  font-size: 8.5px; color: var(--ink); background: var(--acid); padding: 1px 6px;
}
.it-soldout, .it-off {
  position: absolute; inset: 0; display: flex; align-items: center;
  justify-content: center; background: rgba(10,8,6,0.78);
  font-size: 12.5px; font-weight: 700; color: var(--text-2); letter-spacing: 1px;
}
.it-off { color: var(--text-3); }

.it-body { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 9px; }
.it-name {
  font-size: 14.5px; font-weight: 700; color: var(--text); cursor: pointer;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.it-name:hover { color: var(--acid); }
.it-meta { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.mtag {
  font-family: var(--font-mono); font-size: 9px; color: var(--acid);
  border: 1px solid rgba(217,164,65,0.35); padding: 1px 7px;
}
.mtxt { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }
.it-nums { display: flex; gap: 30px; margin-top: auto; }
.num-item { display: flex; align-items: baseline; gap: 7px; }
.n-label { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); }
.n-value { font-family: var(--font-mono); font-size: 13px; color: var(--text-2); }
.n-value.accent { color: var(--acid); font-size: 15px; }

.it-actions {
  display: flex; flex-direction: column; gap: 8px;
  justify-content: center; flex-shrink: 0;
}
.act {
  padding: 7px 18px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12px; cursor: pointer; font-family: inherit;
  transition: all 0.18s; white-space: nowrap;
}
.act:hover { border-color: var(--acid); color: var(--acid); }
.act.primary { border-color: var(--acid); color: var(--acid); }
.act.primary:hover { background: var(--acid); color: var(--ink); }
.act.danger { border-color: rgba(194,90,58,0.45); color: var(--hot); }
.act.danger:hover { background: rgba(194,90,58,0.14); border-color: var(--hot); }

.empty { text-align: center; padding: 90px 20px; }
.empty-ico { font-size: 44px; color: var(--acid); opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; margin-bottom: 22px; }
</style>