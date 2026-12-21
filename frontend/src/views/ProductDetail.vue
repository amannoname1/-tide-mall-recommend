<template>
  <div>
    <NavBar />
    <div class="detail-page" v-if="detail">
      <el-row :gutter="40">
        <el-col :md="11">
          <!-- 可放大查看的商品主图 -->
          <div class="gallery">
            <div class="main-img">
              <el-image
                :src="detail.product.image"
                :alt="detail.product.name"
                fit="contain"
                :preview-src-list="detail.product.image ? [detail.product.image] : []"
              >
                <template #error><div class="img-error">商品图片待补充</div></template>
              </el-image>
            </div>
          </div>
        </el-col>
        <el-col :md="13">
          <div class="style-tag">{{ detail.product.styleTag }}</div>
          <h1 class="name">{{ detail.product.name }}</h1>
          <div class="subtitle">{{ detail.product.subtitle }}</div>
          <div class="price-row">
            <span class="price">¥{{ detail.product.price }}</span>
            <span v-if="detail.product.originalPrice" class="original">¥{{ detail.product.originalPrice }}</span>
            <span class="sales">已售 {{ detail.product.sales }} 件</span>
          </div>
          <div class="meta" v-if="detail.brand">
            <span class="meta-label">品牌</span>{{ detail.brand.name }}
          </div>
          <div class="meta"><span class="meta-label">分类</span>{{ detail.product.category }}</div>
          <div class="meta"><span class="meta-label">库存</span>{{ availableStock }} 件</div>

          <!-- 尺码选择与助手 -->
          <div class="size-block" v-if="sizeChart.length">
            <div class="size-head">
              <span class="sz-label">尺码</span>
              <span class="sz-count">{{ sizeChart.length }} 个可选</span>
              <button class="sz-help" @click="toggleSizePanel">
                {{ sizePanelOpen ? '收起尺码助手' : '尺码助手 · 帮我选' }}
              </button>
            </div>

            <div class="size-chips">
              <button
                v-for="s in sizeChart"
                :key="s.id"
                class="sz-chip"
                :class="{ on: selectedSize === s.sizeLabel, rec: sizeHint.recommended === s.sizeLabel }"
                :aria-pressed="selectedSize === s.sizeLabel"
                @click="selectedSize = s.sizeLabel"
              >
                {{ s.sizeLabel }}
                <small v-if="!s.stock">缺货</small>
                <span v-if="sizeHint.recommended === s.sizeLabel" class="rec-dot">推荐</span>
              </button>
            </div>

            <!-- 推荐结果提示 -->
            <div class="sz-tip" v-if="selectedSize && sizeHint.recommended" :class="sizeHint.confidence">
              <span class="tip-icon">◎</span>
              <div>
                <div class="tip-main">
                  根据你的身材，建议选 <strong>{{ sizeHint.recommended }}</strong>
                  <span class="conf-tag">{{ sizeHint.confidence === 'high' ? '精确匹配' : '参考建议' }}</span>
                </div>
                <div class="tip-sub">{{ sizeHint.reason }}</div>
              </div>
            </div>

            <!-- 尺码助手展开面板 -->
            <transition name="sizeSlide">
              <div v-if="sizePanelOpen" class="size-panel">
                <div class="sp-row">
                  <label class="sp-field">
                    <span>身高 (cm)</span>
                    <input v-model.number="bodyForm.height" type="number" min="120" max="230" placeholder="如 175" />
                  </label>
                  <label class="sp-field">
                    <span>体重 (kg)</span>
                    <input v-model.number="bodyForm.weight" type="number" min="30" max="200" placeholder="如 68" />
                  </label>
                  <label class="sp-field">
                    <span>体型</span>
                    <select v-model="bodyForm.bodyType">
                      <option value="">未选择</option>
                      <option value="偏瘦">偏瘦</option>
                      <option value="标准">标准</option>
                      <option value="偏壮">偏壮</option>
                    </select>
                  </label>
                  <button class="sp-go" :disabled="sizeLoading" @click="runSizeRecommend">
                    {{ sizeLoading ? '计算中…' : '推荐尺码' }}
                  </button>
                </div>

                <!-- 尺码表 -->
                <div class="size-table">
                  <table>
                    <thead>
                      <tr>
                        <th>尺码</th>
                        <th v-if="sizeChart[0].chest">胸围</th>
                        <th v-if="sizeChart[0].shoulder">肩宽</th>
                        <th v-if="sizeChart[0].waist">腰围</th>
                        <th v-if="sizeChart[0].hip">臀围</th>
                        <th>衣/裤长</th>
                        <th>建议身高</th>
                        <th>建议体重</th>
                      </tr>
                    </thead>
                    <tbody>
                      <tr v-for="s in sizeChart" :key="s.id"
                          :class="{ hl: sizeHint.recommended === s.sizeLabel }">
                        <td class="td-size">{{ s.sizeLabel }}</td>
                        <td v-if="sizeChart[0].chest">{{ s.chest || '—' }}</td>
                        <td v-if="sizeChart[0].shoulder">{{ s.shoulder || '—' }}</td>
                        <td v-if="sizeChart[0].waist">{{ s.waist || '—' }}</td>
                        <td v-if="sizeChart[0].hip">{{ s.hip || '—' }}</td>
                        <td>{{ s.length || '—' }}</td>
                        <td>{{ s.heightMin && s.heightMax ? s.heightMin + '-' + s.heightMax : '—' }}</td>
                        <td>{{ s.weightMin && s.weightMax ? s.weightMin + '-' + s.weightMax : '—' }}</td>
                      </tr>
                    </tbody>
                  </table>
                </div>
              </div>
            </transition>
          </div>

          <div class="buy-row">
            <el-input-number v-model="quantity" :min="1" :max="Math.max(availableStock, 1)" />
            <button class="buy-btn primary" :disabled="!availableStock" @click="addToCart">
              加入购物车 <span class="arrow">→</span>
            </button>
            <button
              v-if="isLogin"
              class="buy-btn ghost"
              :class="{ favorited: isFav }"
              @click="toggleFavorite"
            >
              {{ isFav ? '已收藏 ♥' : '收藏 ♡' }}
            </button>
          </div>

          <div v-if="isLogin" class="store-alerts">
            <button v-if="selectedSize && !availableStock" class="buy-btn ghost" @click="saveAlert('stock')">
              {{ selectedSize }} 码补货提醒
            </button>
            <form @submit.prevent="saveAlert('price')">
              <label for="target-price">目标价 ¥</label>
              <input id="target-price" v-model.number="targetPrice" type="number" required min="0.01" max="99999999.99" step="0.01" />
              <button class="buy-btn ghost">订阅降价提醒</button>
            </form>
          </div>

          <!-- 店铺信息：点进去看该店全部商品 -->
          <div v-if="shop" class="shop-card" @click="$router.push('/shop/' + shop.id)">
            <img class="sc-logo" :src="shop.logo" :alt="shop.name" />
            <div class="sc-body">
              <div class="sc-name">
                {{ shop.name }}
                <span class="sc-type" v-if="shop.shopType === 0">品牌旗舰店</span>
                <span class="sc-type personal" v-else>个人卖家</span>
              </div>
              <div class="sc-meta">
                {{ shop.productCount }} 件商品
                <span v-if="shop.ratingAvg"> · ★{{ shop.ratingAvg }}</span>
                <span v-if="shop.followerCount"> · {{ shop.followerCount }} 粉丝</span>
              </div>
            </div>
            <span class="sc-go">进店 →</span>
          </div>

          <!-- 鉴定标识（仿得物"已鉴定正品"） -->
          <div v-if="cert.verified" class="cert-badge" @click="showCert = true">
            <span class="cert-shield">◆</span>
            <div class="cert-text">
              <div class="cert-title">平台已鉴定 · 正品保障</div>
              <div class="cert-sub">
                鉴定码 {{ cert.certNo }} · {{ cert.inspector }}
              </div>
            </div>
            <span class="cert-more">查看证书 →</span>
          </div>

          <!-- 盘口：最低卖价 / 最高买价 -->
          <div class="market" v-if="market">
            <div class="market-item">
              <span class="m-label">最低卖价</span>
              <span class="m-value sell">{{ market.lowestSell ? '¥' + market.lowestSell : '暂无' }}</span>
            </div>
            <div class="market-item">
              <span class="m-label">最高求购</span>
              <span class="m-value buy">{{ market.highestBuy ? '¥' + market.highestBuy : '暂无' }}</span>
            </div>
            <div class="market-item">
              <span class="m-label">在售</span>
              <span class="m-value">{{ market.sellCount }} 件</span>
            </div>
          </div>

          <!-- 求购入口（仿得物"我要出价"） -->
          <div class="ask-row" v-if="isLogin">
            <button class="ask-toggle" @click="askOpen = !askOpen">
              <span class="ask-icon">↓</span>
              我要出价求购
              <span class="ask-hint">出价高于最低卖价可立即成交</span>
            </button>
            <div v-if="askOpen" class="ask-panel">
              <div class="ask-form">
                <div class="ask-field">
                  <label>我的出价</label>
                  <input v-model.number="askPrice" type="number" min="1" placeholder="输入你的心理价位" />
                </div>
                <div class="ask-field small">
                  <label>数量</label>
                  <input v-model.number="askQty" type="number" min="1" value="1" />
                </div>
                <button class="buy-btn primary" :disabled="asking" @click="submitAsk">
                  {{ asking ? '提交中…' : '提交出价' }}
                </button>
              </div>
              <div class="ask-tip" v-if="market && market.lowestSell">
                当前最低卖价 ¥{{ market.lowestSell }}{{ askPrice && askPrice >= Number(market.lowestSell) ? '，你的出价可立即成交' : '，低于此价将挂单等待卖家接单' }}
              </div>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 价格走势 -->
      <div class="trend-section" v-if="priceTrend.length">
        <div class="section-head">
          <h3>价格走势</h3>
          <span class="note">近 30 天成交均价 · 共 {{ priceTrend.length }} 天有成交</span>
        </div>
        <div class="trend-chart" ref="trendRef"></div>
      </div>

      <div class="desc-section">
        <h3>商品详情</h3>
        <p>{{ detail.product.description }}</p>
      </div>

      <!-- ============ 买家评价 ============ -->
      <div class="review-section">
        <div class="section-head">
          <h3>买家评价</h3>
          <span class="note" v-if="reviewSummary.count">
            {{ reviewSummary.count }} 条评价
          </span>
          <!-- 写评价入口：买过才能评，没买过给出提示 -->
          <button class="write-review" @click="openWriteReview">写评价</button>
        </div>

        <!-- 评分概览 -->
        <div class="review-overview" v-if="reviewSummary.count">
          <div class="ro-score">
            <div class="ro-avg">{{ reviewSummary.avg }}</div>
            <div class="ro-stars">
              <span v-for="i in 5" :key="i" class="star"
                    :class="{ on: i <= Math.round(reviewSummary.avg) }">★</span>
            </div>
            <div class="ro-count">共 {{ reviewSummary.count }} 人评价</div>
          </div>
          <div class="ro-dist">
            <div v-for="(n, i) in reviewSummary.dist" :key="i" class="dist-row">
              <span class="dist-label">{{ 5 - i }} 星</span>
              <div class="dist-bar">
                <div class="dist-fill" :style="{ width: barPct(n) + '%' }"></div>
              </div>
              <span class="dist-num">{{ n }}</span>
            </div>
          </div>
          <div class="ro-good">
            <div class="good-rate">{{ reviewSummary.goodRate }}<small>%</small></div>
            <div class="good-label">好评率</div>
          </div>
        </div>

        <!-- 评分筛选 -->
        <div class="review-filter" v-if="reviewSummary.count">
          <button class="rf-btn" :class="{ on: reviewRating === null }"
                  @click="filterReview(null)">全部</button>
          <button v-for="r in [5,4,3,2,1]" :key="r" class="rf-btn"
                  :class="{ on: reviewRating === r }"
                  @click="filterReview(r)">
            {{ r }} 星
          </button>
        </div>

        <!-- 评价列表 -->
        <div class="review-list" v-if="reviews.length">
          <div v-for="rv in reviews" :key="rv.id" class="review-item">
            <div class="ri-avatar">{{ (rv.userName || '匿').charAt(0) }}</div>
            <div class="ri-body">
              <div class="ri-top">
                <span class="ri-name">{{ rv.userName }}</span>
                <span class="ri-stars">
                  <span v-for="i in 5" :key="i" class="star"
                        :class="{ on: i <= rv.rating }">★</span>
                </span>
                <span class="ri-time">{{ formatDate(rv.createdAt) }}</span>
              </div>
              <div class="ri-content">{{ rv.content }}</div>
              <!-- 官方回复 -->
              <div class="ri-reply" v-if="rv.reply">
                <span class="reply-tag">官方回复</span>
                <span>{{ rv.reply }}</span>
              </div>
              <!-- 有用 / 没用：同一个按钮再点是取消，点另一个是切换 -->
              <div class="ri-votes">
                <button
                  class="ri-vote up"
                  :class="{ on: rv.myVote === 1 }"
                  :disabled="!isLogin || rv.userId === user?.id"
                  @click="doVote(rv, 1)"
                >
                  👍 有用 <span v-if="rv.helpful">{{ rv.helpful }}</span>
                </button>
                <button
                  class="ri-vote down"
                  :class="{ on: rv.myVote === -1 }"
                  :disabled="!isLogin || rv.userId === user?.id"
                  @click="doVote(rv, -1)"
                >
                  👎 没用 <span v-if="rv.unhelpful">{{ rv.unhelpful }}</span>
                </button>
              </div>
            </div>
          </div>
        </div>

        <div class="review-empty" v-else-if="!reviewSummary.count">
          <div class="re-ico">✎</div>
          <p>还没有评价，购买后来分享你的体验吧</p>
        </div>
        <div class="review-empty" v-else>
          <p>暂无该星级的评价</p>
        </div>
      </div>

      <section v-if="looks.length" class="look-section" aria-labelledby="looks-heading">
        <h3 id="looks-heading">大家怎么穿</h3>
        <div class="look-grid">
          <RouterLink v-for="post in looks" :key="post.id" :to="{ path: '/feed', query: { post: post.id } }">
            <img v-if="lookCover(post)" :src="lookCover(post)" alt="" loading="lazy" />
            <strong>{{ post.title }}</strong>
            <span>{{ post.userName }} · 查看穿搭 ↗</span>
          </RouterLink>
        </div>
      </section>

      <!-- 相似推荐 -->
      <div class="similar-section">
        <div class="section-head">
          <h3>相似单品推荐</h3>
          <span class="note">基于内容相似度算法</span>
        </div>
        <el-row :gutter="20">
          <el-col v-for="item in similarList" :key="item.product.id" :xs="12" :sm="8" :md="4">
            <div class="sim-card" @click="$router.push('/product/' + item.product.id)">
              <div class="sim-img">
                <el-image :src="item.product.image" fit="cover">
                  <template #error><div class="img-error">TIDE</div></template>
                </el-image>
              </div>
              <div class="sim-name">{{ item.product.name }}</div>
              <div class="sim-price">¥{{ item.product.price }}</div>
              <div class="sim-reason">{{ item.reason }}</div>
            </div>
          </el-col>
        </el-row>
      </div>
    </div>

    <!-- 鉴定证书弹窗 -->
    <transition name="certfade">
      <div v-if="showCert" class="cert-mask" @click.self="showCert = false">
        <div class="cert-modal">
          <div class="cert-modal-head">
            <span class="cert-seal">TIDE®</span>
            <h3>正品鉴定证书</h3>
            <button class="cert-close" @click="showCert = false">×</button>
          </div>
          <div class="cert-modal-body" v-if="certDetail">
            <div class="cert-no-row">
              <span class="cert-no-label">鉴定码</span>
              <span class="cert-no-value">{{ certDetail.certNo }}</span>
            </div>
            <div class="cert-grid">
              <div class="cg-item"><span>商品</span><strong>{{ certDetail.product?.name }}</strong></div>
              <div class="cg-item"><span>鉴定结论</span><strong class="ok">正品</strong></div>
              <div class="cg-item"><span>鉴定师</span><strong>{{ certDetail.inspector }}</strong></div>
              <div class="cg-item"><span>批次</span><strong>{{ certDetail.batchNo }}</strong></div>
              <div class="cg-item wide"><span>材质检测</span><strong>{{ certDetail.material }}</strong></div>
              <div class="cg-item wide"><span>鉴定时间</span><strong>{{ certDetail.verifiedAt }}</strong></div>
            </div>
            <div class="cert-sign">
              <span class="sign-label">内容签名（SHA-256）</span>
              <code>{{ certDetail.signHash }}</code>
            </div>
            <p class="cert-note">
              证书内容经哈希签名保护，任何字段被篡改都会导致校验失败。
            </p>
          </div>
        </div>
      </div>
    </transition>
    <!-- ============ 写评价弹窗 ============ -->
    <transition name="fade">
      <div v-if="wr.open" class="wr-mask" @click.self="wr.open = false">
        <div class="wr-modal">
          <header class="wr-head">
            <h3>评价商品</h3>
            <button class="wr-close" @click="wr.open = false">×</button>
          </header>
          <div class="wr-body">
            <div class="wr-product">
              <img :src="detail.product.image" alt="" />
              <div class="wr-pname">{{ detail.product.name }}</div>
            </div>

            <div class="wr-field">
              <span class="wr-label">评分</span>
              <div class="wr-stars">
                <button v-for="i in 5" :key="i" class="wr-star"
                        :class="{ on: i <= wr.rating }"
                        @click="wr.rating = i">{{ wr.ratingText(i) }}</button>
                <span class="wr-rt">{{ wr.ratingText(wr.rating) }}</span>
              </div>
            </div>

            <div class="wr-field">
              <span class="wr-label">评价内容 <em>*</em></span>
              <textarea v-model="wr.content" rows="4" maxlength="500"
                        class="wr-textarea"
                        placeholder="说说这件商品怎么样：版型、面料、尺码是否合适…"
                        @input="onReviewInput"></textarea>
              <div class="wr-foot">
                <span class="wr-warn" v-if="wr.warn">{{ wr.warn }}</span>
                <span class="wr-count">{{ wr.content.length }}/500</span>
              </div>
            </div>

            <div class="wr-actions">
              <button class="wr-btn" @click="wr.open = false">取消</button>
              <button class="wr-btn primary" :disabled="wr.submitting || !!wr.warn"
                      @click="submitReview">
                {{ wr.submitting ? '提交中…' : '提交评价' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, nextTick, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import * as echarts from 'echarts'
import { toast } from '../utils/toast'
import NavBar from '../components/NavBar.vue'
import {
  getProductDetail, getSimilar, addCart, recordBehavior,
  addFavorite, removeFavorite, checkFavorite as apiCheckFavorite,
  getCertSummary, getCertList, getMarket, placeAsk, getPriceTrend,
  getReviews, getReviewSummary, voteReview,
  getSizeChart, getSizeRecommend, updateBody, getShopByProduct,
  createReview, checkReviewEligibility, checkReviewContent, getProductLooks, subscribeStoreAlert
} from '../api'

const route = useRoute()
const detail = ref(null)
const similarList = ref([])
const quantity = ref(1)
const isFav = ref(false)
const user = JSON.parse(localStorage.getItem('user') || 'null')
const isLogin = !!localStorage.getItem('token')

// ---- 店铺 ----
const shop = ref(null)

// ---- 写评价 ----
const wr = reactive({
  open: false, rating: 5, content: '', warn: '', submitting: false, orderId: null,
  ratingText(i) {
    return ['很差', '较差', '一般', '不错', '很棒'][i - 1] || ''
  }
})

/**
 * 打开写评价弹窗。
 * 先问后端能不能评：没买过给提示，买过就直接进评价界面。
 */
async function openWriteReview() {
  if (!isLogin) {
    toast.warning('请先登录')
    return
  }
  const pid = Number(route.params.id)
  try {
    const res = await checkReviewEligibility(user.id, pid)
    const d = res.data || {}
    if (!d.canReview) {
      toast.warning(d.reason || '请购买后再评价')
      return
    }
    wr.orderId = d.orderId
    wr.rating = 5
    wr.content = ''
    wr.warn = ''
    wr.open = true
  } catch (e) {
    toast.warning('检查评价资格失败')
  }
}

/** 输入时即时检测不文明用语 */
let warnTimer = null
function onReviewInput() {
  clearTimeout(warnTimer)
  warnTimer = setTimeout(async () => {
    if (!wr.content.trim()) { wr.warn = ''; return }
    try {
      const res = await checkReviewContent(wr.content)
      wr.warn = (res.data && res.data.ok) ? '' : ((res.data && res.data.message) || '')
    } catch (e) {
      wr.warn = ''
    }
  }, 400)
}

/** 提交评价 */
async function submitReview() {
  if (!wr.content.trim()) { toast.warning('请填写评价内容'); return }
  if (wr.warn) { toast.warning(wr.warn); return }

  wr.submitting = true
  try {
    const res = await createReview({
      userId: user.id,
      orderId: wr.orderId,
      productId: Number(route.params.id),
      rating: wr.rating,
      content: wr.content
    })
    if (res.code === 200) {
      toast.success('评价成功，感谢反馈')
      wr.open = false
      await loadProduct(Number(route.params.id))
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '评价失败')
  } finally {
    wr.submitting = false
  }
}

// ---- 图库 ----
const looks = ref([])

function lookCover(post) {
  return post.videoCover || post.images?.split(',')[0]?.trim()
}

async function loadLooks(productId) {
  const result = await getProductLooks(productId)
  if (String(route.params.id) === String(productId)) looks.value = result.data || []
}

// ---- 鉴定 ----
const cert = ref({ verified: false })
const certDetail = ref(null)
const showCert = ref(false)

// ---- 求购撮合 ----
const market = ref(null)
const askOpen = ref(false)
const askPrice = ref(null)
const askQty = ref(1)
const asking = ref(false)

// ---- 价格走势 ----
const priceTrend = ref([])
const trendRef = ref(null)
let trendChart = null

// ---- 评价 ----
const reviews = ref([])
const reviewSummary = ref({ count: 0, avg: null, goodRate: null, dist: [0, 0, 0, 0, 0] })
const reviewRating = ref(null)

// ---- 尺码助手 ----
const sizeChart = ref([])
const selectedSize = ref('')
const targetPrice = ref(null)

async function saveAlert(kind) {
  try {
    await subscribeStoreAlert({
      kind,
      subjectId: detail.value.product.id,
      sizeLabel: selectedSize.value,
      targetPrice: targetPrice.value
    })
    toast.success('已订阅，达到条件后将在消息中心通知你')
  } catch {
    // 请求拦截器显示失败原因。
  }
}
const availableStock = computed(() => {
  const total = Number(detail.value?.product?.stock) || 0
  const size = sizeChart.value.find(row => row.sizeLabel === selectedSize.value)
  return size ? Math.min(total, Number(size.stock) || 0) : total
})
const sizePanelOpen = ref(false)
const sizeLoading = ref(false)
const bodyForm = reactive({ height: null, weight: null, bodyType: '' })
const sizeHint = ref({ recommended: '', confidence: '', reason: '', alternatives: [] })

/**
 * 加载尺码表；若用户已有身体数据，自动跑一次推荐。
 */
async function loadSizeChart(productId) {
  try {
    const res = await getSizeChart(productId)
    sizeChart.value = res.data || []
    // 默认选中推荐尺码（有推荐时）或第一个
    if (sizeChart.value.length === 1) {
      selectedSize.value = sizeChart.value[0].sizeLabel
    }

    // 用户已存的身体数据直接带进来
    if (user && user.height && user.weight) {
      bodyForm.height = user.height
      bodyForm.weight = user.weight
      bodyForm.bodyType = user.bodyType || ''
      await runSizeRecommend(true)
    }
  } catch (e) {
    sizeChart.value = []
  }
}

function toggleSizePanel() {
  sizePanelOpen.value = !sizePanelOpen.value
}

/**
 * 执行尺码推荐
 * @param silent 静默模式：自动调用时不弹提示
 */
async function runSizeRecommend(silent) {
  if (!bodyForm.height || !bodyForm.weight) {
    if (!silent) toast.warning('请填写身高和体重')
    return
  }
  sizeLoading.value = true
  try {
    const res = await getSizeRecommend(detail.value.product.id, {
      height: bodyForm.height,
      weight: bodyForm.weight,
      bodyType: bodyForm.bodyType || undefined
    })
    const d = res.data || {}
    if (d.available) {
      sizeHint.value = d
      // 自动选中推荐尺码，减少用户操作
      selectedSize.value = d.recommended
      if (!silent) toast.success('已为你推荐 ' + d.recommended + ' 码')

      // 身体数据持久化，下次进其他商品直接可用
      if (isLogin) {
        try {
          await updateBody({
            height: bodyForm.height,
            weight: bodyForm.weight,
            bodyType: bodyForm.bodyType
          })
        } catch (e) { /* 忽略 */ }
      }
    } else {
      sizeHint.value = { recommended: '', confidence: '', reason: d.message || '', alternatives: [] }
      if (!silent) toast.info(d.message || '暂时无法推荐')
    }
  } finally {
    sizeLoading.value = false
  }
}

/**
 * 加载评价列表与评分汇总
 */
async function loadReviews(productId) {
  try {
    const [listRes, sumRes] = await Promise.all([
      getReviews(productId, { rating: reviewRating.value || undefined, page: 1, size: 20,
        userId: user ? user.id : undefined }),
      getReviewSummary(productId)
    ])
    reviews.value = (listRes.data && listRes.data.list) || []
    if (sumRes.data) reviewSummary.value = sumRes.data
  } catch (e) {
    reviews.value = []
  }
}

/** 按星级筛选评价 */
function filterReview(r) {
  reviewRating.value = r
  loadReviews(detail.value.product.id)
}

/** 星级分布条宽度百分比 */
function barPct(n) {
  const total = reviewSummary.value.count || 1
  return Math.round((n / total) * 100)
}

/**
 * 对评价投票：有用 / 没用。
 *
 * 再点同一个按钮 = 取消，点另一个 = 切换；一人一票。
 * 后端返回最新计数和我的投票状态，直接覆盖本地数据。
 */
async function doVote(rv, vote) {
  if (!isLogin) {
    toast.warning('请先登录')
    return
  }
  try {
    const res = await voteReview(rv.id, user.id, vote)
    const d = res.data || {}
    rv.helpful = d.helpful || 0
    rv.unhelpful = d.unhelpful || 0
    rv.myVote = d.myVote
    if (d.message) toast.success(d.message)
  } catch (e) {
    toast.warning(e?.response?.data?.message || '操作失败')
  }
}

/** 日期格式化 */
function formatDate(t) {
  if (!t) return ''
  const d = new Date(t)
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/**
 * 加载鉴定信息：摘要用于展示标识，详情用于弹窗内容。
 */
async function loadCert(productId) {
  try {
    const res = await getCertSummary(productId)
    cert.value = res.data || { verified: false }
    if (cert.value.verified) {
      const list = await getCertList(productId)
      certDetail.value = (list.data || [])[0] || null
    }
  } catch (e) {
    cert.value = { verified: false }
  }
}

/**
 * 加载盘口（最低卖价/最高求购），用于展示与出价提示。
 */
async function loadMarket(productId) {
  try {
    const res = await getMarket(productId)
    market.value = res.data
  } catch (e) {
    market.value = null
  }
}

/**
 * 提交求购出价。
 * 价格足够时后端会立即成交并返回成交价。
 */
async function submitAsk() {
  if (!askPrice.value || askPrice.value <= 0) {
    toast.warning('请输入有效的出价')
    return
  }
  asking.value = true
  try {
    const res = await placeAsk({
      productId: detail.value.product.id,
      buyerId: user.id,
      price: askPrice.value,
      quantity: askQty.value || 1
    })
    const d = res.data || {}
    if (d.success) {
      if (d.immediate) {
        toast.success(`出价成功，已按 ¥${d.dealPrice} 成交`)
        askOpen.value = false
      } else {
        toast.success(d.message || '已挂单求购，等待卖家接单')
        askOpen.value = false
      }
      await loadMarket(detail.value.product.id)
      await loadPriceTrend(detail.value.product.id)
    } else {
      toast.warning(d.message || '出价失败')
    }
  } finally {
    asking.value = false
  }
}

/**
 * 价格走势图：暗色主题折线图
 */
async function loadPriceTrend(productId) {
  try {
    const res = await getPriceTrend(productId, 30)
    priceTrend.value = res.data || []
  } catch (e) {
    priceTrend.value = []
  }
  await nextTick()
  if (!priceTrend.value.length || !trendRef.value) return

  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendRef.value)
  const dates = priceTrend.value.map(p => p.date)
  const prices = priceTrend.value.map(p => p.price)
  trendChart.setOption({
    grid: { left: 60, right: 26, top: 24, bottom: 34 },
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#1c1713',
      borderColor: 'rgba(255,255,255,0.18)',
      textStyle: { color: '#f4f4f6', fontSize: 12 },
      formatter: params => {
        const p = params[0]
        return `${p.axisValue}<br/>成交均价 ¥${p.data}`
      }
    },
    xAxis: {
      type: 'category',
      data: dates,
      axisLine: { lineStyle: { color: 'rgba(255,255,255,0.18)' } },
      axisLabel: { color: 'rgba(244,244,246,0.55)', fontSize: 10 }
    },
    yAxis: {
      type: 'value',
      scale: true,
      axisLine: { lineStyle: { color: 'rgba(255,255,255,0.18)' } },
      axisLabel: { color: 'rgba(244,244,246,0.55)', fontSize: 10, formatter: '¥{value}' },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,0.07)' } }
    },
    series: [{
      type: 'line',
      data: prices,
      smooth: true,
      symbolSize: 7,
      itemStyle: { color: '#d9a441' },
      lineStyle: { width: 2.5, color: '#d9a441' },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(217, 164, 65,0.28)' },
          { offset: 1, color: 'rgba(217, 164, 65,0.01)' }
        ])
      }
    }]
  })
}

