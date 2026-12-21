<template>
  <div class="ent-page">
    <NavBar />
    <div class="container">
      <!-- 头部：企业信息 + 数据概览 -->
      <header class="ent-hero">
        <img class="eh-logo" :src="stats.logo || '/img/look/1183266.jpg'" :alt="stats.enterpriseName" />
        <div class="eh-info">
          <span class="eh-en">ENTERPRISE CENTER</span>
          <h1 class="eh-name">{{ stats.enterpriseName || '企业中心' }}</h1>
          <p class="eh-sub">官方商品管理 · 个人闲置审核</p>
        </div>
        <div class="eh-stats">
          <button class="ehs" @click="tab = 'idle'; idleFilter = 0">
            <em>{{ stats.idlePending || 0 }}</em><span>待审闲置</span>
          </button>
          <button class="ehs" @click="tab = 'product'">
            <em>{{ stats.productOnSale || 0 }}</em><span>在售商品</span>
          </button>
          <button class="ehs" @click="tab = 'idle'; idleFilter = 1">
            <em>{{ stats.idlePassed || 0 }}</em><span>已通过</span>
          </button>
          <button class="ehs" @click="tab = 'idle'; idleFilter = 2">
            <em>{{ stats.idleRejected || 0 }}</em><span>已驳回</span>
          </button>
        </div>
      </header>

      <!-- 标签 -->
      <div class="ent-tabs">
        <button class="etab" :class="{ on: tab === 'idle' }" @click="tab = 'idle'">
          闲置审核
          <span class="et-badge" v-if="stats.idlePending > 0">{{ stats.idlePending }}</span>
        </button>
        <button class="etab" :class="{ on: tab === 'product' }" @click="tab = 'product'">我的商品</button>
        <button class="etab" :class="{ on: tab === 'create' }" @click="tab = 'create'">发布商品</button>
      </div>

      <!-- ============ 闲置审核 ============ -->
      <div v-if="tab === 'idle'">
        <div class="sub-tabs">
          <button v-for="f in idleFilters" :key="f.value" class="stab"
                  :class="{ on: idleFilter === f.value }"
                  @click="idleFilter = f.value; loadIdle()">
            {{ f.label }}
          </button>
        </div>

        <div class="idle-list" v-if="idleList.length">
          <div v-for="a in idleList" :key="a.id" class="idle-card">
            <img class="ic-img" :src="a.image || '/img/1.png'" :alt="a.title" loading="lazy" />

            <div class="ic-body">
              <div class="ic-top">
                <h3 class="ic-title">{{ a.title }}</h3>
                <span class="ic-status" :class="statusClass(a.status)">{{ statusText(a.status) }}</span>
              </div>
              <div class="ic-meta">
                <span class="ic-cond">{{ a.conditionLevel }}</span>
                <span v-if="a.brandName" class="ic-brand">{{ a.brandName }}</span>
                <span v-if="a.category" class="ic-cate">{{ a.category }}</span>
              </div>
              <p class="ic-desc">{{ a.description || '卖家未填写描述' }}</p>
              <div class="ic-seller">
                卖家：{{ a.sellerNickname || a.sellerUsername || '—' }}
                <span v-if="a.sellerPhone">· {{ a.sellerPhone }}</span>
              </div>
              <div class="ic-remark" v-if="a.auditRemark">
                审核意见：{{ a.auditRemark }}
              </div>
            </div>

            <div class="ic-side">
              <div class="ic-price">¥{{ a.price }}</div>
              <div class="ic-qty">数量 {{ a.quantity }}</div>
              <div class="ic-actions" v-if="a.status === 0">
                <button v-if="!a.receivedAt" class="btn pass" @click="markFulfilment(a)">确认收到实物</button>
                <template v-else>
                  <button class="btn pass" @click="openAudit(a, true)">通过并上架</button>
                  <button class="btn reject" @click="openAudit(a, false)">驳回</button>
                </template>
              </div>
              <button v-else-if="a.status === 2 && a.receivedAt && !a.returnedAt"
                      class="btn view" @click="markFulfilment(a, true)">登记退回运单</button>
              <div class="ic-linked" v-else-if="a.status === 1 && a.productId">
                <button class="btn view" @click="$router.push('/product/' + a.productId)">
                  查看商品 →
                </button>
              </div>
            </div>
          </div>
        </div>
        <div class="empty" v-else>
          <p>{{ loading ? '加载中…' : '暂无记录' }}</p>
        </div>
      </div>

      <!-- ============ 我的商品 ============ -->
      <div v-if="tab === 'product'">
        <div class="prod-grid" v-if="products.length">
          <div v-for="p in products" :key="p.id" class="pcard" :class="{ off: p.status !== 1 }">
            <div class="pc-img" @click="$router.push('/product/' + p.id)">
              <img :src="p.image" :alt="p.name" loading="lazy" />
              <span class="pc-src" v-if="p.sourceType === 1">个人闲置</span>
            </div>
            <div class="pc-body">
              <div class="pc-name">{{ p.name }}</div>
              <div class="pc-price">¥{{ p.price }}</div>
              <div class="pc-meta">
                库存 {{ p.stock }} · 已售 {{ p.sales }}
                <span v-if="p.conditionLevel"> · {{ p.conditionLevel }}</span>
              </div>
              <div class="pc-actions">
                <button class="btn small" @click="toggleStatus(p)">
                  {{ p.status === 1 ? '下架' : '上架' }}
                </button>
                <button class="btn small danger" @click="doDelete(p)">删除</button>
              </div>
            </div>
          </div>
        </div>
        <div class="empty" v-else><p>还没有发布商品</p></div>
      </div>

      <!-- ============ 发布商品 ============ -->
      <div v-if="tab === 'create'" class="create-panel">
        <div class="cp-row">
          <label class="ff">
            <span>商品名称 <em>*</em></span>
            <input v-model="form.name" maxlength="100" placeholder="例如：Air Jordan 1 高帮篮球鞋" />
          </label>
          <label class="ff">
            <span>副标题</span>
            <input v-model="form.subtitle" maxlength="100" placeholder="卖点，如 经典配色 / 缓震中底" />
          </label>
        </div>
        <div class="cp-row three">
          <label class="ff">
            <span>分类</span>
            <select v-model="form.category">
              <option v-for="c in categoryOptions" :key="c" :value="c">{{ c }}</option>
            </select>
          </label>
          <label class="ff">
            <span>风格</span>
            <select v-model="form.styleTag">
              <option v-for="s in styleOptions" :key="s" :value="s">{{ s }}</option>
            </select>
          </label>
          <label class="ff">
            <span>库存</span>
            <input v-model.number="form.stock" type="number" min="0" />
          </label>
        </div>
        <div class="cp-row">
          <label class="ff">
            <span>售价 <em>*</em></span>
            <input v-model.number="form.price" type="number" min="1" placeholder="¥" />
          </label>
          <label class="ff">
            <span>原价</span>
            <input v-model.number="form.originalPrice" type="number" min="1" placeholder="¥" />
          </label>
        </div>
        <label class="ff full">
          <span>商品图片 <em>*</em></span>
          <input v-model="form.image" placeholder="/img/xxx.png 或图片地址" />
        </label>
        <label class="ff full">
          <span>商品描述</span>
          <textarea v-model="form.description" rows="4" maxlength="1000"
                    placeholder="材质、版型、穿着建议等"></textarea>
        </label>

        <div class="img-picker">
          <span class="ip-label">快速选图</span>
          <div class="ip-list">
            <button v-for="img in quickImages" :key="img" class="ip-item"
                    :class="{ on: form.image === img }" @click="form.image = img">
              <img :src="img" alt="" loading="lazy" />
            </button>
          </div>
        </div>

        <button class="btn primary big" :disabled="creating" @click="doCreate">
          {{ creating ? '发布中…' : '发布商品' }}
        </button>
      </div>
    </div>

    <!-- ============ 审核弹窗 ============ -->
    <transition name="fade">
      <div v-if="audit.open" class="au-mask" @click.self="audit.open = false">
        <div class="au-modal">
          <header class="au-head">
            <h3>{{ audit.pass ? '确认通过并上架' : '驳回闲置物品' }}</h3>
            <button class="au-close" @click="audit.open = false">×</button>
          </header>
          <div class="au-body">
            <div class="au-item">
              <img :src="audit.row?.image" alt="" />
              <div>
                <div class="au-title">{{ audit.row?.title }}</div>
                <div class="au-meta">{{ audit.row?.conditionLevel }} · ¥{{ audit.row?.price }}</div>
              </div>
            </div>
            <p class="au-tip" v-if="audit.pass">
              通过后该物品会立即上架，买家可以直接下单购买。
            </p>
            <label class="ff full">
              <span>{{ audit.pass ? '审核意见（选填）' : '驳回原因（必填）' }}</span>
              <textarea v-model="audit.remark" rows="3" maxlength="300"
                        :placeholder="audit.pass ? '如：品相良好，准予上架' : '如：图片模糊，无法确认成色'"></textarea>
            </label>
            <div class="au-actions">
              <button class="btn" @click="audit.open = false">取消</button>
              <button class="btn primary" :disabled="audit.saving" @click="doAudit">
                {{ audit.saving ? '处理中…' : (audit.pass ? '确认通过' : '确认驳回') }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import {
  getEnterpriseIdleList, auditIdle, getEnterpriseProducts, updateIdleFulfilment,
  createEnterpriseProduct, deleteEnterpriseProduct,
  setEnterpriseProductStatus, getEnterpriseStats
} from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || 'null')

