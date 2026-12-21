<template>
  <div class="home">
    <NavBar />
    <main class="home-frame">
      <section class="campaign" aria-labelledby="campaign-title">
        <div class="campaign-copy">
          <p class="eyebrow">本期穿搭专题</p>
          <h1 id="campaign-title">街头<br />叠穿</h1>
          <p class="campaign-note">用连帽卫衣和宽松裤装搭一身。</p>
          <RouterLink class="primary-link" :to="{ path: '/products', query: { styleTag: '街头' } }">逛街头单品 <span aria-hidden="true">↗</span></RouterLink>
        </div>
        <img class="campaign-photo" src="/img/look/1183266.jpg" alt="穿着姜黄色连帽卫衣的街拍模特" fetchpriority="high" />
      </section>

      <div class="feature-links">
        <RouterLink to="/drops"><strong>限量发售 ↗</strong><span>查看发售安排与抽签结果</span></RouterLink>
        <RouterLink to="/feed"><strong>穿搭社区 ↗</strong><span>从街拍找搭配灵感</span></RouterLink>
      </div>

      <section class="home-section" aria-labelledby="recommend-title">
        <div class="section-head">
          <div>
            <p class="eyebrow">潮流单品</p>
            <h2 id="recommend-title">{{ activeStyle || (user ? '为你推荐' : '人气单品') }}</h2>
          </div>
          <RouterLink v-if="user" to="/profile">调整风格偏好 ↗</RouterLink>
          <RouterLink v-else to="/products">查看全部 ↗</RouterLink>
        </div>

        <div class="style-filters" role="group" aria-label="按风格浏览">
          <button v-for="style in styles" :key="style" type="button"
                  :aria-pressed="style === activeStyle" @click="chooseStyle(style)">
            {{ style || (user ? '为你推荐' : '全部') }}
          </button>
        </div>

        <p v-if="loading" class="state" role="status">正在加载单品…</p>
        <p v-else-if="failed" class="state" role="status">暂时无法加载单品。<button @click="loadProducts">重试</button></p>
        <p v-else-if="!items.length" class="state" role="status">暂时没有可展示的单品。<RouterLink to="/products">逛全部商品 ↗</RouterLink></p>
        <div v-else class="product-grid">
          <article v-for="item in items" :key="item.product.id" class="home-product">
            <RouterLink :to="'/product/' + item.product.id">
              <div class="product-photo">
                <el-image :src="item.product.image" fit="contain" loading="lazy" :alt="item.product.name">
                  <template #error><span class="image-state">图片待补充</span></template>
                </el-image>
              </div>
              <p class="product-brand">{{ item.product.brandName || item.product.styleTag }}</p>
              <h3>{{ item.product.name }}</h3>
              <strong class="product-price">¥{{ item.product.price }}</strong>
            </RouterLink>
            <p v-if="item.reason" class="reason">{{ item.reason }}</p>
            <button v-if="user && !activeStyle" type="button" class="feedback"
                    :aria-label="'减少推荐 ' + item.product.name" :disabled="dismissing.has(item.product.id)"
                    @click="dismiss(item)">不感兴趣</button>
          </article>
        </div>
      </section>

      <section class="home-section editorial" aria-labelledby="editorial-title">
        <img src="/img/look/2896845.jpg" alt="黄绿印花衬衫与黑色流苏背心的街拍搭配" loading="lazy" />
        <div>
          <p class="eyebrow">穿搭社区</p>
          <h2 id="editorial-title">用轮廓做层次</h2>
          <p>用宽松下装平衡上身叠穿，挑一件带图案的单品做重点。</p>
          <RouterLink to="/feed">逛穿搭社区 ↗</RouterLink>
        </div>
      </section>

      <footer class="home-footer">
        <strong>TIDE</strong>
        <RouterLink to="/shops">发现店铺</RouterLink>
        <RouterLink to="/cert">查验证书</RouterLink>
        <RouterLink to="/ai">AI 穿搭助手</RouterLink>
      </footer>
    </main>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import NavBar from '../components/NavBar.vue'
import { dismissRecommendation, getByStyle, getHomeRecommend } from '../api'
import { toast } from '../utils/toast'

const user = localStorage.getItem('token') ? JSON.parse(localStorage.getItem('user') || 'null') : null
const styles = ['', '街头', '国潮', '机能', '日系', '复古', '未来感', '极简']
const activeStyle = ref('')
const items = ref([])
const loading = ref(true)
const failed = ref(false)
const dismissing = ref(new Set())
let requestVersion = 0