function handleResize() {
  trendChart?.resize()
}

async function addToCart() {
  if (!isLogin) {
    toast.warning('请先登录')
    return
  }

  // 本地预检：库存为 0 或数量超库存时直接提示，不发无谓请求
  if (sizeChart.value.length && !selectedSize.value) {
    toast.warning('请先选择尺码')
    return
  }
  const stock = availableStock.value
  const qty = Number(quantity.value) || 1
  if (stock <= 0) {
    toast.error('该商品已售罄')
    return
  }
  if (qty > stock) {
    toast.warning(`库存仅剩 ${stock} 件，请调整购买数量`)
    quantity.value = stock
    return
  }

  try {
    const res = await addCart({
      userId: user.id,
      productId: detail.value.product.id,
      quantity: qty,
      sizeLabel: selectedSize.value
    })
    if (res.code === 200) {
      // 同步本地购物车数量
      const items = JSON.parse(localStorage.getItem('cart_' + user.id) || '[]')
      items.push({ id: detail.value.product.id, quantity: qty })
      localStorage.setItem('cart_' + user.id, JSON.stringify(items))
      toast.success('已加入购物车')
    }
  } catch (e) {
    // 后端会返回"库存不足，最多可购买 N 件"，直接展示这条明确的原因
    const msg = e?.response?.data?.message || '加入购物车失败'
    toast.error(msg)
  }
}

