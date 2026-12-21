<template>
  <div>
    <NavBar />

    <!-- 超排印标题 -->
    <div class="list-hero">
      <div class="list-hero-inner">
        <h1 class="list-title">{{ filters.styleTag ? filters.styleTag + '单品' : '逛潮品' }}</h1>
      </div>
    </div>

    <div class="list-page">
      <!-- ============ 分类导航：带图小卡（仿淘宝「AI 智选」分类条） ============
           每个分类是一张「缩略图 + 名称」的小卡片，横向排列、可左右滚动。
           比纯文字标签更容易扫读，也更贴近真实电商的观感。
      -->
      <div class="cate-bar">
        <div class="cate-head">
          <span class="ch-icon">✦</span>
          <span class="ch-title">精选分类</span>
          <span class="ch-sub">点击切换</span>
        </div>
        <div class="cate-scroll">
          <button
            class="cate-card"
            :class="{ on: filters.category === '' }"
            @click="pickCategory('')"
          >
            <span class="cc-img all">全部</span>
            <span class="cc-name">全部商品</span>
          </button>
          <button
            v-for="c in categoryList"
            :key="c.key"
            class="cate-card"
            :class="{ on: filters.category === c.key }"
            @click="pickCategory(c.key)"
          >
            <img class="cc-img" :src="c.img" :alt="c.key" loading="lazy" />
            <span class="cc-name">{{ c.key }}</span>
            <span class="cc-cnt" v-if="c.count > 0">{{ c.count }}</span>
          </button>
        </div>
      </div>

      <!-- ============ 搜索（仿淘宝：独立的宽搜索框） ============ -->
      <div class="sku-search">
        <div class="ss-box">
          <span class="ss-icon">⌕</span>
          <input
            v-model="filters.keyword"
            class="ss-input"
            placeholder="搜索商品名称、品牌、关键词…"
            @keyup.enter="applyFilter"
          />
          <button v-if="filters.keyword" class="ss-clear" @click="clearKeyword">×</button>
          <button class="ss-go" @click="applyFilter">搜索</button>
        </div>
      </div>

      <!-- ============ 筛选条（仿淘宝：无框横排，选中橙色） ============ -->
      <div class="sku-filter">
        <!-- 风格 -->
        <div class="sf-row">
          <span class="sf-label">风格</span>
          <div class="sf-opts">
            <button class="sf-opt" :class="{ on: filters.styleTag === '' }"
                    @click="pickStyle('')">全部</button>
            <button v-for="s in styles" :key="s" class="sf-opt"
                    :class="{ on: filters.styleTag === s }"
                    @click="pickStyle(s)">{{ s }}</button>
          </div>
        </div>

        <!-- 价格 -->
        <div class="sf-row">
          <span class="sf-label">价格</span>
          <div class="sf-opts">
            <button v-for="q in quickPrices" :key="q.label" class="sf-opt"
                    :class="{ on: filters.minPrice === q.min && filters.maxPrice === q.max }"
                    @click="pickPrice(q)">{{ q.label }}</button>
            <span class="sf-price">
              <span class="sp-cur">¥</span>
              <input v-model.number="filters.minPrice" type="number" min="0"
                     placeholder="最低" @keyup.enter="applyFilter" @blur="applyFilter" />
              <span class="sp-dash">—</span>
              <span class="sp-cur">¥</span>
              <input v-model.number="filters.maxPrice" type="number" min="0"
                     placeholder="最高" @keyup.enter="applyFilter" @blur="applyFilter" />
            </span>
          </div>
        </div>

        <!-- 品牌 + 排序 -->
        <div class="sf-row">
          <span class="sf-label">品牌</span>
          <div class="sf-opts">
            <button class="sf-opt" :class="{ on: !filters.brandId }"
                    @click="filters.brandId = null; applyFilter()">全部</button>
            <button v-for="b in brands" :key="b.id" class="sf-opt"
                    :class="{ on: filters.brandId === b.id }"
                    @click="filters.brandId = b.id; applyFilter()">{{ b.name }}</button>
          </div>
          <div class="sf-sort">
            <button v-for="o in sortOptions" :key="o.value" class="sf-opt"
                    :class="{ on: filters.sort === o.value }"
                    @click="filters.sort = o.value; applyFilter()">{{ o.label }}</button>
          </div>
        </div>

        <!-- 已选条件 -->
        <div class="sf-active" v-if="hasActiveFilter">
          <span class="sfa-label">已选</span>
          <button v-if="filters.styleTag" class="sfa-tag" @click="pickStyle('')">
            {{ filters.styleTag }} <em>×</em>
          </button>
          <button v-if="filters.category" class="sfa-tag" @click="pickCategory('')">
            {{ filters.category }} <em>×</em>
          </button>
          <button v-if="filters.minPrice || filters.maxPrice" class="sfa-tag" @click="clearPrice">
            ¥{{ filters.minPrice || 0 }}–{{ filters.maxPrice || '∞' }} <em>×</em>
          </button>
          <button v-if="filters.keyword" class="sfa-tag" @click="clearKeyword">
            “{{ filters.keyword }}” <em>×</em>
          </button>
          <button class="sfa-reset" @click="resetAll">全部清除</button>
        </div>
      </div>

      <div class="result-bar">
        <span class="result-count">共 <strong>{{ total }}</strong> 件商品</span>
        <span class="result-cur" v-if="filters.styleTag">风格：{{ filters.styleTag }}</span>
      </div>

      <div class="product-grid">
        <div v-for="(p, idx) in list" :key="p.id" class="col-item">
          <div class="item-no">{{ String((filters.page - 1) * filters.size + idx + 1).padStart(2, '0') }}</div>
          <!-- 不传 preview：点击卡片直接进入商品详情页，
               而不是弹出预览弹窗（统一交互，避免两套行为） -->
          <ProductCard :product="p" />
        </div>
      </div>
      <el-empty v-if="list.length === 0" description="没有找到相关商品" />
      <div class="pager">
        <el-pagination background layout="prev, pager, next" :total="total" :page-size="filters.size"
                       :current-page="filters.page" @current-change="onPageChange" />
      </div>
    </div>

    <!-- 沉浸式商品预览 -->
    <ProductPreview :product="previewProduct" ref="previewRef" />
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import ProductCard from '../components/ProductCard.vue'
import ProductPreview from '../components/ProductPreview.vue'
import { getProducts, getBrands } from '../api'