const tab = ref('idle')
const loading = ref(false)
const creating = ref(false)

const stats = ref({})
const idleList = ref([])
const products = ref([])
const idleFilter = ref(0)

const idleFilters = [
  { label: '待审核', value: 0 },
  { label: '已通过', value: 1 },
  { label: '已驳回', value: 2 },
  { label: '全部', value: null }
]

const categoryOptions = ['上衣', '裤装', '鞋履', '配饰', '家居服', '运动装备', '数码', '厨房生活', '美妆']
const styleOptions = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']

const form = reactive({
  name: '', subtitle: '', category: '上衣', styleTag: '街头',
  price: null, originalPrice: null, stock: 100, image: '', description: ''
})

const quickImages = [
  '/img/look/1040945.jpg', '/img/look/1183266.jpg', '/img/look/1681010.jpg',
  '/img/look/2884884.jpg', '/img/look/2887766.jpg', '/img/look/6311393.jpg',
  '/img/shoe1.png', '/img/bag1.png', '/img/digi1.png', '/img/toy1.png'
]

const audit = reactive({ open: false, row: null, pass: true, remark: '', saving: false })

function statusText(s) {
  return ['待审核', '已通过', '已驳回', '已撤回'][s] || '—'
}
function statusClass(s) {
  return ['pending', 'passed', 'rejected', 'withdrawn'][s] || ''
}