async function toggleFavorite() {
  if (isFav.value) {
    await removeFavorite(user.id, detail.value.product.id)
    isFav.value = false
    toast.success('已取消收藏')
  } else {
    await addFavorite(user.id, detail.value.product.id)
    isFav.value = true
    toast.success('已收藏')
  }
}

async function checkFavorite() {
  if (!isLogin) return
  const res = await apiCheckFavorite(user.id, route.params.id)
  isFav.value = res.data
}

/**
 * 加载指定商品的完整详情。
 *
 * 抽成独立函数的原因：Vue Router 在 /product/1 -> /product/2 之间跳转时
 * 会复用同一个组件实例，onMounted 不会再执行。
 * 如果只在 onMounted 里加载，点"相似单品"后 URL 变了但页面仍显示上一个商品
 * ——这就是"点了进不去"的真正原因。
 */
async function loadProduct(pid) {
  // 切换商品时先清空，避免出现旧商品的尺码/评价闪现
  selectedSize.value = ''
  targetPrice.value = null
  looks.value = []
  sizeHint.value = { recommended: '', confidence: '', reason: '', alternatives: [] }
  sizeChart.value = []
  reviews.value = []
  reviewSummary.value = { count: 0, avg: null, goodRate: null, dist: [0, 0, 0, 0, 0] }

  const res = await getProductDetail(pid)
  detail.value = res.data

  if (isLogin) {
    recordBehavior({ userId: user.id, productId: Number(pid), behaviorType: 'browse' })
    checkFavorite()
  }

  const sim = await getSimilar(pid, 6)
  similarList.value = sim.data || []

  // 加载店铺信息（商品属于哪家店）
  try {
    const sr = await getShopByProduct(pid)
    shop.value = sr.data || null
  } catch (e) {
    shop.value = null
  }

  // 并行加载，互不阻塞（任一失败不影响页面主体）
  await Promise.allSettled([
    loadCert(pid),
    loadMarket(pid),
    loadPriceTrend(pid),
    loadReviews(pid),
    loadSizeChart(pid),
    loadLooks(pid)
  ])

  // 切换商品后回到顶部，否则用户会停留在上一页的滚动位置
  window.scrollTo({ top: 0, behavior: 'auto' })
}