const route = useRoute()
const styles = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']

/**
 * 商品分类。
 * 每个分类配一张代表图（取该分类下的真实商品图），
 * 让分类条像淘宝那样有图可看，而不是一排干巴巴的文字。
 */
const categoryList = computed(() => {
  const defs = [
    { key: '上衣', img: '/img/shirt1.png' },
    { key: '裤装', img: '/img/pants2.png' },
    { key: '鞋履', img: '/img/shoe1.png' },
    { key: '配饰', img: '/img/bag1.png' },
    { key: '家居服', img: '/img/under1.png' },
    { key: '运动装备', img: '/img/toy1.png' },
    { key: '数码', img: '/img/digi2.png' },
    { key: '厨房生活', img: '/img/home3.png' },
    { key: '美妆', img: '/img/beauty2.png' }
  ]
  // 用已加载的数据统计各分类商品数
  const counts = {}
  for (const p of (allForCount.value || [])) {
    const c = p.category || '其他'
    counts[c] = (counts[c] || 0) + 1
  }
  return defs.map(d => ({ ...d, count: counts[d.key] || 0 }))
})

const filters = reactive({
  page: 1,
  size: 12,
  styleTag: '',
  category: '',
  brandId: null,
  keyword: '',
  minPrice: null,
  maxPrice: null,
  sort: 'sales'
})
const list = ref([])
const total = ref(0)
/** 用于统计分类数量：一次性拉全量商品的分类字段 */
const allForCount = ref([])
const brands = ref([])
const previewRef = ref(null)
const previewProduct = ref({ id: 0, name: '', styleTag: '', price: 0, sales: 0, image: '' })

function openPreview(product) {
  previewProduct.value = product
  previewRef.value?.open()
}

async function load() {
  const params = { ...filters }
  if (!params.minPrice) delete params.minPrice
  if (!params.maxPrice) delete params.maxPrice
  // 每次筛选/翻页都重新请求，避免旧数据与新区间混显
  const res = await getProducts(params)
  list.value = res.data.list
  total.value = Number(res.data.total)
}

/**
 * 滚动到商品列表顶部。
 *
 * 为什么需要：切换筛选或翻页后，若视口停留在原位置，
 * 用户会看到"列表没变化"（其实新内容在上方），误以为点击无效。
 * 这里用即时滚动（behavior:'auto'）而非平滑滚动：
 * 平滑滚动在长列表下耗时长，且过程中用户无法操作，体感像"页面在回滚"。
 */
function scrollToListTop() {
  const el = document.querySelector('.filter-panel')
  if (el) {
    const top = el.getBoundingClientRect().top + window.scrollY - 90
    window.scrollTo({ top: Math.max(0, top), behavior: 'auto' })
  }
}

