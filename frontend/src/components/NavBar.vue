<template>
  <header class="navbar">
    <!-- 顶部酸性荧光细线 -->
    <div class="nav-topline"></div>

    <div class="nav-inner">
      <RouterLink class="logo" to="/" aria-label="TIDE 首页">
        <span class="logo-mark">TIDE<sup>®</sup></span>
      </RouterLink>

      <nav class="nav-links">
        <router-link to="/" class="nav-item">
          <span>首页</span>
        </router-link>
        <router-link to="/products" class="nav-item">
          <span>逛潮品</span>
        </router-link>
        <router-link to="/drops" class="nav-item">
          <span>限量发售</span>
        </router-link>
        <router-link to="/coupons" class="nav-item">
          <span>领券中心</span>
        </router-link>
        <router-link to="/feed" class="nav-item">
          <span>穿搭社区</span>
        </router-link>
      </nav>

      <div class="nav-actions">
        <div class="nav-search">
          <input
            v-model="keyword"
            class="search-input"
            type="text"
            placeholder="搜索潮品…"
            @keyup.enter="doSearch"
          />
          <button class="search-btn" @click="doSearch">GO</button>
        </div>

        <!-- AI 助手：主入口做成醒目按钮，突出核心创新功能 -->
        <button class="ai-btn" @click="$router.push('/ai')">
          <span class="ai-dot"></span>AI 助手
        </button>

        <button class="nav-btn" @click="$router.push('/cart')">
          <span class="btn-label">购物车</span>
          <sup v-if="cartCount" class="badge">{{ cartCount }}</sup>
        </button>

        <button v-if="user" class="nav-btn icon-btn" @click="$router.push('/messages')">
          <span class="icon">◉</span>
          <sup v-if="msgUnread > 0" class="badge">{{ msgUnread > 99 ? '99+' : msgUnread }}</sup>
        </button>

        <template v-if="user">
          <!--
            下拉菜单交互：
            原实现只用 mouseenter/mouseleave 控制，且菜单与按钮之间有 10px 空隙，
            鼠标从按钮移向"个人中心"时会经过这段空隙触发 mouseleave，
            菜单瞬间关闭 —— 这正是"很难点到"的原因。
            现在改为：鼠标进入按钮/菜单的【共同容器】才展开，并把空隙用
            padding 填满（视觉上仍有间距，但鼠标不会离开容器），
            同时支持点击切换，兼顾触屏与操作习惯。
          -->
          <div
            class="user-wrap"
            @mouseenter="openMenu"
            @mouseleave="scheduleClose"
          >
            <button
              class="nav-btn user-btn"
              :class="{ active: showMenu }"
              @click.stop="toggleMenu"
            >
              {{ user.nickname || user.username }}<span class="caret">↓</span>
            </button>
            <transition name="drop">
              <div v-if="showMenu" class="drop-menu" @click.stop>
                <!-- 个人中心已整合收藏/订单/交易/消息等全部入口，
                     这里不再重复列出，避免菜单冗长重复 -->
                <div class="drop-item strong" @click="go('/profile')">个人中心</div>
                <div class="drop-item" @click="go('/messages')">消息中心</div>

                <!-- 商家入口：只有商家(role=2)能看到 -->
                <template v-if="user.role === 2">
                  <div class="drop-sep"></div>
                  <div class="drop-item merchant" @click="go('/merchant')">商家中心</div>
                </template>

                <!-- 普通用户：显示申请开店入口 -->
                <template v-if="user.role === 0">
                  <div class="drop-sep"></div>
                  <div class="drop-item" @click="go('/apply-shop')">申请开店</div>
                </template>

                <!-- 管理员入口：开店审批 + 经营数据 + 商品管理 -->
                <template v-if="user.role === 1">
                  <div class="drop-sep"></div>
                  <div class="drop-item admin" @click="go('/admin/shop-audit')">开店审批</div>
                  <div class="drop-item admin" @click="go('/admin/marketing')">营销管理</div>
                  <div class="drop-item admin" @click="go('/dashboard')">经营看板</div>
                  <div class="drop-item admin" @click="go('/trends')">趋势分析</div>
                  <div class="drop-item admin" @click="go('/admin')">商品管理</div>
                </template>
                <div class="drop-item merchant" v-if="user.role === 3" @click="go('/enterprise')">企业中心</div>
                <div class="drop-item" v-if="user.role === 0" @click="go('/sell-idle')">出售闲置</div>

                <div class="drop-sep"></div>
                <div class="drop-item danger" @click="logout">退出登录</div>
              </div>
            </transition>
          </div>
        </template>
        <button v-else class="nav-btn login-btn" @click="$router.push('/login')">登录</button>
      </div>
    </div>

  </header>