onMounted(() => {
  loadProduct(route.params.id)
  window.addEventListener('resize', handleResize)
})

/**
 * 监听路由参数变化：同一个组件内切换商品时重新加载。
 * immediate 不需要——onMounted 已经处理了首次加载。
 */
watch(() => route.params.id, (newId, oldId) => {
  if (newId && newId !== oldId) {
    loadProduct(newId)
  }
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  if (trendChart) {
    trendChart.dispose()
    trendChart = null
  }
})
</script>

<style scoped>
/* 商品详情：暗黑街头主题
   原实现为白底卡片 + 16px 大圆角 + 红色点缀，与全局暗色主题割裂。 */
.detail-page {
  max-width: var(--max-w);
  margin: 30px auto;
  padding: 0 24px;
}
.detail-page > .el-row > .el-col { min-width: 0; }
.look-section { margin: 32px 0; }
.store-alerts, .store-alerts form { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.store-alerts { margin-block: 12px; }
.store-alerts input { width: 94px; background: var(--ink-3); color: var(--text); border: 1px solid var(--line); padding: 6px; }
.look-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.look-grid a { display: grid; align-content: start; gap: 6px; color: var(--text); text-decoration: none; }
.look-grid a:hover { color: var(--acid); }
.look-grid img { width: 100%; aspect-ratio: 4 / 5; object-fit: cover; }
.look-grid span { color: var(--text-2); font-size: 13px; }
@media (max-width: 767px) {
  .detail-page { margin: 16px auto; padding-inline: 16px; overflow-x: clip; }
  .detail-page > .el-row { gap: 20px 0; }
  .detail-page > .el-row > .el-col { max-width: 100%; flex: 0 0 100%; }
  .detail-page .buy-row { flex-wrap: wrap; }
  .look-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
.main-img {
  aspect-ratio: 1;
  border: 1px solid var(--line);
  overflow: hidden;
  background: var(--ink-2);
}

/* ===== 鉴定标识（仿得物"已鉴定"） ===== */
.cert-badge {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 18px 0 0;
  padding: 12px 16px;
  background: rgba(217, 164, 65, 0.06);
  border: 1px solid rgba(217, 164, 65, 0.3);
  cursor: pointer;
  transition: all 0.22s;
}
.cert-badge:hover {
  background: rgba(217, 164, 65, 0.11);
  border-color: var(--acid);
}
.cert-shield {
  font-size: 20px;
  color: var(--acid);
  filter: drop-shadow(0 0 8px var(--acid-glow));
}
.cert-text { flex: 1; }
.cert-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--acid);
}
.cert-sub {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-3);
  margin-top: 3px;
  letter-spacing: 0.5px;
}
.cert-more {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--acid);
  white-space: nowrap;
}