/** 价格快捷区间 */
const quickPrices = [
  { label: '0-100', min: 0, max: 100 },
  { label: '100-200', min: 100, max: 200 },
  { label: '200-300', min: 200, max: 300 },
  { label: '300 以上', min: 300, max: null }
]

/** 选择风格芯片 */
function pickStyle(s) {
  filters.styleTag = s
  applyFilter()
}

/** 切换商品分类 */
function pickCategory(c) {
  filters.category = c
  applyFilter()
}

/** 拉一次全量商品，仅用于统计各分类数量（不参与列表分页） */
async function loadCategoryCounts() {
  try {
    const res = await getProducts({ page: 1, size: 500 })
    allForCount.value = (res.data && res.data.list) || []
  } catch (e) {
    allForCount.value = []
  }
}

/** 选择价格快捷区间（再点一次取消） */
function pickPrice(q) {
  const same = filters.minPrice === q.min && filters.maxPrice === q.max
  filters.minPrice = same ? null : q.min
  filters.maxPrice = same ? null : q.max
  applyFilter()
}

function clearPrice() {
  filters.minPrice = null
  filters.maxPrice = null
  applyFilter()
}

function clearKeyword() {
  filters.keyword = ''
  applyFilter()
}

function resetAll() {
  filters.styleTag = ''
  filters.minPrice = null
  filters.maxPrice = null
  filters.keyword = ''
  filters.brandId = null
  applyFilter()
}

/** 是否存在任意生效的筛选条件（用于显示"已选"栏） */
const hasActiveFilter = computed(() =>
  !!(filters.styleTag || filters.minPrice || filters.maxPrice || filters.keyword || filters.brandId)
)

/**
 * 筛选条件变化时统一入口。
 * 关键点：必须把 page 重置为 1。
 * 否则在第 3 页改筛选条件时，会带着 page=3 去查询，
 * 结果集变小后可能返回空列表，用户以为"点了没反应"。
 */
function applyFilter() {
  filters.page = 1
  load().then(() => nextTick(scrollToListTop))
}

function onPageChange(page) {
  filters.page = page
  load().then(() => nextTick(scrollToListTop))
}

onMounted(async () => {
  if (route.query.styleTag) {
    filters.styleTag = route.query.styleTag
  }
  if (route.query.category) {
    filters.category = route.query.category
  }
  if (route.query.keyword) {
    filters.keyword = route.query.keyword
  }
  brands.value = (await getBrands()).data
  loadCategoryCounts()
  load()
})

// 监听路由参数变化：导航栏切换分类时刷新列表（组件复用不会触发 onMounted）
watch(
  () => route.query,
  (newQuery) => {
    filters.page = 1
    filters.styleTag = newQuery.styleTag || ''
    filters.keyword = newQuery.keyword || ''
    load()
  },
  { immediate: false }
)
</script>