async function loadStats() {
  try {
    const res = await getEnterpriseStats()
    stats.value = res.data || {}
  } catch (e) { /* 忽略 */ }
}

async function loadIdle() {
  loading.value = true
  try {
    const res = await getEnterpriseIdleList(idleFilter.value)
    idleList.value = res.data || []
  } catch (e) {
    toast.warning(e?.response?.data?.message || '加载失败')
    idleList.value = []
  } finally {
    loading.value = false
  }
}

async function loadProducts() {
  try {
    const res = await getEnterpriseProducts()
    products.value = res.data || []
  } catch (e) {
    products.value = []
  }
}

function openAudit(row, pass) {
  audit.open = true
  audit.row = row
  audit.pass = pass
  audit.remark = ''
}

async function markFulfilment(row, returning = false) {
  const tracking = returning ? window.prompt('填写退回闲置的运单号')?.trim() : undefined
  if (returning ? !tracking : !window.confirm('确认已收到这件待查验的闲置商品？')) return
  try {
    await updateIdleFulfilment(row.id, tracking)
    await loadIdle()
  } catch {
    // 请求拦截器显示失败原因。
  }
}

async function doAudit() {
  if (!audit.pass && !audit.remark.trim()) {
    toast.warning('请填写驳回原因')
    return
  }
  audit.saving = true
  try {
    const res = await auditIdle(audit.row.id, audit.pass, audit.remark)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '操作成功')
      audit.open = false
      await Promise.all([loadIdle(), loadStats()])
      if (audit.pass) loadProducts()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '操作失败')
  } finally {
    audit.saving = false
  }
}