/* ===== 盘口 ===== */
.market {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}
.market-item {
  flex: 1;
  padding: 11px 14px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.m-label {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1.2px;
  color: var(--text-3);
  text-transform: uppercase;
}
.m-value {
  font-family: var(--font-display);
  font-size: 17px;
  color: var(--text);
}
.m-value.sell { color: var(--hot); }
.m-value.buy { color: var(--electric); }

/* ===== 求购区 ===== */
.ask-row { margin-top: 16px; }
.ask-toggle {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 12px 16px;
  background: var(--ink-3);
  border: 1px dashed var(--line-strong);
  color: var(--text-2);
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.22s;
}
.ask-toggle:hover {
  border-color: var(--electric);
  color: var(--electric);
}
.ask-icon {
  width: 20px; height: 20px;
  display: flex; align-items: center; justify-content: center;
  border: 1px solid currentColor;
  font-size: 11px;
}
.ask-hint {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-4);
  font-weight: 400;
}
.ask-panel {
  margin-top: 10px;
  padding: 16px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  border-left: 2px solid var(--electric);
}
.ask-form {
  display: flex;
  gap: 10px;
  align-items: flex-end;
  flex-wrap: wrap;
}
.ask-field { flex: 1; min-width: 140px; }
.ask-field.small { flex: 0 0 90px; min-width: 90px; }
.ask-field label {
  display: block;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1px;
  color: var(--text-3);
  margin-bottom: 6px;
}
.ask-field input {
  width: 100%;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 11px 13px;
  font-size: 14px;
  outline: none;
  font-family: inherit;
  box-sizing: border-box;
  transition: border-color 0.2s;
}
.ask-field input:focus { border-color: var(--electric); }
.ask-tip {
  margin-top: 11px;
  font-size: 11.5px;
  color: var(--text-3);
  line-height: 1.6;
}

