<template>
  <div class="shops-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <span class="page-no">ALL SHOPS</span>
        <h1 class="page-title">全部店铺</h1>
        <p class="page-sub">品牌旗舰店与个人卖家，点进去看全店</p>
      </header>

      <div class="shop-grid" v-if="shops.length">
        <div v-for="s in shops" :key="s.id" class="scard" @click="$router.push('/shop/' + s.id)">
          <div class="sc-banner">
            <img :src="s.logo" :alt="s.name" loading="lazy" />
            <div class="sc-mask"></div>
            <span class="sc-badge" v-if="s.shopType === 0">品牌旗舰店</span>
            <span class="sc-badge personal" v-else>个人卖家</span>
          </div>
          <div class="sc-body">
            <div class="sc-name">{{ s.name }}</div>
            <div class="sc-desc">{{ s.description }}</div>
            <div class="sc-meta">
              <span><em>{{ s.productCount }}</em> 商品</span>
              <span v-if="s.ratingAvg"><em>★{{ s.ratingAvg }}</em></span>
              <span v-if="s.followerCount"><em>{{ s.followerCount }}</em> 粉丝</span>
            </div>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">◈</div>
        <p>{{ loading ? '加载中…' : '暂无店铺' }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import NavBar from '../components/NavBar.vue'
import { getShopList } from '../api'

const shops = ref([])
const loading = ref(true)

onMounted(async () => {
  try {
    const res = await getShopList()
    shops.value = res.data || []
  } catch (e) {
    shops.value = []
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.shops-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 1180px; margin: 0 auto; padding: 40px 24px 80px; }
.page-head {
  padding-bottom: 20px; border-bottom: 1px solid var(--line); margin-bottom: 26px;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; letter-spacing: 1px; }

.shop-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 18px;
}
@media (max-width: 900px) { .shop-grid { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 600px) { .shop-grid { grid-template-columns: 1fr; } }

.scard {
  background: var(--ink-3);
  border: 1px solid var(--line);
  cursor: pointer;
  overflow: hidden;
  transition: all 0.22s;
}
.scard:hover { border-color: rgba(217,164,65,0.5); transform: translateY(-3px); }
.sc-banner {
  position: relative;
  height: 130px;
  background: var(--ink-2);
  overflow: hidden;
}
.sc-banner img {
  width: 100%; height: 100%;
  object-fit: cover;
  filter: brightness(0.55) blur(1px);
  transform: scale(1.15);
}
.sc-mask {
  position: absolute; inset: 0;
  background: linear-gradient(180deg, transparent, rgba(15,12,10,0.9));
}
.sc-badge {
  position: absolute; top: 12px; left: 12px;
  font-family: var(--font-mono); font-size: 9px;
  padding: 2px 9px;
  color: var(--acid);
  border: 1px solid var(--acid);
  background: rgba(15,12,10,0.7);
}
.sc-badge.personal { color: var(--electric); border-color: var(--electric); }
.sc-body { padding: 15px 17px 17px; }
.sc-name {
  font-size: 15px; font-weight: 700; color: var(--text);
}
.sc-desc {
  font-size: 11.5px; color: var(--text-3); line-height: 1.7; margin-top: 8px;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.sc-meta {
  display: flex; gap: 16px; margin-top: 13px;
  padding-top: 12px; border-top: 1px solid var(--line);
}
.sc-meta span { font-size: 11px; color: var(--text-4); }
.sc-meta em {
  font-style: normal; font-family: var(--font-mono);
  font-size: 13px; color: var(--acid); margin-right: 3px;
}

.empty { text-align: center; padding: 90px 20px; }
.empty-ico { font-size: 44px; color: var(--acid); opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; }
</style>