async function toggleStatus(p) {
  try {
    const res = await setEnterpriseProductStatus(p.id, p.status === 1 ? 0 : 1)
    if ((res.data || {}).success) {
      toast.success((res.data || {}).message)
      await Promise.all([loadProducts(), loadStats()])
    }
  } catch (e) {
    toast.warning('操作失败')
  }
}

async function doDelete(p) {
  if (!window.confirm(`确认删除「${p.name}」？删除后买家将无法看到该商品`)) return
  try {
    const res = await deleteEnterpriseProduct(p.id)
    if ((res.data || {}).success) {
      toast.success('已删除')
      await Promise.all([loadProducts(), loadStats()])
    }
  } catch (e) {
    toast.warning('删除失败')
  }
}

async function doCreate() {
  if (!form.name.trim()) { toast.warning('请填写商品名称'); return }
  if (!form.price) { toast.warning('请填写售价'); return }
  if (!form.image.trim()) { toast.warning('请选择商品图片'); return }

  creating.value = true
  try {
    const res = await createEnterpriseProduct({ ...form })
    if ((res.data || {}).success) {
      toast.success('商品已发布')
      form.name = ''
      form.subtitle = ''
      form.price = null
      form.originalPrice = null
      form.image = ''
      form.description = ''
      tab.value = 'product'
      await Promise.all([loadProducts(), loadStats()])
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发布失败')
  } finally {
    creating.value = false
  }
}

onMounted(async () => {
  if (!user || user.role !== 3) {
    toast.warning('仅企业账号可访问')
    router.push('/')
    return
  }
  await Promise.all([loadStats(), loadIdle(), loadProducts()])
})
</script>

<style scoped>
.ent-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 1180px; margin: 0 auto; padding: 32px 24px 80px; }

/* 头部 */
.ent-hero {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 22px 24px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  border-left: 2px solid var(--acid);
  margin-bottom: 20px;
  flex-wrap: wrap;
}
.eh-logo {
  width: 62px; height: 62px;
  object-fit: cover;
  border: 1px solid var(--line-strong);
  flex-shrink: 0;
}
.eh-info { flex: 1; min-width: 180px; }
.eh-en {
  font-family: var(--font-mono);
  font-size: 9.5px; letter-spacing: 2px; color: var(--acid);
}
.eh-name {
  font-family: var(--font-display);
  font-size: 24px; margin: 7px 0 0; color: var(--text);
}
.eh-sub { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-3); margin: 6px 0 0; }
.eh-stats { display: flex; gap: 22px; flex-wrap: wrap; }
.ehs {
  background: none; border: none; cursor: pointer; font-family: inherit;
  display: flex; flex-direction: column; align-items: center; gap: 4px;
  transition: opacity 0.18s;
}
.ehs:hover { opacity: 0.7; }
.ehs em {
  font-style: normal; font-family: var(--font-display);
  font-size: 21px; color: var(--acid);
}
.ehs span { font-size: 10px; color: var(--text-4); }

/* 标签 */
.ent-tabs {
  display: flex; gap: 4px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 18px;
}
.etab {
  position: relative;
  padding: 11px 24px;
  background: none; border: none;
  color: var(--text-3); font-size: 13.5px; font-weight: 600;
  cursor: pointer; font-family: inherit;
  display: flex; align-items: center; gap: 6px;
}
.etab:hover { color: var(--text); }
.etab.on { color: var(--acid); }
.etab.on::after {
  content: ''; position: absolute; left: 12px; right: 12px; bottom: -1px;
  height: 2px; background: var(--acid); box-shadow: 0 0 10px var(--acid-glow);
}
.et-badge {
  font-family: var(--font-mono); font-size: 9px;
  background: var(--hot); color: #fff;
  padding: 1px 5px; border-radius: 8px;
}

