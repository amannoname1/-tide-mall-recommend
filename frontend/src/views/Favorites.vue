<template>
  <div>
    <NavBar />
    <div class="fav-page">
      <div class="fav-header">
        <span class="fav-no">00</span>
        <h1 class="fav-title">MY FAVORITES / 我的收藏</h1>
        <span class="fav-count">{{ list.length }} ITEMS</span>
      </div>

      <div class="fav-grid" v-if="list.length > 0">
        <div v-for="p in list" :key="p.id" class="fav-card" @click="$router.push('/product/' + p.id)">
          <div class="fav-img">
            <el-image :src="p.image" fit="cover" lazy>
              <template #error><div class="fav-img-error">{{ p.styleTag }}</div></template>
            </el-image>
            <button class="fav-remove" @click.stop="removeFav(p.id)">✕</button>
          </div>
          <div class="fav-body">
            <div class="fav-name">{{ p.name }}</div>
            <div class="fav-meta">
              <span class="fav-style">{{ p.styleTag }}</span>
              <span class="fav-price">¥{{ p.price }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="fav-empty" v-else>
        <div class="empty-icon">♡</div>
        <p>还没有收藏商品</p>
        <button class="empty-btn" @click="$router.push('/products')">去逛逛 →</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { toast } from '../utils/toast'
import NavBar from '../components/NavBar.vue'
import { getFavorites, removeFavorite } from '../api'

const router = useRouter()
const list = ref([])
const user = JSON.parse(localStorage.getItem('user') || 'null')

async function load() {
  if (!user) { router.push('/login'); return }
  const res = await getFavorites(user.id)
  list.value = res.data || []
}

async function removeFav(productId) {
  await removeFavorite(user.id, productId)
  toast.success('已取消收藏')
  load()
}

onMounted(load)
</script>

<style scoped>
.fav-page {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 44px 24px 80px;
}
.fav-header {
  display: flex;
  align-items: baseline;
  gap: 16px;
  margin-bottom: 40px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}
.fav-no {
  font-family: var(--font-mono);
  font-size: 13px;
  font-weight: 700;
  color: var(--acid);
  letter-spacing: 2px;
}
.fav-title {
  font-family: var(--font-display);
  font-size: clamp(24px, 3.2vw, 34px);
  letter-spacing: -0.5px;
  color: var(--text);
  text-transform: uppercase;
}
.fav-count {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--text-3);
}
.fav-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 24px;
}
.fav-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.28s cubic-bezier(0.2, 0.8, 0.2, 1);
  position: relative;
}
.fav-card:hover {
  transform: translateY(-5px);
  border-color: var(--acid);
  box-shadow: 0 0 0 1px var(--acid), 0 22px 50px rgba(0, 0, 0, 0.6);
}
.fav-img {
  position: relative;
  aspect-ratio: 1;
  overflow: hidden;
  background: var(--ink-2);
}
.fav-img :deep(.el-image) { width: 100%; height: 100%; }
.fav-img-error {
  width: 100%; height: 100%;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-2);
  color: var(--text-3);
  font-family: var(--font-display);
  font-size: 14px; letter-spacing: 2px;
}
.fav-remove {
  position: absolute;
  top: 10px; right: 10px;
  width: 32px; height: 32px;
  border: none;
  background: rgba(8, 8, 10, 0.72);
  color: var(--text-2);
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
  z-index: 2;
}
.fav-remove:hover {
  background: var(--hot);
  color: #fff;
  transform: scale(1.1);
}
.fav-body {
  padding: 16px;
}
.fav-name {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--text);
  margin-bottom: 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fav-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.fav-style {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-3);
  letter-spacing: 1px;
  text-transform: uppercase;
}
.fav-price {
  font-family: var(--font-display);
  font-size: 18px;
  color: var(--acid);
}
.fav-empty {
  text-align: center;
  padding: 100px 0;
}
.empty-icon {
  font-size: 60px;
  color: var(--text-4);
  margin-bottom: 20px;
}
.fav-empty p {
  font-size: 15px;
  color: var(--text-3);
  margin-bottom: 24px;
}
.empty-btn {
  padding: 13px 34px;
  background: var(--acid);
  color: var(--ink);
  border: none;
  font-size: 13.5px;
  font-weight: 800;
  letter-spacing: 2px;
  cursor: pointer;
  transition: all 0.22s;
}
.empty-btn:hover {
  background: #fff;
  box-shadow: 0 0 26px var(--acid-glow);
}
</style>