/* ===== 价格走势 ===== */
.trend-section {
  margin-top: 42px;
  padding: 22px;
  background: var(--ink-3);
  border: 1px solid var(--line);
}
.trend-chart {
  width: 100%;
  height: 280px;
}

/* ===== 评价区 ===== */
.review-section {
  margin-top: 42px;
  padding: 22px;
  background: var(--ink-3);
  border: 1px solid var(--line);
}

/* 评分概览 */
.review-overview {
  display: flex;
  gap: 40px;
  align-items: center;
  padding: 20px 0 24px;
  border-bottom: 1px solid var(--line);
  flex-wrap: wrap;
}
.ro-score {
  text-align: center;
  min-width: 120px;
}
.ro-avg {
  font-family: var(--font-display);
  font-size: 48px;
  line-height: 1;
  color: var(--acid);
}
.ro-stars {
  margin: 8px 0 6px;
  letter-spacing: 2px;
}
.star {
  font-size: 14px;
  color: var(--text-4);
}
.star.on {
  color: var(--acid);
}
.ro-count {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
.ro-dist {
  flex: 1;
  min-width: 240px;
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.dist-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.dist-label {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-3);
  width: 34px;
  flex-shrink: 0;
}
.dist-bar {
  flex: 1;
  height: 6px;
  background: var(--ink-4);
  overflow: hidden;
}
.dist-fill {
  height: 100%;
  background: var(--acid);
  transition: width 0.4s cubic-bezier(0.2, 0.8, 0.2, 1);
}
.dist-num {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  width: 26px;
  text-align: right;
}
.ro-good {
  text-align: center;
  min-width: 90px;
}
.good-rate {
  font-family: var(--font-display);
  font-size: 32px;
  color: var(--acid);
  line-height: 1;
}
.good-rate small {
  font-size: 15px;
}
.good-label {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-4);
  margin-top: 6px;
  letter-spacing: 1px;
}

/* 星级筛选 */
.review-filter {
  display: flex;
  gap: 8px;
  padding: 16px 0;
  flex-wrap: wrap;
}
.rf-btn {
  padding: 6px 15px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-size: 12.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.rf-btn:hover {
  border-color: var(--acid);
  color: var(--acid);
}
.rf-btn.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 700;
}

/* 评价列表 */
.review-list {
  display: flex;
  flex-direction: column;
}
.review-item {
  display: flex;
  gap: 14px;
  padding: 18px 0;
  border-top: 1px solid var(--line);
}
.ri-avatar {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--acid);
  font-size: 15px;
  font-weight: 700;
}
.ri-body {
  flex: 1;
  min-width: 0;
}
.ri-top {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.ri-name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text);
}
.ri-stars {
  letter-spacing: 1px;
}
.ri-time {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
.ri-content {
  font-size: 13.5px;
  line-height: 1.8;
  color: var(--text-2);
  margin-top: 9px;
}
.ri-reply {
  margin-top: 11px;
  padding: 10px 13px;
  background: rgba(217, 164, 65, 0.07);
  border-left: 2px solid var(--acid);
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-2);
}
.reply-tag {
  display: inline-block;
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.8px;
  color: var(--acid);
  margin-right: 8px;
}
.ri-helpful {
  margin-top: 12px;
  padding: 5px 12px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}
.ri-helpful:hover {
  border-color: var(--acid);
  color: var(--acid);
}

/* 空状态 */
.review-empty {
  text-align: center;
  padding: 46px 20px;
}
.re-ico {
  font-size: 38px;
  color: var(--text-4);
  margin-bottom: 12px;
}
.review-empty p {
  font-size: 13px;
  color: var(--text-4);
}