</template>

<script setup>
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { toast } from '../utils/toast'
import { getMessageUnread, getChatUnread } from '../api'

const router = useRouter()
const user = ref(JSON.parse(localStorage.getItem('user') || 'null'))
const cartCount = ref(0)
const msgUnread = ref(0)
const showMenu = ref(false)
let menuTimer = null

/**
 * 展开菜单并把"关闭倒计时"清掉。
 * 用鼠标进入容器触发（而非按钮本身），配合 CSS 的空隙填充，
 * 鼠标一路移到菜单项都不会触发关闭。
 */
function openMenu() {
  if (menuTimer) { clearTimeout(menuTimer); menuTimer = null }
  showMenu.value = true
}

/**
 * 延迟关闭：给用户一点容错时间。
 * 手抖或稍微移出一点都不会立刻收起菜单，避免"点不中"。
 */
function scheduleClose() {
  if (menuTimer) clearTimeout(menuTimer)
  menuTimer = setTimeout(() => { showMenu.value = false }, 260)
}

function toggleMenu() {
  if (menuTimer) { clearTimeout(menuTimer); menuTimer = null }
  showMenu.value = !showMenu.value
}

/** 点击菜单项：先收起菜单再跳转，避免菜单残留在新页面上 */
function go(path) {
  showMenu.value = false
  router.push(path)
}
const keyword = ref('')
let unreadTimer = null

const syncCart = () => {
  if (!user.value) return
  const items = JSON.parse(localStorage.getItem('cart_' + user.value.id) || '[]')
  cartCount.value = items.length
}

const syncUnread = async () => {
  if (!user.value) return
  try {
    const [m, c] = await Promise.all([
      getMessageUnread(user.value.id),
      getChatUnread(user.value.id)
    ])
    msgUnread.value = (m.data || 0) + (c.data || 0)
  } catch (e) {
    // 未登录或接口异常时静默忽略，不打扰用户
  }
}

onMounted(() => {
  syncCart()
  syncUnread()
  unreadTimer = setInterval(syncUnread, 15000)
  // 点击页面其它区域时收起下拉菜单，符合常见交互预期
  document.addEventListener('click', closeMenuOnOutsideClick)
})
onUnmounted(() => {
  if (unreadTimer) clearInterval(unreadTimer)
  if (menuTimer) clearTimeout(menuTimer)
  document.removeEventListener('click', closeMenuOnOutsideClick)
})

function closeMenuOnOutsideClick(e) {
  if (showMenu.value && !e.target.closest('.user-wrap')) {
    showMenu.value = false
  }
}

watch(() => localStorage.getItem('user'), () => {
  user.value = JSON.parse(localStorage.getItem('user') || 'null')
  syncCart()
  syncUnread()
})

function logout() {
  localStorage.removeItem('token')
  localStorage.removeItem('user')
  user.value = null
  showMenu.value = false
  if (menuTimer) { clearTimeout(menuTimer); menuTimer = null }
  toast.success('已退出登录')
  router.push('/')
}

function doSearch() {
  const kw = keyword.value.trim()
  if (!kw) return
  router.push({ path: '/products', query: { keyword: kw } })
  keyword.value = ''
}
</script>