.sub-tabs { display: flex; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.stab {
  padding: 6px 16px;
  background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-3); font-size: 12px; cursor: pointer; font-family: inherit;
  transition: all 0.18s;
}
.stab:hover { border-color: var(--acid); color: var(--acid); }
.stab.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }

/* 闲置卡片 */
.idle-list { display: flex; flex-direction: column; gap: 12px; }
.idle-card {
  display: flex; gap: 16px; padding: 15px;
  background: var(--ink-3); border: 1px solid var(--line);
}
.ic-img {
  width: 96px; height: 96px; object-fit: cover;
  flex-shrink: 0; background: var(--ink-2);
}
.ic-body { flex: 1; min-width: 0; }
.ic-top { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.ic-title { font-size: 14.5px; font-weight: 700; color: var(--text); margin: 0; }
.ic-status {
  font-family: var(--font-mono); font-size: 9.5px;
  padding: 2px 8px; border: 1px solid;
}
.ic-status.pending { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.ic-status.passed { color: #6fa86f; border-color: rgba(111,168,111,0.5); }
.ic-status.rejected { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.ic-status.withdrawn { color: var(--text-4); border-color: var(--line); }

.ic-meta { display: flex; gap: 7px; margin-top: 8px; flex-wrap: wrap; }
.ic-cond, .ic-brand, .ic-cate {
  font-family: var(--font-mono); font-size: 9.5px;
  padding: 1px 7px; border: 1px solid var(--line-strong); color: var(--text-3);
}
.ic-cond { color: var(--acid); border-color: rgba(217,164,65,0.4); }
.ic-desc {
  font-size: 12px; color: var(--text-3); line-height: 1.7;
  margin: 9px 0 0;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.ic-seller { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); margin-top: 8px; }
.ic-remark {
  font-size: 11.5px; color: var(--hot);
  margin-top: 8px; padding: 6px 10px;
  background: rgba(194,90,58,0.08); border-left: 2px solid var(--hot);
}

.ic-side {
  display: flex; flex-direction: column; align-items: flex-end;
  gap: 7px; flex-shrink: 0; min-width: 130px;
}
.ic-price { font-family: var(--font-display); font-size: 20px; color: var(--acid); }
.ic-qty { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }
.ic-actions { display: flex; flex-direction: column; gap: 6px; width: 100%; margin-top: 4px; }

/* 按钮 */
.btn {
  padding: 8px 16px;
  background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12px; cursor: pointer; font-family: inherit;
  transition: all 0.18s; white-space: nowrap;
}
.btn:hover { border-color: var(--acid); color: var(--acid); }
.btn.pass { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.btn.pass:hover { background: #fff; }
.btn.reject { color: var(--hot); border-color: rgba(194,90,58,0.45); }
.btn.reject:hover { background: rgba(194,90,58,0.12); border-color: var(--hot); }
.btn.view { color: var(--acid); border-color: rgba(217,164,65,0.45); }
.btn.small { padding: 5px 12px; font-size: 11px; }
.btn.danger { color: var(--hot); border-color: rgba(194,90,58,0.4); }
.btn.big { padding: 11px 34px; }
.btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.btn.primary:hover { background: #fff; }
.btn:disabled { opacity: 0.6; cursor: not-allowed; }

/* 商品网格 */
.prod-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 14px;
}
.pcard {
  background: var(--ink-3); border: 1px solid var(--line);
  overflow: hidden; transition: border-color 0.2s;
}
.pcard:hover { border-color: var(--line-strong); }
.pcard.off { opacity: 0.55; }
.pc-img { position: relative; aspect-ratio: 1; cursor: pointer; }
.pc-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pc-src {
  position: absolute; top: 7px; left: 7px;
  font-family: var(--font-mono); font-size: 8.5px;
  background: var(--acid); color: var(--ink);
  padding: 1px 6px;
}
.pc-body { padding: 11px 12px 13px; }
.pc-name {
  font-size: 12.5px; color: var(--text); font-weight: 600;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.pc-price { font-family: var(--font-display); font-size: 16px; color: var(--acid); margin-top: 6px; }
.pc-meta { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); margin-top: 5px; }
.pc-actions { display: flex; gap: 6px; margin-top: 10px; }

/* 发布表单 */
.create-panel {
  background: var(--ink-3); border: 1px solid var(--line);
  padding: 22px 24px;
}
.cp-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 14px; }
.cp-row.three { grid-template-columns: repeat(3, 1fr); }
@media (max-width: 760px) { .cp-row, .cp-row.three { grid-template-columns: 1fr; } }

.ff { display: flex; flex-direction: column; gap: 7px; }
.ff.full { width: 100%; margin-bottom: 14px; }
.ff span { font-family: var(--font-mono); font-size: 10px; letter-spacing: 1px; color: var(--text-3); }
.ff span em { color: var(--hot); font-style: normal; }
.ff input, .ff select, .ff textarea {
  background: var(--ink-4); border: 1px solid var(--line-strong);
  color: var(--text); padding: 10px 12px; font-size: 13.5px;
  font-family: inherit; outline: none; transition: border-color 0.2s;
  width: 100%; box-sizing: border-box; resize: vertical;
}
.ff input:focus, .ff select:focus, .ff textarea:focus { border-color: var(--acid); }

.img-picker { margin-bottom: 18px; }
.ip-label {
  font-family: var(--font-mono); font-size: 10px;
  letter-spacing: 1px; color: var(--text-3); display: block; margin-bottom: 9px;
}
.ip-list { display: flex; gap: 7px; flex-wrap: wrap; }
.ip-item {
  width: 56px; height: 56px; padding: 0;
  overflow: hidden; background: var(--ink-2);
  border: 1px solid var(--line); cursor: pointer; transition: all 0.18s;
}
.ip-item:hover { border-color: var(--acid); }
.ip-item.on { border-color: var(--acid); box-shadow: 0 0 0 2px var(--acid-glow); }
.ip-item img { width: 100%; height: 100%; object-fit: cover; display: block; }

/* 审核弹窗 */
.au-mask {
  position: fixed; inset: 0; z-index: 1200;
  background: rgba(4,4,6,0.88); backdrop-filter: blur(4px);
  display: flex; align-items: center; justify-content: center; padding: 20px;
}
.au-modal {
  width: 480px; max-width: 100%;
  background: var(--ink-3); border: 1px solid var(--line-strong);
  border-top: 2px solid var(--acid);
}
.au-head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 16px 22px; border-bottom: 1px solid var(--line);
}
.au-head h3 { font-family: var(--font-display); font-size: 16px; margin: 0; color: var(--text); }
.au-close { background: none; border: none; color: var(--text-3); font-size: 22px; cursor: pointer; line-height: 1; }
.au-close:hover { color: var(--hot); }
.au-body { padding: 20px 22px 22px; }
.au-item { display: flex; gap: 12px; align-items: center; margin-bottom: 15px; }
.au-item img { width: 54px; height: 54px; object-fit: cover; background: var(--ink-2); }
.au-title { font-size: 13.5px; font-weight: 700; color: var(--text); }
.au-meta { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-3); margin-top: 4px; }
.au-tip {
  font-size: 12px; color: var(--acid); line-height: 1.7;
  margin: 0 0 15px; padding: 9px 12px;
  background: rgba(217,164,65,0.08); border-left: 2px solid var(--acid);
}
.au-actions {
  display: flex; justify-content: flex-end; gap: 10px;
  margin-top: 18px; padding-top: 15px; border-top: 1px solid var(--line);
}

.empty { text-align: center; padding: 60px 20px; }
.empty p { color: var(--text-4); font-size: 13px; }

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