async function loadProducts() {
  const version = ++requestVersion
  const style = activeStyle.value
  loading.value = true
  failed.value = false
  try {
    const response = style ? await getByStyle(style, 8) : await getHomeRecommend(user?.id, 8)
    if (version !== requestVersion) return
    const rows = response.data || []
    items.value = style ? rows.map(product => ({ product })) : rows.filter(item => item.product)
  } catch {
    if (version === requestVersion) failed.value = true
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

function chooseStyle(style) {
  if (style === activeStyle.value) return
  activeStyle.value = style
  loadProducts()
}

async function dismiss(item) {
  const id = item.product.id
  dismissing.value.add(id)
  try {
    await dismissRecommendation(id)
    if (!activeStyle.value) await loadProducts()
    toast.success('已减少这件商品的推荐')
  } catch {
    toast.error('反馈保存失败，请重试')
  } finally {
    dismissing.value.delete(id)
  }
}

onMounted(loadProducts)
</script>

<style scoped>
.home { --home-ink: #181714; --paper: #f1ede5; --muted: #bcb3a2; --gold: #edb64e; --rule: #454138; background: var(--home-ink); color: var(--paper); }
.home-frame { width: min(calc(100% - 80px), 1320px); margin-inline: auto; }
.home-frame a { color: inherit; text-decoration: none; }
.home-frame a:focus-visible { outline: 2px solid var(--gold); outline-offset: 4px; }
.campaign { display: grid; grid-template-columns: minmax(0, .9fr) minmax(0, 1.1fr); grid-template-rows: clamp(460px, 39vw, 540px); margin-top: 24px; background: #23211c; }
.campaign-copy { align-self: center; padding: clamp(24px, 6vw, 80px); }
.eyebrow { margin: 0 0 14px; color: var(--gold); font-size: 13px; letter-spacing: .12em; }
.campaign h1 { margin: 0; font-size: clamp(54px, 7vw, 104px); line-height: 1.02; letter-spacing: -.06em; }
.campaign-note { margin: 18px 0 24px; color: var(--muted); font-size: 16px; }
.home-frame .primary-link { display: inline-flex; align-items: center; gap: 24px; min-height: 46px; padding-inline: 16px; background: var(--gold); color: #17130e; font-weight: 700; }
.primary-link:hover { background: #f6cb79; }
.campaign-photo { width: 100%; height: 100%; min-height: 0; object-fit: cover; object-position: 50% 43%; }
.feature-links { display: grid; grid-template-columns: 1fr 1fr; border-bottom: 1px solid var(--rule); }
.feature-links a { display: flex; align-items: baseline; flex-wrap: wrap; gap: 6px 16px; padding-block: 16px; }
.feature-links a + a { border-left: 1px solid var(--rule); padding-left: 24px; }
.feature-links span, .product-brand, .reason, .state { color: var(--muted); font-size: 13px; }
.feature-links a:hover strong, .section-head a:hover { color: var(--gold); }
.home-section { margin-top: 52px; }
.section-head { display: flex; justify-content: space-between; align-items: end; flex-wrap: wrap; gap: 12px; }
.home-section h2 { margin: 0; font-size: clamp(30px, 4vw, 48px); letter-spacing: -.04em; }
.style-filters { display: flex; flex-wrap: wrap; gap: 8px; margin: 18px 0; }
.style-filters button { min-height: 40px; background: transparent; color: var(--paper); border: 1px solid var(--rule); padding: 0 12px; cursor: pointer; }
.style-filters button[aria-pressed=true] { background: var(--paper); color: var(--home-ink); border-color: var(--paper); }
.product-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 24px 16px; }
.home-product { min-width: 0; }
.product-photo { aspect-ratio: 1; background: #25221d; overflow: hidden; }
.product-photo :deep(.el-image) { width: 100%; height: 100%; }
.image-state { display: grid; height: 100%; place-items: center; color: var(--muted); }
.product-brand { margin: 10px 0 4px; }
.home-product h3 { margin: 0 0 5px; font-size: 15px; line-height: 1.45; }
.product-price { font-size: 20px; color: var(--gold); }
.reason { margin: 5px 0; }
.feedback, .state button { min-height: 32px; background: transparent; color: var(--muted); text-decoration: underline; text-underline-offset: 3px; border: 0; cursor: pointer; padding-left: 0; }
.feedback:hover, .state button:hover { color: var(--paper); }
.editorial { display: grid; grid-template-columns: 1fr 1fr; background: var(--paper); color: var(--home-ink); }
.editorial img { width: 100%; height: 330px; object-fit: cover; object-position: 50% 43%; }
.editorial > div { align-self: center; padding: clamp(22px, 5vw, 60px); }
.editorial .eyebrow { color: #695329; }
.editorial h2 + p { margin: 12px 0; line-height: 1.6; }
.editorial a { display: inline-block; border-bottom: 1px solid currentColor; padding-block: 8px; }
.home-footer { display: flex; flex-wrap: wrap; gap: 16px 24px; align-items: center; padding-block: 28px; color: var(--muted); font-size: 13px; }
.home-footer strong { color: var(--paper); font-size: 22px; }
@media (max-width: 740px) {
  .home-frame { width: calc(100% - 32px); }
  .campaign { grid-template-columns: 1fr; grid-template-rows: none; margin-top: 16px; }
  .campaign-photo { grid-row: 1; height: clamp(230px, 66vw, 375px); }
  .campaign h1 br { display: none; }
  .feature-links a { flex-direction: column; align-items: start; }
  .feature-links a + a { padding-left: 12px; }
  .home-section { margin-top: 36px; }
  .product-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 20px 12px; }
  .editorial { grid-template-columns: 1fr; }
  .editorial img { height: 240px; }
}
</style>