<style scoped>
.navbar {
  background: rgba(8, 8, 10, 0.92);
  backdrop-filter: blur(14px);
  color: var(--text);
  position: sticky;
  top: 0;
  /* 提高到 300：原先 100 会被部分页面的 sticky 筛选条（z-index 90 但层级上下文不同）
     或 Element Plus 弹层压住，导致下拉菜单"看得见却点不到" */
  z-index: 300;
  border-bottom: 1px solid var(--line);
}
.nav-topline {
  height: 2px;
  background: linear-gradient(90deg, var(--acid), var(--electric) 40%, var(--hot) 75%, transparent);
}
.nav-inner {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 0 24px;
  height: 66px;
  display: flex;
  align-items: center;
  /* 原来 34px 间距在 7 个导航项时过宽，收紧到 20px 给导航留出空间 */
  gap: 20px;
}
.logo {
  display: flex;
  flex-direction: column;
  cursor: pointer;
  line-height: 1.05;
  flex-shrink: 0;
  text-decoration: none;
}
.logo-mark {
  font-family: var(--font-display);
  font-size: 27px;
  font-weight: 900;
  letter-spacing: 1px;
  color: var(--text);
}
.logo-mark sup {
  font-size: 10px;
  color: var(--acid);
  vertical-align: super;
}
.logo-tag {
  font-family: var(--font-mono);
  font-size: 8.5px;
  letter-spacing: 2.5px;
  color: var(--text-3);
}
.nav-links {
  display: flex;
  gap: 4px;
  flex: 1;
  align-items: stretch;
}
.nav-item {
  display: flex;
  align-items: baseline;
  gap: 6px;
  padding: 22px 10px 20px;
  color: var(--text-2);
  text-decoration: none;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.5px;
  position: relative;
  transition: color 0.2s;
  /* 导航项增加到 7 个后，空间不足会让中文折行，
     强制不换行 + 不收缩，保证文字始终单行显示 */
  white-space: nowrap;
  flex-shrink: 0;
}
.nav-item em {
  font-style: normal;
  font-family: var(--font-mono);
  font-size: 9.5px;
  color: var(--text-4);
  letter-spacing: 0;
}
.nav-item::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 100%;
  bottom: 12px;
  height: 2px;
  background: var(--acid);
  box-shadow: 0 0 10px var(--acid-glow);
  transition: right 0.28s cubic-bezier(0.2, 0.8, 0.2, 1);
}
.nav-item.router-link-exact-active::after { right: 12px; }
.nav-item:hover,
.nav-item.router-link-exact-active { color: var(--text); }
.nav-item:hover em,
.nav-item.router-link-exact-active em { color: var(--acid); }

.nav-actions {
  display: flex;
  align-items: center;
  gap: 16px;
}
.nav-search {
  display: flex;
  align-items: center;
  border-bottom: 1px solid var(--line-strong);
  transition: border-color 0.2s;
}
.nav-search:focus-within { border-color: var(--acid); }
.search-input {
  width: 140px;
  background: transparent;
  border: none;
  outline: none;
  color: var(--text);
  font-size: 13px;
  letter-spacing: 0.5px;
  padding: 6px 4px;
  font-family: inherit;
}
.search-input::placeholder { color: var(--text-3); }
.search-btn {
  background: none;
  border: none;
  color: var(--text-3);
  font-family: var(--font-mono);
  font-size: 10.5px;
  letter-spacing: 2px;
  cursor: pointer;
  padding: 6px 2px 6px 8px;
  transition: color 0.2s;
}
.search-btn:hover { color: var(--acid); }

/* AI 入口：用酸性色描边突出，引导用户点击核心功能 */
.ai-btn {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 16px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 1px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.22s;
}
.ai-btn:hover {
  background: var(--acid);
  color: var(--ink);
  box-shadow: 0 0 24px var(--acid-glow);
}
.ai-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--acid);
  animation: pulse 1.8s ease-in-out infinite;
}
.ai-btn:hover .ai-dot { background: var(--ink); }
@keyframes pulse {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.35; transform: scale(0.75); }
}

