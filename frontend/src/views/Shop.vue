<template>
  <div class="shop-page">
    <NavBar />

    <!-- 店铺头图 -->
    <div class="shop-hero">
      <div class="hero-bg" :style="heroStyle"></div>
      <div class="hero-mask"></div>
      <div class="hero-inner">
        <div class="shop-logo">
          <img v-if="shop.logo" :src="shop.logo" :alt="shop.name" />
          <span v-else>{{ (shop.name || 'S').charAt(0) }}</span>
        </div>
        <div class="shop-meta">
          <h1 class="shop-name">
            {{ shop.name || '加载中…' }}
            <span class="shop-badge" v-if="shop.shopType === 0">品牌旗舰店</span>
            <span class="shop-badge personal" v-else-if="shop.shopType === 1">个人卖家</span>
          </h1>
          <p class="shop-desc" v-if="shop.description">{{ shop.description }}</p>
          <div class="shop-stats">
            <span><em>{{ shop.productCount || 0 }}</em> 商品</span>
            <span><em>{{ shop.totalSales || 0 }}</em> 累计销量</span>
            <span v-if="shop.ratingAvg"><em>{{ shop.ratingAvg }}</em> 评分</span>
            <span v-if="shop.followerCount"><em>{{ shop.followerCount }}</em> 粉丝</span>
            <span v-if="shop.location">{{ shop.location }}</span>
            <span v-if="shop.foundedYear">成立于 {{ shop.foundedYear }}</span>
          </div>
        </div>
        <button class="follow-btn" :class="{ on: following }" @click="toggleFollow">
          {{ following ? '已关注' : '+ 关注店铺' }}
        </button>
      </div>
    </div>

    <div class="container">
      <!-- 排序 -->
      <div class="sort-bar">
        <div class="sort-tabs">
          <button v-for="s in sorts" :key="s.key" class="sort-tab"
                  :class="{ on: sort === s.key }" @click="changeSort(s.key)">
            {{ s.label }}
          </button>
        </div>
        <span class="result-count">共 {{ products.length }} 件商品</span>
      </div>

      <!-- 商品网格 -->
      <div class="product-grid" v-if="products.length">
        <div v-for="p in products" :key="p.id" class="pcard"
             @click="$router.push('/product/' + p.id)">
          <div class="pc-img">
            <img :src="p.image" :alt="p.name" loading="lazy" />
            <span class="pc-style" v-if="p.styleTag">{{ p.styleTag }}</span>
            <span class="pc-hot" v-if="p.isHot === 1">HOT</span>
          </div>
          <div class="pc-body">
            <div class="pc-name">{{ p.name }}</div>
            <div class="pc-sub" v-if="p.subtitle">{{ p.subtitle }}</div>
            <div class="pc-price-row">
              <span class="pc-price">¥{{ p.price }}</span>
              <span class="pc-origin" v-if="p.originalPrice > p.price">¥{{ p.originalPrice }}</span>
              <span class="pc-sales">已售 {{ p.sales }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">◈</div>
        <p>{{ loading ? '加载中…' : '该店铺暂无商品' }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { getShopDetail, getShopFollowing, setShopFollowing } from '../api'

const route = useRoute()
const router = useRouter()
const shop = ref({})
const products = ref([])
const sort = ref('sales')
const loading = ref(true)
const following = ref(false)
const followBusy = ref(false)

const sorts = [
  { key: 'sales', label: '销量优先' },
  { key: 'new', label: '最新上架' },
  { key: 'priceAsc', label: '价格从低到高' },
  { key: 'priceDesc', label: '价格从高到低' }
]

/** 头部背景：优先用店铺 banner，否则用首件商品图 */
const heroStyle = computed(() => {
  const img = shop.value.banner || (products.value[0] && products.value[0].image)
  if (!img) return { background: 'linear-gradient(135deg, #1c1713, #0f0c0a)' }
  return {
    backgroundImage: `url(${img})`,
    backgroundSize: 'cover',
    backgroundPosition: 'center',
    filter: 'blur(24px) brightness(0.5)'
  }
})

async function load() {
  const id = route.params.id
  loading.value = true
  following.value = false
  try {
    const res = await getShopDetail(id, sort.value)
    if (id !== route.params.id) return
    shop.value = res.data || {}
    products.value = (res.data && res.data.products) || []
    if (localStorage.getItem('token')) {
      const state = await getShopFollowing(id).catch(() => null)
      if (id === route.params.id && state) following.value = state.data
    }
  } catch (e) {
    shop.value = {}
    products.value = []
  } finally {
    loading.value = false
  }
}

function changeSort(k) {
  sort.value = k
  load()
}

async function toggleFollow() {
  if (!localStorage.getItem('token')) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (followBusy.value) return
  followBusy.value = true
  const id = route.params.id
  try {
    const result = await setShopFollowing(id, !following.value)
    if (id !== route.params.id) return
    following.value = result.data
    shop.value.followerCount = Math.max(0, (Number(shop.value.followerCount) || 0) + (result.data ? 1 : -1))
  } catch {
    // 请求拦截器显示失败原因。
  } finally {
    followBusy.value = false
  }
}

onMounted(load)
// 店铺之间跳转时组件会被复用，必须监听 id 变化
watch(() => route.params.id, (n, o) => { if (n && n !== o) load() })
</script>

<style scoped>
.shop-page { min-height: 100vh; background: var(--ink); }

/* 店铺头部 */
.shop-hero {
  position: relative;
  height: 220px;
  overflow: hidden;
  border-bottom: 1px solid var(--line);
}
.hero-bg { position: absolute; inset: -20px; }
.hero-mask {
  position: absolute; inset: 0;
  background: linear-gradient(180deg, rgba(15,12,10,0.35) 0%, rgba(15,12,10,0.92) 100%);
}
.hero-inner {
  position: relative;
  max-width: 1240px;
  margin: 0 auto;
  height: 100%;
  padding: 0 24px;
  display: flex;
  align-items: center;
  gap: 22px;
}
.shop-logo {
  width: 92px; height: 92px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-3);
  border: 2px solid var(--acid);
  color: var(--acid);
  font-family: var(--font-display);
  font-size: 36px;
  overflow: hidden;
}
.shop-logo img { width: 100%; height: 100%; object-fit: cover; }
.shop-meta { flex: 1; min-width: 0; }
.shop-name {
  font-family: var(--font-display);
  font-size: clamp(20px, 3vw, 28px);
  color: var(--text);
  margin: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.shop-badge {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.5px;
  padding: 2px 9px;
  border: 1px solid var(--acid);
  color: var(--acid);
}
.shop-badge.personal { border-color: var(--electric); color: var(--electric); }
.shop-desc {
  font-size: 12.5px;
  color: var(--text-3);
  margin: 10px 0 0;
  line-height: 1.6;
  max-width: 720px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.shop-stats {
  display: flex;
  gap: 20px;
  margin-top: 14px;
  flex-wrap: wrap;
}
.shop-stats span { font-size: 11.5px; color: var(--text-3); }
.shop-stats em {
  font-style: normal;
  font-family: var(--font-display);
  font-size: 16px;
  color: var(--acid);
  margin-right: 4px;
}
.follow-btn {
  flex-shrink: 0;
  padding: 11px 26px;
  background: var(--acid);
  border: 1px solid var(--acid);
  color: var(--ink);
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.follow-btn:hover { background: #fff; }
.follow-btn.on {
  background: transparent;
  color: var(--acid);
}

/* 排序栏 */
.container { max-width: 1240px; margin: 0 auto; padding: 24px 24px 80px; }
.sort-bar {
  display: flex; align-items: center; justify-content: space-between;
  gap: 16px; padding-bottom: 16px; border-bottom: 1px solid var(--line);
  margin-bottom: 22px; flex-wrap: wrap;
}
.sort-tabs { display: flex; gap: 4px; flex-wrap: wrap; }
.sort-tab {
  padding: 8px 18px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.sort-tab:hover { border-color: var(--acid); color: var(--acid); }
.sort-tab.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}
.result-count {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-4);
}

/* 商品网格 */
.product-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
}
@media (max-width: 1000px) { .product-grid { grid-template-columns: repeat(3, 1fr); } }
@media (max-width: 700px) { .product-grid { grid-template-columns: repeat(2, 1fr); } }

.pcard {
  background: var(--ink-3);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.22s;
  overflow: hidden;
}
.pcard:hover {
  border-color: rgba(217,164,65,0.55);
  transform: translateY(-3px);
}
.pc-img {
  position: relative;
  aspect-ratio: 1;
  background: var(--ink-2);
  overflow: hidden;
}
.pc-img img {
  width: 100%; height: 100%; object-fit: cover;
  transition: transform 0.35s;
  display: block;
}
.pcard:hover .pc-img img { transform: scale(1.06); }
.pc-style {
  position: absolute; top: 9px; left: 9px;
  font-family: var(--font-mono); font-size: 9px;
  color: var(--acid);
  background: rgba(15,12,10,0.85);
  border: 1px solid rgba(217,164,65,0.5);
  padding: 2px 7px;
}
.pc-hot {
  position: absolute; top: 9px; right: 9px;
  font-family: var(--font-mono); font-size: 8.5px;
  color: var(--ink); background: var(--hot);
  padding: 2px 7px; font-weight: 800;
}
.pc-body { padding: 12px 13px 14px; }
.pc-name {
  font-size: 13px; font-weight: 700; color: var(--text);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.pc-sub {
  font-size: 11px; color: var(--text-4); margin-top: 5px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.pc-price-row {
  display: flex; align-items: baseline; gap: 7px; margin-top: 10px;
}
.pc-price {
  font-family: var(--font-display);
  font-size: 19px;
  color: var(--acid);
}
.pc-origin {
  font-size: 11px; color: var(--text-4); text-decoration: line-through;
}
.pc-sales {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
}

.empty { text-align: center; padding: 90px 20px; }
.empty-ico { font-size: 44px; color: var(--acid); opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; }
</style>