/* ===== 尺码助手 ===== */
.size-block {
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}
.size-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 11px;
}
.sz-label {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text);
}
.sz-count {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
.sz-help {
  margin-left: auto;
  padding: 6px 14px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.sz-help:hover {
  background: var(--acid);
  color: var(--ink);
}

.size-chips {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.sz-chip {
  position: relative;
  min-width: 54px;
  padding: 9px 14px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-2);
  font-family: var(--font-mono);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.18s;
}
.sz-chip:hover {
  border-color: var(--acid);
  color: var(--acid);
}
.sz-chip.on {
  background: var(--acid);
  border-color: var(--acid);
  color: var(--ink);
  font-weight: 800;
}
/* 推荐尺码：未选中时用虚线边框提示 */
.sz-chip.rec:not(.on) {
  border-color: var(--acid);
  border-style: dashed;
  color: var(--acid);
}
.rec-dot {
  position: absolute;
  top: -7px;
  right: -6px;
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0;
  padding: 1px 4px;
  background: var(--acid);
  color: var(--ink);
  font-weight: 700;
}

.sz-tip {
  display: flex;
  gap: 11px;
  margin-top: 12px;
  padding: 11px 14px;
  background: rgba(217, 164, 65, 0.08);
  border: 1px solid rgba(217, 164, 65, 0.3);
}
.sz-tip.medium {
  background: rgba(123, 163, 196, 0.08);
  border-color: rgba(123, 163, 196, 0.3);
}
.tip-icon {
  color: var(--acid);
  font-size: 15px;
  line-height: 1.4;
}
.tip-main {
  font-size: 13px;
  color: var(--text-2);
}
.tip-main strong {
  color: var(--acid);
  font-family: var(--font-mono);
  font-size: 15px;
  margin: 0 2px;
}
.conf-tag {
  font-family: var(--font-mono);
  font-size: 9px;
  padding: 1px 6px;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  margin-left: 6px;
  letter-spacing: 0.5px;
}
.tip-sub {
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 5px;
  line-height: 1.6;
}

/* 尺码助手面板 */
.size-panel {
  margin-top: 14px;
  padding: 16px;
  background: var(--ink-2);
  border: 1px solid var(--line);
}
.sp-row {
  display: flex;
  gap: 12px;
  align-items: flex-end;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.sp-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
  min-width: 110px;
}
.sp-field span {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1px;
  color: var(--text-3);
}
.sp-field input,
.sp-field select {
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 9px 11px;
  font-size: 13px;
  font-family: inherit;
  outline: none;
  transition: border-color 0.2s;
}
.sp-field input:focus,
.sp-field select:focus {
  border-color: var(--acid);
}
.sp-go {
  padding: 10px 22px;
  background: var(--acid);
  border: none;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 800;
  cursor: pointer;
  font-family: inherit;
  white-space: nowrap;
  transition: background 0.2s;
}
.sp-go:hover:not(:disabled) {
  background: #fff;
}
.sp-go:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 尺码表 */
.size-table {
  overflow-x: auto;
}
.size-table table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}
.size-table th {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.8px;
  color: var(--text-4);
  text-align: center;
  padding: 8px 6px;
  border-bottom: 1px solid var(--line-strong);
  white-space: nowrap;
}
.size-table td {
  text-align: center;
  padding: 9px 6px;
  color: var(--text-2);
  border-bottom: 1px solid var(--line);
  font-family: var(--font-mono);
  font-size: 11.5px;
}
.size-table .td-size {
  color: var(--text);
  font-weight: 700;
}
.size-table tr.hl td {
  background: rgba(217, 164, 65, 0.1);
  color: var(--acid);
}
.sizeSlide-enter-active, .sizeSlide-leave-active {
  transition: all 0.25s ease;
}
.sizeSlide-enter-from, .sizeSlide-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

/* ===== 鉴定证书弹窗 ===== */
.cert-mask {
  position: fixed;
  inset: 0;
  background: rgba(4, 4, 6, 0.85);
  backdrop-filter: blur(5px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: 20px;
}
.cert-modal {
  width: 480px;
  max-width: 100%;
  background: var(--ink-3);
  border: 1px solid var(--acid);
  box-shadow: 0 0 0 1px rgba(217, 164, 65, 0.2), 0 30px 80px rgba(0, 0, 0, 0.85);
}
.cert-modal-head {
  position: relative;
  padding: 22px 22px 18px;
  border-bottom: 1px solid var(--line);
  text-align: center;
}
.cert-seal {
  font-family: var(--font-display);
  font-size: 13px;
  color: var(--acid);
  letter-spacing: 2px;
  display: block;
  margin-bottom: 8px;
}
.cert-modal-head h3 {
  font-family: var(--font-display);
  font-size: 20px;
  margin: 0;
  letter-spacing: 1px;
  text-transform: uppercase;
  color: var(--text);
}
.cert-close {
  position: absolute;
  top: 16px;
  right: 18px;
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 22px;
  cursor: pointer;
  line-height: 1;
}
.cert-close:hover { color: var(--hot); }
.cert-modal-body { padding: 20px 22px 22px; }
.cert-no-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 13px 16px;
  background: rgba(217, 164, 65, 0.07);
  border: 1px solid rgba(217, 164, 65, 0.28);
  margin-bottom: 18px;
}
.cert-no-label {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1.5px;
  color: var(--text-3);
}
.cert-no-value {
  font-family: var(--font-mono);
  font-size: 16px;
  font-weight: 700;
  color: var(--acid);
  letter-spacing: 1px;
}
.cert-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 18px;
}
.cg-item { display: flex; flex-direction: column; gap: 4px; }
.cg-item.wide { grid-column: 1 / -1; }
.cg-item span {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1px;
  color: var(--text-3);
}
.cg-item strong {
  font-size: 13px;
  color: var(--text);
  font-weight: 600;
  line-height: 1.5;
}
.cg-item strong.ok { color: var(--acid); }
.cert-sign {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}
.sign-label {
  display: block;
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1px;
  color: var(--text-3);
  margin-bottom: 7px;
}
.cert-sign code {
  display: block;
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-3);
  word-break: break-all;
  line-height: 1.6;
  background: var(--ink-4);
  padding: 9px 11px;
}
.cert-note {
  margin: 14px 0 0;
  font-size: 11px;
  color: var(--text-4);
  line-height: 1.7;
}
.certfade-enter-active, .certfade-leave-active { transition: opacity 0.2s; }
.certfade-enter-from, .certfade-leave-to { opacity: 0; }
.main-img :deep(.el-image),
.main-img :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
}
.img-error {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-3);
  font-family: var(--font-display);
  letter-spacing: 4px;
}
.style-tag {
  display: inline-block;
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 1.5px;
  color: var(--acid);
  border: 1px solid rgba(217, 164, 65, 0.4);
  padding: 2px 10px;
  text-transform: uppercase;
}
.name {
  font-family: var(--font-display);
  font-size: clamp(24px, 3vw, 34px);
  margin-top: 12px;
  letter-spacing: -0.5px;
  color: var(--text);
}
.subtitle {
  color: var(--text-3);
  margin-top: 8px;
  font-size: 13.5px;
}
.price-row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin: 22px 0;
  padding: 18px 0;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}
.price {
  font-family: var(--font-display);
  color: var(--acid);
  font-size: 34px;
}
.original {
  color: var(--text-4);
  text-decoration: line-through;
}
.sales {
  margin-left: auto;
  font-family: var(--font-mono);
  color: var(--text-3);
  font-size: 12px;
}
.meta {
  margin: 9px 0;
  color: var(--text-2);
  font-size: 13.5px;
}
.meta-label {
  color: var(--text-3);
  margin-right: 12px;
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 1px;
}
.buy-row {
  margin-top: 26px;
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}
/* 购买区按钮：统一为暗色主题
   原实现用 Element Plus 默认样式（蓝色主按钮 + 白色次按钮），
   在暗色页面上非常突兀，且白色按钮几乎与页面割裂。 */