<style scoped>
/* 超排印标题区 */
.list-hero {
  position: relative;
  overflow: hidden;
  background:
    radial-gradient(900px 400px at 90% -20%, rgba(217, 164, 65, 0.13), transparent 62%),
    radial-gradient(600px 320px at -5% 110%, rgba(0, 229, 255, 0.08), transparent 60%),
    var(--ink);
  padding: 22px 24px;
  border-bottom: 1px solid var(--line);
}
/* 网格肌理，与首页 HERO 保持一致 */
.list-hero::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.028) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.028) 1px, transparent 1px);
  background-size: 58px 58px;
  mask-image: radial-gradient(circle at 50% 40%, #000 20%, transparent 78%);
  pointer-events: none;
}
.list-hero-inner {
  position: relative;
  max-width: var(--max-w);
  margin: 0 auto;
}
.list-meta {
  display: flex;
  justify-content: space-between;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2.5px;
  color: var(--text-3);
  margin-bottom: 26px;
}
.list-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(30px, 4vw, 52px);
  font-weight: 900;
  letter-spacing: -2px;
  color: var(--text);
  line-height: 0.98;
  text-transform: uppercase;
}
/* 与首页一致：酸性荧光 → 青绿 渐变（替换原先突兀的橙红） */
.list-title .accent {
  background: linear-gradient(96deg, var(--acid) 8%, #e8c87a 52%, #b8763c 96%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  filter: drop-shadow(0 0 26px rgba(217, 164, 65, 0.2));
}
.list-title .dot {
  color: var(--acid);
}
.list-sub {
  margin-top: 14px;
  color: var(--text-3);
  font-family: var(--font-mono);
  font-size: 12px;
  letter-spacing: 2.5px;
}
.list-sub strong {
  color: var(--acid);
  font-weight: 700;
}

.list-page {
  max-width: var(--max-w);
  margin: 30px auto;
  padding: 0 24px;
}

/* ===== 筛选面板 =====
   重构说明：原版是一排 Element Plus 默认组件（radio-group + input-number），
   视觉上"八个方块挤在一起"，没有主次，价格还用了加减器（像数量选择）。
   现改为三层结构：
     1) 风格 —— 芯片式标签，选中实心金底，未选透明描边
     2) 价格/品牌/排序 —— 价格用真输入框 + 快捷区间
     3) 搜索 —— 独立大搜索框 + 已选条件回显
   刻意仍不使用 sticky：导航栏真实高度约 100px，吸附会盖住卡片并造成滚动跳动。 */
/* ==========================================================
   搜索框（仿淘宝：独立宽搜索条）
   ========================================================== */
.sku-search { margin-bottom: 18px; }
.ss-box {
  display: flex;
  align-items: center;
  height: 46px;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  transition: border-color 0.2s;
}
.ss-box:focus-within { border-color: var(--acid); }
.ss-icon {
  padding: 0 14px;
  color: var(--text-4);
  font-size: 17px;
  line-height: 1;
}
.ss-input {
  flex: 1;
  height: 100%;
  background: transparent;
  border: none;
  outline: none;
  color: var(--text);
  font-size: 13.5px;
  font-family: inherit;
}
.ss-input::placeholder { color: var(--text-4); }
.ss-clear {
  background: none;
  border: none;
  color: var(--text-4);
  font-size: 17px;
  cursor: pointer;
  padding: 0 10px;
  line-height: 1;
}
.ss-clear:hover { color: var(--hot); }
.ss-go {
  height: 100%;
  padding: 0 34px;
  background: var(--acid);
  border: none;
  color: var(--ink);
  font-size: 13.5px;
  font-weight: 800;
  cursor: pointer;
  font-family: inherit;
  transition: background 0.2s;
  letter-spacing: 1px;
}
.ss-go:hover { background: #fff; }

/* ==========================================================
   筛选条（仿淘宝：无框、横向平铺、选中橙色）
   ========================================================== */
.sku-filter {
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}
.sf-row {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 38px;
  padding: 3px 0;
  border-bottom: 1px dashed var(--line);
}
.sf-row:last-of-type { border-bottom: none; }
.sf-label {
  flex-shrink: 0;
  width: 48px;
  font-size: 12px;
  color: var(--text-4);
  letter-spacing: 1px;
}
.sf-opts {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  flex: 1;
  min-width: 0;
}
.sf-opt {
  padding: 5px 12px;
  background: none;
  border: none;
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: color 0.15s;
  white-space: nowrap;
}
.sf-opt:hover { color: var(--acid); }
.sf-opt.on {
  color: var(--acid);
  font-weight: 700;
  box-shadow: inset 0 -2px 0 var(--acid);
}

.sf-price {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-left: 8px;
  padding-left: 12px;
  border-left: 1px solid var(--line);
}
.sp-cur { color: var(--text-4); font-size: 11px; }
.sp-dash { color: var(--text-4); font-size: 11px; padding: 0 3px; }
.sf-price input {
  width: 62px;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 4px 7px;
  font-size: 11.5px;
  outline: none;
  font-family: inherit;
  transition: border-color 0.18s;
}
.sf-price input:focus { border-color: var(--acid); }
.sf-price input::placeholder { color: var(--text-4); font-size: 11px; }
.sf-price input::-webkit-outer-spin-button,
.sf-price input::-webkit-inner-spin-button { -webkit-appearance: none; margin: 0; }

.sf-sort {
  display: flex;
  gap: 2px;
  padding-left: 12px;
  border-left: 1px solid var(--line);
  flex-shrink: 0;
}

/* 已选条件 */
.sf-active {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 11px;
  margin-top: 8px;
  border-top: 1px dashed var(--line);
}
.sfa-label {
  font-size: 11.5px;
  color: var(--text-4);
  letter-spacing: 1px;
}
.sfa-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  background: rgba(217, 164, 65, 0.12);
  border: 1px solid rgba(217, 164, 65, 0.4);
  color: var(--acid);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.sfa-tag:hover { border-color: var(--acid); background: rgba(217,164,65,0.2); }
.sfa-tag em { font-style: normal; opacity: 0.7; }
.sfa-reset {
  background: none;
  border: none;
  color: var(--text-4);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  text-decoration: underline;
  padding: 0 4px;
}
.sfa-reset:hover { color: var(--hot); }

/* 响应式 */
@media (max-width: 1080px) {
  .filter-row { gap: 12px; }
  .row-label.mid { margin-left: 0; }
  .quick-prices { margin-left: 0; }
}
@media (max-width: 720px) {
  .filter-row { padding: 14px 16px; }
  .search-box { min-width: 100%; }
  .search-go { padding: 0 20px; }
  .chip { padding: 7px 13px; font-size: 12.5px; }
}

/* 错落网格 */
.product-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 30px 22px;
}
@media (max-width: 1080px) {
  .product-grid { grid-template-columns: repeat(2, 1fr); }
}
@media (max-width: 560px) {
  .product-grid { grid-template-columns: 1fr; }
}
.col-item {
  position: relative;
}
.item-no {
  position: absolute;
  top: 10px;
  left: 10px;
  z-index: 3;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1px;
  font-weight: 700;
  color: var(--ink);
  background: var(--acid);
  padding: 3px 8px;
}
.col-item :deep(.product-card) {
  transition: transform 0.3s cubic-bezier(0.2, 0.8, 0.2, 1), box-shadow 0.3s, border-color 0.3s;
}
.col-item:hover :deep(.product-card) {
  transform: translateY(-6px);
  box-shadow: 0 0 0 1px var(--acid), 0 26px 60px rgba(0, 0, 0, 0.65);
}
.pager {
  display: flex;
  justify-content: center;
  padding: 34px 0 50px;
}
/* 分页器暗色 */
.pager :deep(.el-pagination.is-background .el-pager li),
.pager :deep(.el-pagination.is-background .btn-prev),
.pager :deep(.el-pagination.is-background .btn-next) {
  background: var(--ink-3);
  color: var(--text-2);
  border: 1px solid var(--line);
}
.pager :deep(.el-pagination.is-background .el-pager li.is-active) {
  background: var(--acid);
  color: var(--ink);
  font-weight: 800;
  border-color: var(--acid);
}
.pager :deep(.el-pagination.is-background .el-pager li:hover),
.pager :deep(.el-pagination.is-background .btn-prev:hover),
.pager :deep(.el-pagination.is-background .btn-next:hover) {
  color: var(--acid);
  border-color: var(--acid);
}

/* ==========================================================
   分类导航：带图小卡
   ========================================================== */
.cate-bar {
  margin-bottom: 16px;
  padding: 16px 18px 18px;
  background: var(--ink-3);
  border: 1px solid var(--line);
}
.cate-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 13px;
}
.ch-icon { color: var(--acid); font-size: 11px; }
.ch-title { font-size: 13px; font-weight: 700; color: var(--text); }
.ch-sub {
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
  letter-spacing: 1px;
}