.nav-btn {
  background: none;
  border: none;
  color: var(--text-2);
  font-size: 13.5px;
  letter-spacing: 1px;
  cursor: pointer;
  padding: 6px 2px;
  position: relative;
  font-family: inherit;
  transition: color 0.2s;
}
.nav-btn:hover { color: var(--acid); }
.btn-label { letter-spacing: 1.5px; }
.badge {
  position: absolute;
  top: -5px;
  right: -13px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 999px;
  background: var(--hot);
  color: #fff;
  font-family: var(--font-mono);
  font-size: 9.5px;
  line-height: 16px;
  text-align: center;
  font-weight: 700;
}
.icon-btn { font-size: 16px; padding: 4px 6px; }
.icon-btn .icon { font-size: 15px; }
.login-btn {
  padding: 8px 22px;
  border: 1px solid var(--line-strong);
  color: var(--text);
  transition: all 0.2s;
}
.login-btn:hover {
  border-color: var(--acid);
  color: var(--acid);
  background: rgba(217, 164, 65, 0.06);
}
.user-wrap {
  position: relative;
  /* 关键：为下拉菜单预留一个不可见的"桥接区"，
     使鼠标从按钮移向菜单的途中不会离开 .user-wrap，
     从而不会触发 mouseleave 导致菜单提前关闭。 */
  padding-bottom: 14px;
  margin-bottom: -14px;
}
.user-btn { display: flex; align-items: center; gap: 6px; }
.user-btn.active { color: var(--acid); }
.user-btn.active .caret { color: var(--acid); }
.caret { font-size: 9px; color: var(--text-3); }
.drop-menu {
  position: absolute;
  right: 0;
  /* 视觉上仍与按钮留 10px 间距，但该间距由 user-wrap 的 padding 覆盖，
     鼠标经过时依然处于容器内部，菜单不会关闭 */
  top: calc(100% + 10px);
  width: 158px;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  padding: 6px;
  box-shadow: 0 22px 55px rgba(0, 0, 0, 0.75);
  /* 提升层级：避免被其它页面的 sticky 元素（筛选条等）覆盖导致点不到 */
  z-index: 500;
}
/* 菜单顶部的透明延伸块，进一步保证鼠标移动路径连续 */
.drop-menu::before {
  content: '';
  position: absolute;
  top: -12px;
  left: 0;
  right: 0;
  height: 12px;
}
.drop-item {
  padding: 10px 14px;
  color: var(--text-2);
  font-size: 13.5px;
  letter-spacing: 0.5px;
  cursor: pointer;
  transition: all 0.18s;
  /* 避免拖拽/长按选中文字影响点击 */
  user-select: none;
}
.drop-item:hover {
  background: rgba(217, 164, 65, 0.1);
  color: var(--acid);
}
.drop-item.danger:hover {
  background: rgba(255, 45, 111, 0.14);
  color: var(--hot);
}

/* 下拉菜单里的分组分隔线（买家功能 / 管理功能 / 退出） */
.drop-sep {
  height: 1px;
  background: var(--line);
  margin: 6px 8px;
}

/* 主入口（个人中心）：加粗突出 */
.drop-item.strong {
  color: var(--text);
  font-weight: 700;
}

/* 管理类菜单项：用左侧竖条 + 小标签区分，避免管理员误以为这些是买家功能 */
.drop-item.admin {
  position: relative;
  padding-left: 22px;
}
.drop-item.admin::before {
  content: '';
  position: absolute;
  left: 10px;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 12px;
  background: var(--acid);
  opacity: 0.7;
}
.drop-item.admin:hover::before {
  opacity: 1;
}
.drop-enter-active, .drop-leave-active { transition: all 0.18s ease; }
.drop-enter-from, .drop-leave-to { opacity: 0; transform: translateY(-6px); }

.nav-marquee {
  padding: 6px 0;
  font-size: 11px;
  letter-spacing: 2.5px;
}

@media (max-width: 1080px) {
  .nav-inner { height: auto; min-height: 62px; flex-wrap: wrap; padding: 10px 16px 0; gap: 4px 12px; }
  .nav-links { order: 3; flex: 1 0 100%; overflow-x: auto; scrollbar-width: none; }
  .nav-item { padding: 11px 8px; white-space: nowrap; }
  .nav-actions { margin-left: auto; gap: 8px; }
  .search-input { width: 80px; }
}
@media (max-width: 600px) {
  .nav-actions { flex: 1; justify-content: end; min-width: 0; }
  .nav-search { min-width: 0; max-width: 120px; }
  .search-input { width: 100%; min-width: 0; }
  .nav-actions .ai-btn { display: none; }
  .nav-actions .nav-btn { padding-inline: 3px; white-space: nowrap; }
  .nav-actions .user-btn { max-width: 82px; overflow: hidden; text-overflow: ellipsis; }
}

/* 商家入口：用金色高亮区分于普通菜单 */
.drop-item.merchant {
  color: var(--acid);
  font-weight: 700;
}
.drop-item.merchant:hover {
  background: rgba(217, 164, 65, 0.14);
}
</style>