.buy-row :deep(.el-input-number) {
  background: var(--ink-4);
  border: 1px solid var(--line-strong);
  height: 46px;
}
.buy-row :deep(.el-input-number .el-input__wrapper) {
  background: transparent;
  box-shadow: none;
}
.buy-row :deep(.el-input-number__decrease),
.buy-row :deep(.el-input-number__increase) {
  background: rgba(255, 255, 255, 0.05);
  color: var(--text-2);
  border-color: var(--line);
}
.buy-row :deep(.el-input-number__decrease:hover),
.buy-row :deep(.el-input-number__increase:hover) {
  color: var(--acid);
}
.buy-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 46px;
  padding: 0 30px;
  font-size: 13.5px;
  font-weight: 800;
  letter-spacing: 1.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.22s cubic-bezier(0.2, 0.8, 0.2, 1);
}
.buy-btn.primary {
  background: var(--acid);
  color: var(--ink);
  border: none;
}
.buy-btn.primary:hover {
  background: #fff;
  box-shadow: 0 0 0 1px var(--acid), 0 12px 34px var(--acid-glow);
  transform: translateY(-2px);
}
.buy-btn.primary .arrow {
  transition: transform 0.22s;
}
.buy-btn.primary:hover .arrow {
  transform: translateX(4px);
}
.buy-btn.ghost {
  background: transparent;
  color: var(--text-2);
  border: 1px solid var(--line-strong);
}
.buy-btn.ghost:hover {
  border-color: var(--acid);
  color: var(--acid);
}
/* 已收藏：用实心边框 + 荧光色明确表达"已选中"状态 */
.buy-btn.ghost.favorited {
  border-color: var(--acid);
  color: var(--acid);
  background: rgba(217, 164, 65, 0.08);
}
.desc-section {
  margin-top: 42px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 26px;
}
.desc-section h3 {
  margin-bottom: 14px;
  font-family: var(--font-display);
  letter-spacing: 0.5px;
  text-transform: uppercase;
  font-size: 18px;
  color: var(--text);
}
.desc-section p {
  line-height: 1.9;
  color: var(--text-2);
  font-size: 14px;
}
.similar-section {
  margin: 42px 0;
}
.section-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 18px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line);
}
.section-head h3 {
  font-family: var(--font-display);
  letter-spacing: 0.5px;
  text-transform: uppercase;
  font-size: 20px;
  color: var(--text);
}
.note {
  color: var(--text-3);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 1.5px;
}
.sim-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 9px;
  cursor: pointer;
  margin-bottom: 16px;
  transition: all 0.26s cubic-bezier(0.2, 0.8, 0.2, 1);
}
.sim-card:hover {
  border-color: var(--acid);
  transform: translateY(-4px);
  box-shadow: 0 0 0 1px var(--acid), 0 20px 46px rgba(0, 0, 0, 0.6);
}
.sim-img {
  aspect-ratio: 1;
  overflow: hidden;
  background: var(--ink-2);
}
.sim-img :deep(.el-image),
.sim-img :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
}
.sim-name {
  font-size: 13px;
  font-weight: 700;
  margin-top: 8px;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.sim-price {
  font-family: var(--font-display);
  color: var(--acid);
  font-size: 15px;
}
/* 推荐理由：沿用首页的酸性荧光提示样式 */
.sim-reason {
  font-size: 11px;
  color: rgba(217, 164, 65, 0.82);
  background: rgba(217, 164, 65, 0.07);
  border-left: 2px solid var(--acid);
  padding: 3px 7px;
  margin-top: 6px;
  min-height: 26px;
  line-height: 1.5;
}

/* ===== 店铺卡片（商品详情页） ===== */
.shop-card {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding: 12px 14px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  border-left: 2px solid var(--acid);
  cursor: pointer;
  transition: all 0.2s;
}
.shop-card:hover {
  border-color: var(--acid);
  background: rgba(217, 164, 65, 0.05);
}
.sc-logo {
  width: 44px;
  height: 44px;
  object-fit: cover;
  flex-shrink: 0;
  background: var(--ink-2);
  border: 1px solid var(--line-strong);
}
.sc-body { flex: 1; min-width: 0; }
.sc-name {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--text);
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.sc-type {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--acid);
  border: 1px solid rgba(217, 164, 65, 0.45);
  padding: 1px 7px;
}
.sc-type.personal {
  color: var(--electric);
  border-color: rgba(123, 163, 196, 0.45);
}
.sc-meta {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
  margin-top: 5px;
}
.sc-go {
  font-size: 11.5px;
  color: var(--acid);
  flex-shrink: 0;
}

/* ===== 图库 ===== */
.gallery { display: flex; flex-direction: column; gap: 10px; }
.main-img { position: relative; overflow: hidden; }
.gallery-idx {
  position: absolute;
  right: 12px;
  bottom: 12px;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.5px;
  color: var(--text-2);
  background: rgba(15, 12, 10, 0.78);
  border: 1px solid var(--line-strong);
  padding: 3px 10px;
  backdrop-filter: blur(4px);
}
.thumbs {
  display: flex;
  gap: 8px;
}
.thumb {
  width: 72px;
  height: 72px;
  padding: 0;
  overflow: hidden;
  background: var(--ink-2);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.18s;
}
.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.thumb:hover { border-color: var(--acid); }
.thumb.on {
  border-color: var(--acid);
  box-shadow: 0 0 0 2px var(--acid-glow);
}

/* ===== 写评价按钮 ===== */
.write-review {
  margin-left: auto;
  padding: 6px 18px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}
.write-review:hover { background: var(--acid); color: var(--ink); }

/* ===== 写评价弹窗 ===== */
.wr-mask {
  position: fixed; inset: 0; z-index: 1200;
  background: rgba(4,4,6,0.88); backdrop-filter: blur(4px);
  display: flex; align-items: center; justify-content: center; padding: 20px;
}
.wr-modal {
  width: 480px; max-width: 100%;
  background: var(--ink-3); border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
}
.wr-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 16px 22px; border-bottom: 1px solid var(--line);
}
.wr-head h3 { font-family: var(--font-display); font-size: 16px; margin: 0; color: var(--text); }
.wr-close { background: none; border: none; color: var(--text-3); font-size: 22px; cursor: pointer; line-height: 1; }
.wr-close:hover { color: var(--hot); }
.wr-body { padding: 20px 22px 22px; }

.wr-product {
  display: flex; align-items: center; gap: 12px;
  padding: 11px; margin-bottom: 16px;
  background: var(--ink-4); border: 1px solid var(--line);
}
.wr-product img { width: 48px; height: 48px; object-fit: cover; flex-shrink: 0; }
.wr-pname { font-size: 13px; color: var(--text); font-weight: 600; }

.wr-field { display: flex; flex-direction: column; gap: 8px; margin-bottom: 15px; }
.wr-label { font-family: var(--font-mono); font-size: 10px; letter-spacing: 1px; color: var(--text-3); }
.wr-label em { color: var(--hot); font-style: normal; }
.wr-stars { display: flex; align-items: center; gap: 6px; }
.wr-star {
  padding: 5px 11px;
  background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-3); font-size: 12px; cursor: pointer; font-family: inherit;
  transition: all 0.15s;
}
.wr-star.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.wr-rt { margin-left: 8px; font-size: 12px; color: var(--acid); }
.wr-textarea {
  width: 100%; box-sizing: border-box;
  background: var(--ink-4); border: 1px solid var(--line-strong);
  color: var(--text); padding: 11px 12px; font-size: 13px;
  font-family: inherit; outline: none; resize: vertical;
  transition: border-color 0.2s;
}
.wr-textarea:focus { border-color: var(--acid); }
.wr-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.wr-warn { font-size: 11.5px; color: var(--hot); }
.wr-count { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); margin-left: auto; }

.wr-actions {
  display: flex; justify-content: flex-end; gap: 10px;
  margin-top: 18px; padding-top: 15px; border-top: 1px solid var(--line);
}
.wr-btn {
  padding: 9px 22px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.2s;
}
.wr-btn:hover { border-color: var(--acid); color: var(--acid); }
.wr-btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.wr-btn.primary:hover { background: #fff; }
.wr-btn:disabled { opacity: 0.5; cursor: not-allowed; }

/* ===== 有用 / 没用投票 ===== */
.ri-votes {
  display: flex;
  gap: 8px;
  margin-top: 9px;
}
.ri-vote {
  padding: 5px 14px;
  background: transparent;
  border: 1px solid var(--line-strong);
  color: var(--text-3);
  font-size: 11.5px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.ri-vote:hover:not(:disabled) {
  border-color: var(--acid);
  color: var(--acid);
}
/* 已投票：高亮 */
.ri-vote.up.on {
  background: rgba(217, 164, 65, 0.16);
  border-color: var(--acid);
  color: var(--acid);
  font-weight: 700;
}
.ri-vote.down.on {
  background: rgba(194, 90, 58, 0.14);
  border-color: var(--hot);
  color: var(--hot);
  font-weight: 700;
}
.ri-vote:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
</style>