.cate-scroll {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding-bottom: 4px;
  scrollbar-width: thin;
  scrollbar-color: var(--line-strong) transparent;
}
.cate-scroll::-webkit-scrollbar { height: 4px; }
.cate-scroll::-webkit-scrollbar-thumb { background: var(--line-strong); }
.cate-scroll::-webkit-scrollbar-track { background: transparent; }

.cate-card {
  position: relative;
  flex: 0 0 auto;
  width: 92px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 7px;
  padding: 0 0 9px;
  background: transparent;
  border: 1px solid var(--line-strong);
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
  overflow: hidden;
}
.cate-card:hover {
  border-color: var(--acid);
  background: rgba(217, 164, 65, 0.07);
}
.cate-card.on {
  border-color: var(--acid);
  background: rgba(217, 164, 65, 0.14);
  box-shadow: 0 0 0 1px var(--acid) inset;
}

.cc-img {
  width: 100%;
  height: 66px;
  object-fit: cover;
  background: var(--ink-2);
  display: block;
}
.cc-img.all {
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-display);
  font-size: 15px;
  color: var(--acid);
  background: linear-gradient(135deg, var(--ink-4), var(--ink-2));
  letter-spacing: 1px;
}
.cc-name {
  font-size: 11.5px;
  color: var(--text-2);
  white-space: nowrap;
}
.cate-card.on .cc-name {
  color: var(--acid);
  font-weight: 700;
}
.cc-cnt {
  position: absolute;
  top: 4px;
  right: 4px;
  font-family: var(--font-mono);
  font-size: 8.5px;
  color: var(--ink);
  background: var(--acid);
  padding: 0 4px;
  line-height: 14px;
  min-width: 14px;
  text-align: center;
}

/* ===== 结果条 ===== */
.result-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px 0 14px;
  flex-wrap: wrap;
}
.result-count { font-size: 12.5px; color: var(--text-3); }
.result-count strong {
  font-family: var(--font-display);
  font-size: 17px;
  color: var(--acid);
  margin: 0 3px;
}
.result-cur {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  padding-left: 14px;
  border-left: 1px solid var(--line);
}
</style>
