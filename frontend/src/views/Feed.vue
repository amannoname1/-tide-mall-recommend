<template>
  <div class="feed-page">
    <NavBar />

    <div class="feed-wrap">
      <!-- 顶部：搜索 + 标签 -->
      <div class="feed-top">
        <div class="feed-tabs">
          <button class="ftab" :class="{ on: tab === 'recommend' }" @click="setTab('recommend')">推荐</button>
          <button class="ftab" :class="{ on: tab === 'video' }" @click="setTab('video')">视频</button>
          <button class="ftab" :class="{ on: tab === 'hot' }" @click="setTab('hot')">最热</button>
          <button class="ftab" :class="{ on: tab === 'new' }" @click="setTab('new')">最新</button>
          <button v-if="isLogin" class="ftab" :class="{ on: tab === 'mine' }" @click="setTab('mine')">我的</button>
        </div>
        <button class="publish-btn" @click="openCompose">
          <span class="pb-icon">+</span> 发布
        </button>
      </div>

      <!-- 社区内容分类：按内容类型分，跟电商风格无关 -->
      <div class="style-row">
        <button
          v-for="c in categories"
          :key="c.key"
          class="schip"
          :class="{ on: cate === c.key }"
          @click="pickCategory(c.key)"
        >
          <span class="sc-ico">{{ c.icon }}</span>{{ c.label }}
          <span class="sc-num" v-if="cateCount(c.key) > 0">{{ cateCount(c.key) }}</span>
        </button>
      </div>

      <!-- 瀑布流 -->
      <div class="masonry" v-if="visiblePosts.length">
        <div v-for="p in visiblePosts" :key="p.id" class="mcard" @click="openDetail(p)">
          <!-- 媒体区：真实穿搭照片 / 视频 -->
          <div class="mc-media" :style="{ aspectRatio: String(p.aspectRatio || 0.75) }">
            <video
              v-if="p.mediaType === 'video' && p.videoUrl"
              class="mc-video"
              :src="p.videoUrl"
              :poster="p.videoCover"
              muted
              loop
              playsinline
              preload="metadata"
              @mouseenter="playVideo($event)"
              @mouseleave="pauseVideo($event)"
            ></video>
            <img v-else-if="firstImage(p)" :src="firstImage(p)" :alt="p.title" loading="lazy" />
            <div v-else class="mc-noimg">TIDE</div>

            <!-- 穿搭标识：强调这是真人晒图而不是商品图 -->
            <span class="mc-badge look" v-if="p.mediaType !== 'video'">
              <span class="look-icon">◐</span>穿搭
            </span>
            <span class="mc-badge video" v-else>▶ 视频</span>
            <span class="mc-style" v-if="p.styleTag">{{ p.styleTag }}</span>

            <span class="mc-likes">♥ {{ p.likeCount || 0 }}</span>
          </div>

          <!-- 标题与作者 -->
          <div class="mc-body">
            <h3 class="mc-title">{{ p.title || truncate(p.content, 30) }}</h3>

            <!-- 关联商品：图片下方可点进去 -->
            <div class="mc-products" v-if="p.products && p.products.length">
              <div v-for="pr in p.products.slice(0, 2)" :key="pr.id"
                   class="mc-prod" @click.stop="$router.push('/product/' + pr.id)">
                <img :src="pr.image" :alt="pr.name" />
                <div class="mp-info">
                  <div class="mp-name">{{ pr.name }}</div>
                  <div class="mp-price">¥{{ pr.price }}</div>
                </div>
                <span class="mp-go">›</span>
              </div>
              <div class="mc-more" v-if="p.products.length > 2">
                还有 {{ p.products.length - 2 }} 件同款
              </div>
            </div>

            <div class="mc-foot">
              <span class="mc-author">
                <span class="mc-avatar">{{ (p.userName || '匿').charAt(0) }}</span>
                {{ p.userName }}
              </span>
              <span class="mc-cmt">💬 {{ p.commentCount || 0 }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 分页：每页 12 条 -->
      <div class="pager" v-if="total > pageSize">
        <button class="pg-btn" :disabled="page <= 1" @click="goPage(page - 1)">‹ 上一页</button>
        <div class="pg-nums">
          <button
            v-for="p in pageCount"
            :key="p"
            class="pg-num"
            :class="{ on: p === page }"
            @click="goPage(p)"
          >{{ p }}</button>
        </div>
        <button class="pg-btn" :disabled="page >= pageCount" @click="goPage(page + 1)">下一页 ›</button>
        <span class="pg-info">共 {{ total }} 条 · 第 {{ page }}/{{ pageCount }} 页</span>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">✦</div>
        <p>{{ loading ? '加载中…' : (cate === 'all' ? '还没有动态，来发第一篇吧' : '这个分类下还没有内容') }}</p>
      </div>
    </div>

    <!-- ============ 发布弹窗 ============ -->
    <transition name="fade">
      <div v-if="compose.open" class="modal-mask" @click.self="compose.open = false">
        <div class="modal">
          <header class="modal-head">
            <h3>发布动态</h3>
            <button class="modal-close" @click="compose.open = false">×</button>
          </header>
          <div class="modal-body">
            <!-- 媒体类型切换 -->
            <div class="type-switch">
              <button class="ts-btn" :class="{ on: compose.mediaType === 'image' }"
                      @click="compose.mediaType = 'image'">图片</button>
              <button class="ts-btn" :class="{ on: compose.mediaType === 'video' }"
                      @click="compose.mediaType = 'video'">视频</button>
            </div>

            <!-- 图片选择 -->
            <div class="field" v-if="compose.mediaType === 'image'">
              <span class="field-label">选择穿搭照片 <em>*</em></span>
              <div class="img-grid">
                <button v-for="img in imageOptions" :key="img"
                        class="img-opt" :class="{ on: compose.images === img }"
                        @click="compose.images = img">
                  <img :src="img" alt="" loading="lazy" />
                </button>
              </div>
              <input v-model="compose.images" class="field-input" style="margin-top:10px"
                     placeholder="或粘贴图片地址" />
            </div>

            <!-- 视频输入 -->
            <div class="field" v-else>
              <span class="field-label">视频地址 <em>*</em></span>
              <input v-model="compose.videoUrl" class="field-input"
                     placeholder="粘贴视频链接（如 /video/xx.mp4 或 http 地址）" />
              <span class="field-label" style="margin-top:12px">视频封面图</span>
              <input v-model="compose.videoCover" class="field-input"
                     placeholder="封面图地址，不填则用视频首帧" />
              <div class="video-preview" v-if="compose.videoUrl">
                <video :src="compose.videoUrl" :poster="compose.videoCover"
                       controls muted style="width:100%;max-height:260px;background:#000"></video>
              </div>
            </div>

            <label class="field">
              <span class="field-label">标题</span>
              <input v-model="compose.title" class="field-input" maxlength="60"
                     placeholder="给这条穿搭起个标题" />
            </label>

            <label class="field">
              <span class="field-label">内容 <em>*</em></span>
              <textarea v-model="compose.content" class="field-textarea" rows="4"
                        maxlength="1000" placeholder="分享穿搭心得、面料手感、尺码建议…"></textarea>
              <span class="field-count">{{ compose.content.length }}/1000</span>
            </label>

            <!-- 关联商品（可多选） -->
            <div class="field">
              <span class="field-label">关联商品（可多选，读者点图下面的商品直接跳转）</span>
              <div class="prod-picker">
                <button v-for="pr in productOptions" :key="pr.id"
                        class="pp-item" :class="{ on: compose.productIds.includes(pr.id) }"
                        @click="toggleProduct(pr.id)">
                  <img :src="pr.image" alt="" />
                  <span class="pp-name">{{ pr.name }}</span>
                  <span class="pp-check" v-if="compose.productIds.includes(pr.id)">✓</span>
                </button>
              </div>
              <span class="field-hint">已选 {{ compose.productIds.length }} 件</span>
            </div>

            <!-- 内容分类：必选，决定这条动态出现在哪个分类下 -->
            <div class="field">
              <span class="field-label">内容分类 <em>*</em></span>
              <div class="style-picker">
                <button v-for="c in categories.filter(x => x.key !== 'all')" :key="c.key"
                        class="sp-btn" :class="{ on: compose.postCate === c.key }"
                        @click="compose.postCate = c.key">
                  {{ c.icon }} {{ c.label }}
                </button>
              </div>
            </div>

            <div class="modal-actions">
              <button class="act-btn" @click="compose.open = false">取消</button>
              <button class="act-btn primary" :disabled="compose.submitting" @click="submitPost">
                {{ compose.submitting ? '发布中…' : '发布' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>

    <!-- ============ 详情弹窗 ============ -->
    <transition name="fade">
      <div v-if="detail.open" class="modal-mask" @click.self="detail.open = false">
        <div class="modal detail-modal" v-if="detail.data">
          <header class="modal-head">
            <h3>{{ detail.data.title || '动态详情' }}</h3>
            <button class="modal-close" @click="detail.open = false">×</button>
          </header>
          <div class="modal-body">
            <div class="dm-author">
              <span class="mc-avatar">{{ (detail.data.userName || '匿').charAt(0) }}</span>
              <span class="dm-name">{{ detail.data.userName }}</span>
              <span class="dm-time">{{ fmtTime(detail.data.createdAt) }}</span>
            </div>

            <!-- 媒体 -->
            <div class="dm-media">
              <video v-if="detail.data.mediaType === 'video' && detail.data.videoUrl"
                     :src="detail.data.videoUrl" :poster="detail.data.videoCover"
                     controls autoplay muted loop playsinline
                     style="width:100%;max-height:520px;background:#000"></video>
              <img v-else-if="detail.data.images" :src="firstImage(detail.data)" alt="" />
            </div>

            <p class="dm-content">{{ detail.data.content }}</p>

            <!-- 关联商品 -->
            <div class="dm-products" v-if="detail.data.products && detail.data.products.length">
              <div class="dm-prod" v-for="pr in detail.data.products" :key="pr.id"
                   @click="$router.push('/product/' + pr.id)">
                <img :src="pr.image" alt="" />
                <div class="dp-info">
                  <div class="dp-name">{{ pr.name }}</div>
                  <div class="dp-price">¥{{ pr.price }}</div>
                </div>
                <span class="dp-go">查看 →</span>
              </div>
            </div>

            <div class="dm-actions">
              <button class="like-btn" :class="{ liked: detail.data.liked }" @click="toggleLike(detail.data)">
                <span>{{ detail.data.liked ? '♥ 已赞' : '♡ 点赞' }}</span>
                <span class="num">{{ detail.data.likeCount || 0 }}</span>
              </button>
            </div>

            <!-- 评论 -->
            <div class="cm-section">
              <div class="cm-head">评论 {{ (detail.data.comments || []).length }}</div>
              <div class="cm-list" v-if="detail.data.comments && detail.data.comments.length">
                <div v-for="c in detail.data.comments" :key="c.id" class="cm-item">
                  <span class="cm-avatar">{{ (c.userName || '匿').charAt(0) }}</span>
                  <div class="cm-body">
                    <span class="cm-name">{{ c.userName }}</span>
                    <span class="cm-text">{{ c.content }}</span>
                  </div>
                </div>
              </div>
              <div class="cm-empty" v-else>还没有评论，来说两句</div>

              <div class="cm-input" v-if="isLogin">
                <input v-model="commentText" class="cm-field" placeholder="写评论…"
                       maxlength="200" @keyup.enter="submitComment" />
                <button class="cm-send" @click="submitComment">发送</button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import {
  getPostFeed, getPostDetail, createPost, likePost, commentPost,
  getMyPosts, getProducts
} from '../api'

const router = useRouter()
const route = useRoute()
const user = JSON.parse(localStorage.getItem('user') || 'null')
const isLogin = computed(() => !!localStorage.getItem('token'))

const styles = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']

/** 内置穿搭照片库：真实街拍，晒物社区优先使用这些图 */
const LOOK_PHOTOS = [
  '1040945', '1183266', '1681010', '2887766', '2896845',
  '2065195', '1040880', '2884884', '6311393'
]

const posts = ref([])
const tab = ref('recommend')
/** 当前选中的社区内容分类 */
const cate = ref('all')

/**
 * 社区内容分类。
 * 这里刻意不用"国潮/街头"等电商风格词——
 * 社区是用户晒穿搭的地方，按内容类型分更自然。
 */
const categories = [
  { key: 'all',     label: '全部',     icon: '◈' },
  { key: 'ootd',    label: '每日穿搭', icon: '◐' },
  { key: 'guide',   label: '穿搭教程', icon: '✎' },
  { key: 'haul',    label: '开箱晒单', icon: '▣' },
  { key: 'review',  label: '好物推荐', icon: '★' },
  { key: 'mix',     label: '配色灵感', icon: '◑' }
]
const loading = ref(true)
/** 分页：每页 12 条 */
const page = ref(1)
const pageSize = 12
const total = ref(0)
const imageOptions = ref([])
const productOptions = ref([])

const compose = reactive({
  open: false, mediaType: 'image', title: '', content: '', postCate: 'ootd',
  images: '', videoUrl: '', videoCover: '', styleTag: '', productIds: [], submitting: false
})

const detail = reactive({ open: false, data: null })
const commentText = ref('')

async function load() {
  loading.value = true
  try {
    if (tab.value === 'mine') {
      if (!isLogin.value) { tab.value = 'recommend'; return }
      const res = await getMyPosts(user.id)
      posts.value = res.data || []
      return
    }
    // video 标签只保留视频类动态
    const res = await getPostFeed({
      type: tab.value === 'hot' ? 'hot' : 'new',
      // 社区按内容分类筛选，不走电商风格参数
      userId: user?.id,
      page: page.value,
      size: pageSize
    })
    let list = (res.data && res.data.list) || []
    // 后端返回的总数用于分页
    total.value = Number((res.data && res.data.total) || list.length)
    if (tab.value === 'video') {
      list = list.filter(x => x.mediaType === 'video')
    }
    posts.value = list
  } finally {
    loading.value = false
  }
}

/** 总页数 */
const pageCount = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

/** 翻页并滚回顶部，否则用户会停在页面中间 */
function goPage(p) {
  if (p < 1 || p > pageCount.value || p === page.value) return
  page.value = p
  load().then(() => {
    window.scrollTo({ top: 0, behavior: 'smooth' })
  })
}

function setTab(t) {
  tab.value = t
  page.value = 1
  load()
}

function pickCategory(k) {
  cate.value = k
  page.value = 1
}

/** 分类计数：按内容关键词粗略归类，纯前端展示用 */
function cateCount(key) {
  if (key === 'all') return posts.value.length
  return posts.value.filter(p => guessCategory(p) === key).length
}

/**
 * 取动态的分类：优先后端返回的 postCate（发布时选定），
 * 没有时退回 ootd，而不是靠关键词瞎猜。
 */
function guessCategory(p) {
  return p.postCate || 'ootd'
}

/** 按分类过滤后的列表 */
const visiblePosts = computed(() => {
  if (cate.value === 'all') return posts.value
  return posts.value.filter(p => guessCategory(p) === cate.value)
})

function firstImage(p) {
  if (!p) return ''
  if (p.images) return String(p.images).split(',')[0]
  return p.videoCover || ''
}

function truncate(s, n) {
  if (!s) return ''
  return s.length > n ? s.slice(0, n) + '…' : s
}

/** 悬停播放视频，离开暂停——列表里多个视频同时播放会很吵 */
function playVideo(e) {
  const v = e.target
  if (v && v.play) v.play().catch(() => {})
}
function pauseVideo(e) {
  const v = e.target
  if (v && v.pause) v.pause()
}

async function openCompose() {
  if (!isLogin.value) {
    router.push({ path: '/login', query: { redirect: '/feed' } })
    return
  }
  compose.open = true
  compose.mediaType = 'image'
  compose.title = ''
  compose.content = ''
  compose.images = ''
  compose.videoUrl = ''
  compose.videoCover = ''
  compose.styleTag = ''
  compose.postCate = 'ootd'
  compose.productIds = []

  if (!imageOptions.value.length) {
    // 优先展示「穿搭照片库」，这些才是晒物该用的图；
    // 商品白底图作为补充，放在后面。
    const looks = []
    for (const id of LOOK_PHOTOS) {
      looks.push('/img/look/' + id + '.jpg')
    }
    try {
      const res = await getProducts({ page: 1, size: 100 })
      const list = (res.data && res.data.list) || []
      productOptions.value = list
      const productImgs = list.map(x => x.image).filter(Boolean).slice(0, 12)
      imageOptions.value = [...looks, ...productImgs]
    } catch (e) {
      imageOptions.value = looks
    }
  }
}

function toggleProduct(id) {
  const i = compose.productIds.indexOf(id)
  if (i >= 0) compose.productIds.splice(i, 1)
  else compose.productIds.push(id)
}

async function submitPost() {
  if (!compose.content.trim()) {
    toast.warning('请填写内容')
    return
  }
  if (compose.mediaType === 'image' && !compose.images) {
    toast.warning('请选择图片')
    return
  }
  if (compose.mediaType === 'video' && !compose.videoUrl) {
    toast.warning('请填写视频地址')
    return
  }

  compose.submitting = true
  try {
    const res = await createPost({
      userId: user.id,
      productIds: compose.productIds,
      title: compose.title,
      content: compose.content,
      images: compose.images,
      styleTag: compose.styleTag,
      postCate: compose.postCate,
      mediaType: compose.mediaType,
      videoUrl: compose.videoUrl,
      videoCover: compose.videoCover,
      aspectRatio: compose.mediaType === 'video' ? 1.333 : 0.75
    })
    const d = res.data || {}
    if (d.success) {
      toast.success('发布成功')
      compose.open = false
      load()
    } else {
      toast.warning(d.message || '发布失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发布失败')
  } finally {
    compose.submitting = false
  }
}

async function toggleLike(p) {
  if (!isLogin.value) { toast.warning('请先登录'); return }
  try {
    const res = await likePost(p.id, user.id)
    const d = res.data || {}
    p.liked = d.liked
    p.likeCount = d.likeCount
  } catch (e) { /* 忽略 */ }
}

async function openDetail(p) {
  detail.open = true
  detail.data = null
  try {
    const res = await getPostDetail(p.id, user?.id)
    detail.data = res.data
  } catch (e) {
    toast.warning('加载失败')
    detail.open = false
  }
}

async function submitComment() {
  const t = commentText.value.trim()
  if (!t) return
  try {
    const res = await commentPost(detail.data.id, user.id, t)
    if ((res.data || {}).success) {
      toast.success('评论成功')
      commentText.value = ''
      const again = await getPostDetail(detail.data.id, user.id)
      detail.data = again.data
      const target = posts.value.find(x => x.id === detail.data.id)
      if (target) target.commentCount = (detail.data.comments || []).length
    }
  } catch (e) {
    toast.warning('评论失败')
  }
}

function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(() => {
  load()
  if (/^\d+$/.test(String(route.query.post || ''))) openDetail({ id: Number(route.query.post) })
})
</script>

<style scoped>
.feed-page { min-height: 100vh; background: var(--ink); }
.feed-wrap { max-width: 1240px; margin: 0 auto; padding: 26px 28px 80px; }

/* 顶部标签 */
.feed-top {
  display: flex; align-items: center; justify-content: space-between;
  gap: 16px; padding-bottom: 16px; border-bottom: 1px solid var(--line);
  flex-wrap: wrap;
}
.feed-tabs { display: flex; gap: 26px; }
.ftab {
  position: relative;
  padding: 6px 0;
  background: none; border: none;
  color: var(--text-3);
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
  transition: color 0.2s;
}
.ftab:hover { color: var(--text); }
.ftab.on { color: var(--text); }
.ftab.on::after {
  content: '';
  position: absolute; left: 50%; bottom: -17px; transform: translateX(-50%);
  width: 22px; height: 2px;
  background: var(--acid);
  box-shadow: 0 0 8px var(--acid-glow);
}
.publish-btn {
  display: flex; align-items: center; gap: 7px;
  padding: 9px 20px;
  background: var(--acid); border: none; color: var(--ink);
  font-size: 13px; font-weight: 800; cursor: pointer; font-family: inherit;
  transition: all 0.2s;
}
.publish-btn:hover { background: #fff; }
.pb-icon { font-size: 15px; line-height: 1; }

/* 风格筛选 */
/* 社区分类行：均分整行宽度，右侧不留空白 */
.style-row {
  display: flex;
  gap: 8px;
  margin: 16px 0 22px;
  border-bottom: 1px solid var(--line);
  padding-bottom: 16px;
}
.schip {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 11px 8px;
  background: transparent;
  border: 1px solid var(--line);
  color: var(--text-3);
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
  white-space: nowrap;
}
.schip:hover {
  border-color: var(--acid);
  color: var(--acid);
  background: rgba(217, 164, 65, 0.06);
}
.schip.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}
.sc-ico { font-size: 13px; line-height: 1; opacity: 0.85; }
.sc-num {
  font-family: var(--font-mono);
  font-size: 9.5px;
  padding: 1px 5px;
  background: rgba(255, 255, 255, 0.12);
  color: inherit;
}
.schip.on .sc-num { background: rgba(0, 0, 0, 0.18); }
@media (max-width: 800px) {
  .style-row { flex-wrap: wrap; }
  .schip { flex: 1 1 calc(33.33% - 8px); }
}


/* 瀑布流：CSS columns 实现，卡片高度自适应 */
.masonry { column-count: 4; column-gap: 16px; }
@media (max-width: 1100px) { .masonry { column-count: 3; } }
@media (max-width: 780px) { .masonry { column-count: 2; } }

.mcard {
  break-inside: avoid;
  display: block;
  margin-bottom: 16px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.22s;
  overflow: hidden;
}
.mcard:hover { border-color: rgba(217,164,65,0.5); }

.mc-media {
  position: relative;
  background: var(--ink-2);
  overflow: hidden;
  width: 100%;
}
.mc-video, .mc-media img {
  width: 100%; height: 100%;
  object-fit: cover;
  display: block;
}
.mc-noimg {
  width: 100%; height: 100%;
  display: flex; align-items: center; justify-content: center;
  font-family: var(--font-display); font-size: 18px;
  color: var(--text-4); letter-spacing: 2px;
  min-height: 180px;
}
.mc-badge {
  position: absolute; top: 9px; left: 9px;
  font-family: var(--font-mono); font-size: 9px;
  padding: 2px 8px;
  letter-spacing: 0.3px;
}
.mc-badge.style {
  color: var(--acid);
  background: rgba(15,12,10,0.85);
  border: 1px solid rgba(217,164,65,0.5);
}
/* 穿搭标识：强调真人晒图 */
.mc-badge.look {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #fff;
  background: rgba(15,12,10,0.72);
  border: 1px solid rgba(255,255,255,0.3);
  backdrop-filter: blur(4px);
}
.look-icon { color: var(--acid); font-size: 8px; }
/* 风格标签移到右上角，避免和穿搭标识挤在一起 */
.mc-style {
  position: absolute;
  top: 9px;
  right: 9px;
  font-family: var(--font-mono);
  font-size: 9px;
  padding: 2px 8px;
  color: var(--acid);
  background: rgba(15,12,10,0.82);
  border: 1px solid rgba(217,164,65,0.5);
  backdrop-filter: blur(4px);
}
.mc-badge.video {
  color: #fff;
  background: rgba(194,90,58,0.9);
  font-weight: 700;
}
.mc-likes {
  position: absolute; right: 9px; bottom: 9px;
  font-family: var(--font-mono); font-size: 10px;
  color: #fff;
  background: rgba(15,12,10,0.75);
  padding: 2px 8px;
}

.mc-body { padding: 11px 12px 13px; }
.mc-title {
  font-size: 13px; font-weight: 700; color: var(--text);
  line-height: 1.5; margin: 0;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;
  overflow: hidden;
}

/* 关联商品（图片下方） */
.mc-products { margin-top: 10px; display: flex; flex-direction: column; gap: 7px; }
.mc-prod {
  display: flex; align-items: center; gap: 9px;
  padding: 6px 8px;
  background: rgba(217,164,65,0.08);
  border: 1px solid rgba(217,164,65,0.25);
  transition: all 0.18s;
}
.mc-prod:hover {
  background: rgba(217,164,65,0.16);
  border-color: var(--acid);
}
.mc-prod img {
  width: 38px; height: 38px; object-fit: cover; flex-shrink: 0;
  background: var(--ink-2);
}
.mp-info { flex: 1; min-width: 0; }
.mp-name {
  font-size: 11px; color: var(--text-2);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.mp-price {
  font-family: var(--font-mono); font-size: 11px;
  color: var(--acid); margin-top: 2px;
}
.mp-go { color: var(--acid); font-size: 15px; flex-shrink: 0; }
.mc-more {
  font-family: var(--font-mono); font-size: 9.5px;
  color: var(--text-4); padding-left: 2px;
}

.mc-foot {
  display: flex; align-items: center; justify-content: space-between;
  margin-top: 11px; padding-top: 9px;
  border-top: 1px solid var(--line);
}
.mc-author {
  display: flex; align-items: center; gap: 6px;
  font-size: 11px; color: var(--text-3);
}
.mc-avatar {
  width: 19px; height: 19px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--acid);
  font-size: 9px; font-weight: 700;
}
.mc-cmt {
  font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4);
}

.empty { text-align: center; padding: 100px 20px; }
.empty-ico { font-size: 44px; color: var(--acid); opacity: 0.5; margin-bottom: 14px; }
.empty p { color: var(--text-3); font-size: 14px; }

/* ===== 弹窗 ===== */
.modal-mask {
  position: fixed; inset: 0; z-index: 1000;
  background: rgba(4,4,6,0.86);
  backdrop-filter: blur(4px);
  display: flex; align-items: center; justify-content: center;
  padding: 20px;
}
.modal {
  width: 580px; max-width: 100%; max-height: 90vh; overflow-y: auto;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
}
.detail-modal { width: 640px; }
.modal-head {
  position: sticky; top: 0; z-index: 1;
  display: flex; align-items: center; justify-content: space-between;
  padding: 17px 22px;
  border-bottom: 1px solid var(--line);
  background: var(--ink-3);
}
.modal-head h3 {
  font-family: var(--font-display); font-size: 16px; margin: 0; color: var(--text);
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap; padding-right: 12px;
}
.modal-close {
  background: none; border: none; color: var(--text-3);
  font-size: 22px; cursor: pointer; line-height: 1; flex-shrink: 0;
}
.modal-close:hover { color: var(--hot); }
.modal-body { padding: 20px 22px 22px; }

/* 媒体类型切换 */
.type-switch { display: flex; gap: 8px; margin-bottom: 18px; }
.ts-btn {
  flex: 1;
  padding: 10px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.ts-btn.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }

.field { display: block; margin-bottom: 16px; position: relative; }
.field-label {
  display: block;
  font-family: var(--font-mono);
  font-size: 10px; letter-spacing: 1px;
  color: var(--text-3); margin-bottom: 8px;
}
.field-label em { color: var(--hot); font-style: normal; }
.field-input, .field-textarea {
  width: 100%;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 10px 13px;
  font-size: 13.5px;
  outline: none;
  font-family: inherit;
  box-sizing: border-box;
  transition: border-color 0.2s;
}
.field-input:focus, .field-textarea:focus { border-color: var(--acid); }
.field-textarea { resize: vertical; line-height: 1.7; }
.field-count {
  position: absolute; right: 10px; bottom: 8px;
  font-family: var(--font-mono); font-size: 10px; color: var(--text-4);
}
.field-hint {
  display: block; margin-top: 7px;
  font-family: var(--font-mono); font-size: 10px; color: var(--text-4);
}

.img-grid {
  display: grid; grid-template-columns: repeat(6, 1fr); gap: 7px;
}
.img-opt {
  aspect-ratio: 1; padding: 0; overflow: hidden;
  background: var(--ink-2);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.18s;
}
.img-opt img { width: 100%; height: 100%; object-fit: cover; display: block; }
.img-opt:hover { border-color: var(--acid); }
.img-opt.on { border-color: var(--acid); box-shadow: 0 0 0 2px var(--acid-glow); }

.video-preview { margin-top: 12px; border: 1px solid var(--line); }

/* 商品多选 */
.prod-picker {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  max-height: 200px;
  overflow-y: auto;
  padding: 3px;
}
.pp-item {
  position: relative;
  padding: 0;
  background: var(--ink-2);
  border: 1px solid var(--line);
  cursor: pointer;
  overflow: hidden;
  transition: all 0.18s;
}
.pp-item img { width: 100%; aspect-ratio: 1; object-fit: cover; display: block; }
.pp-name {
  display: block;
  font-size: 9.5px;
  color: var(--text-3);
  padding: 4px 5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.pp-item:hover { border-color: var(--acid); }
.pp-item.on { border-color: var(--acid); box-shadow: 0 0 0 2px var(--acid-glow); }
.pp-check {
  position: absolute; top: 4px; right: 4px;
  width: 16px; height: 16px;
  display: flex; align-items: center; justify-content: center;
  background: var(--acid); color: var(--ink);
  font-size: 10px; font-weight: 800;
}

.style-picker { display: flex; gap: 7px; flex-wrap: wrap; }
.sp-btn {
  padding: 6px 14px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-size: 12px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.sp-btn:hover { border-color: var(--acid); color: var(--acid); }
.sp-btn.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }

.modal-actions {
  display: flex; justify-content: flex-end; gap: 10px;
  margin-top: 20px; padding-top: 16px;
  border-top: 1px solid var(--line);
}
.act-btn {
  padding: 9px 20px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.act-btn:hover { border-color: var(--acid); color: var(--acid); }
.act-btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.act-btn.primary:hover { background: #fff; }
.act-btn:disabled { opacity: 0.6; cursor: not-allowed; }

/* 详情 */
.dm-author { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
.dm-author .mc-avatar { width: 30px; height: 30px; font-size: 12px; }
.dm-name { font-size: 13.5px; font-weight: 700; color: var(--text); }
.dm-time { margin-left: auto; font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); }
.dm-media { margin-bottom: 16px; background: #000; }
.dm-media img { width: 100%; max-height: 520px; object-fit: contain; display: block; }
.dm-content {
  font-size: 14px; line-height: 1.85; color: var(--text-2);
  margin: 0 0 16px; white-space: pre-wrap; word-break: break-word;
}
.dm-products { display: flex; flex-direction: column; gap: 9px; margin-bottom: 18px; }
.dm-prod {
  display: flex; align-items: center; gap: 12px;
  padding: 10px 12px;
  background: rgba(217,164,65,0.08);
  border: 1px solid rgba(217,164,65,0.28);
  cursor: pointer;
  transition: all 0.18s;
}
.dm-prod:hover { border-color: var(--acid); background: rgba(217,164,65,0.14); }
.dm-prod img { width: 52px; height: 52px; object-fit: cover; flex-shrink: 0; }
.dp-info { flex: 1; min-width: 0; }
.dp-name {
  font-size: 13px; color: var(--text);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.dp-price {
  font-family: var(--font-mono); font-size: 13px; color: var(--acid); margin-top: 4px;
}
.dp-go { font-size: 11.5px; color: var(--acid); flex-shrink: 0; }

.dm-actions {
  display: flex; gap: 10px;
  padding-bottom: 16px; border-bottom: 1px solid var(--line);
}
.like-btn {
  display: flex; align-items: center; gap: 8px;
  padding: 8px 18px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.like-btn:hover, .like-btn.liked {
  border-color: var(--hot); color: var(--hot);
}
.like-btn.liked { background: rgba(194,90,58,0.1); }
.like-btn .num { font-family: var(--font-mono); font-size: 12px; }

.cm-section { padding-top: 16px; }
.cm-head {
  font-family: var(--font-mono); font-size: 10.5px;
  letter-spacing: 1px; color: var(--text-3); margin-bottom: 14px;
}
.cm-list { display: flex; flex-direction: column; gap: 13px; margin-bottom: 16px; }
.cm-item { display: flex; gap: 10px; }
.cm-avatar {
  width: 26px; height: 26px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--acid);
  font-size: 10px; font-weight: 700;
}
.cm-body { flex: 1; min-width: 0; }
.cm-name { font-size: 12px; font-weight: 700; color: var(--text-2); margin-right: 8px; }
.cm-text { font-size: 13px; color: var(--text-2); line-height: 1.7; }
.cm-empty { font-size: 12.5px; color: var(--text-4); padding: 14px 0; }
.cm-input { display: flex; gap: 9px; margin-top: 6px; }
.cm-field {
  flex: 1;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 10px 13px;
  font-size: 13px;
  outline: none;
  font-family: inherit;
}
.cm-field:focus { border-color: var(--acid); }
.cm-send {
  padding: 0 22px;
  background: var(--acid);
  border: none; color: var(--ink);
  font-size: 12.5px; font-weight: 700;
  cursor: pointer; font-family: inherit;
}
.cm-send:hover { background: #fff; }

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

/* ===== 分页 ===== */
.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin-top: 34px;
  padding-top: 24px;
  border-top: 1px solid var(--line);
  flex-wrap: wrap;
}
.pg-btn {
  padding: 8px 18px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.pg-btn:hover:not(:disabled) { border-color: var(--acid); color: var(--acid); }
.pg-btn:disabled { opacity: 0.35; cursor: not-allowed; }
.pg-nums { display: flex; gap: 5px; }
.pg-num {
  min-width: 34px;
  height: 34px;
  padding: 0 8px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-family: var(--font-mono);
  font-size: 12.5px;
  cursor: pointer;
  transition: all 0.18s;
}
.pg-num:hover { border-color: var(--acid); color: var(--acid); }
.pg-num.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}
.pg-info {
  margin-left: 10px;
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
</style>
