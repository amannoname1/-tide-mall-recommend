<template>
  <div class="idle-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <span class="page-no">SELL YOUR IDLE</span>
        <h1 class="page-title">出售闲置</h1>
        <p class="page-sub">
          提交物品 → 品牌官方审核 → 通过后自动上架
        </p>
      </header>

      <!-- 流程说明 -->
      <div class="flow">
        <div class="flow-step">
          <span class="fs-no">01</span>
          <span class="fs-title">填写物品信息</span>
          <span class="fs-desc">名称、成色、期望售价</span>
        </div>
        <span class="flow-arrow">→</span>
        <div class="flow-step">
          <span class="fs-no">02</span>
          <span class="fs-title">品牌方审核</span>
          <span class="fs-desc">核验真伪与品相</span>
        </div>
        <span class="flow-arrow">→</span>
        <div class="flow-step">
          <span class="fs-no">03</span>
          <span class="fs-title">审核通过上架</span>
          <span class="fs-desc">买家可直接下单</span>
        </div>
      </div>

      <div class="tabs">
        <button class="tab" :class="{ on: tab === 'submit' }" @click="tab = 'submit'">提交闲置</button>
        <button class="tab" :class="{ on: tab === 'mine' }" @click="tab = 'mine'; loadMine()">
          我的提交
          <span class="tb-badge" v-if="pendingCount > 0">{{ pendingCount }}</span>
        </button>
      </div>

      <!-- ============ 提交表单 ============ -->
      <div v-if="tab === 'submit'" class="form-panel">
        <!-- 选择审核企业 -->
        <div class="field">
          <span class="flabel">交给哪家企业审核 <em>*</em></span>
          <div class="ent-grid">
            <button v-for="e in enterprises" :key="e.id"
                    class="ent-card" :class="{ on: form.enterpriseId === e.id }"
                    @click="form.enterpriseId = e.id">
              <img :src="e.logo" :alt="e.name" loading="lazy" />
              <div class="ec-info">
                <div class="ec-name">{{ e.name }}</div>
                <div class="ec-tag">{{ e.brandTag }} · {{ e.mainCategory }}</div>
              </div>
            </button>
          </div>
        </div>

        <div class="row">
          <label class="field">
            <span class="flabel">物品名称 <em>*</em></span>
            <input v-model="form.title" maxlength="100" placeholder="如：Air Jordan 1 黑红 42码" />
          </label>
          <label class="field">
            <span class="flabel">品牌</span>
            <input v-model="form.brandName" maxlength="50" placeholder="如：Nike" />
          </label>
        </div>

        <div class="row three">
          <label class="field">
            <span class="flabel">分类</span>
            <select v-model="form.category">
              <option v-for="c in categoryOptions" :key="c" :value="c">{{ c }}</option>
            </select>
          </label>
          <label class="field">
            <span class="flabel">成色 <em>*</em></span>
            <select v-model="form.conditionLevel">
              <option v-for="c in conditions" :key="c" :value="c">{{ c }}</option>
            </select>
          </label>
          <label class="field">
            <span class="flabel">数量</span>
            <input v-model.number="form.quantity" type="number" min="1" max="99" />
          </label>
        </div>

        <div class="row">
          <label class="field">
            <span class="flabel">期望售价 <em>*</em></span>
            <input v-model.number="form.price" type="number" min="1" placeholder="¥" />
          </label>
          <label class="field">
            <span class="flabel">风格标签</span>
            <select v-model="form.styleTag">
              <option v-for="s in styleOptions" :key="s" :value="s">{{ s }}</option>
            </select>
          </label>
        </div>

        <div class="field full">
          <span class="flabel">物品照片 <em>*</em></span>
          <div class="photo-grid">
            <button v-for="img in photoOptions" :key="img"
                    class="photo" :class="{ on: form.images.includes(img) }"
                    @click="togglePhoto(img)">
              <img :src="img" alt="" loading="lazy" />
              <span class="photo-check" v-if="form.images.includes(img)">✓</span>
            </button>
          </div>
          <span class="fhint">选中的照片会展示给买家，建议选能看清成色的图</span>
        </div>

        <label class="field full">
          <span class="flabel">物品描述</span>
          <textarea v-model="form.description" rows="4" maxlength="1000"
                    placeholder="什么时候买的、穿过几次、有无瑕疵等，写清楚更容易通过审核"></textarea>
        </label>

        <div class="submit-bar">
          <div class="sb-info">
            <span v-if="selectedEnt">将提交给 <em>{{ selectedEnt.name }}</em> 审核</span>
            <span v-else class="warn">请先选择审核企业</span>
          </div>
          <button class="btn primary big" :disabled="submitting" @click="doSubmit">
            {{ submitting ? '提交中…' : '提交审核' }}
          </button>
        </div>
      </div>

      <!-- ============ 我的提交 ============ -->
      <div v-if="tab === 'mine'">
        <div class="mine-list" v-if="myList.length">
          <div v-for="a in myList" :key="a.id" class="mine-card">
            <img class="mc-img" :src="a.image || '/img/1.png'" :alt="a.title" loading="lazy" />
            <div class="mc-body">
              <div class="mc-top">
                <h3 class="mc-title">{{ a.title }}</h3>
                <span class="mc-status" :class="statusClass(a.status)">{{ statusText(a.status) }}</span>
              </div>
              <div class="mc-meta">
                <span>{{ a.conditionLevel }}</span>
                <span>¥{{ a.price }}</span>
                <span v-if="a.enterpriseName">受理：{{ a.enterpriseName }}</span>
              </div>
              <div class="mc-remark" v-if="a.auditRemark">
                {{ a.status === 2 ? '驳回原因' : '审核意见' }}：{{ a.auditRemark }}
              </div>
              <ol class="idle-timeline">
                <li>提交申请 · {{ fmtTime(a.createdAt) }}</li>
                <li v-if="a.receivedAt">企业已收到实物 · {{ fmtTime(a.receivedAt) }}</li>
                <li v-else-if="a.status === 0">等待企业收到实物</li>
                <li v-if="a.auditedAt">{{ a.status === 1 ? '查验通过并上架' : '查验未通过' }} · {{ fmtTime(a.auditedAt) }}</li>
                <li v-else-if="a.receivedAt && a.status === 0">实物查验中</li>
                <li v-if="a.returnedAt">已寄回 · {{ fmtTime(a.returnedAt) }} · 运单 {{ a.returnTracking }}</li>
                <li v-else-if="a.status === 2 && a.receivedAt">等待企业寄回</li>
              </ol>
            </div>
            <div class="mc-actions">
              <button v-if="a.status === 0 && !a.receivedAt" class="btn small danger" @click="doWithdraw(a)">
                撤回
              </button>
              <button v-if="a.status === 1 && a.productId" class="btn small"
                      @click="$router.push('/product/' + a.productId)">
                查看商品 →
              </button>
            </div>
          </div>
        </div>
        <div class="empty" v-else>
          <p>还没有提交过闲置</p>
          <button class="btn primary" @click="tab = 'submit'">去看看</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getEnterpriseList, submitIdle, getMyIdle, withdrawIdle } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || 'null')

const tab = ref('submit')
const submitting = ref(false)
const enterprises = ref([])
const myList = ref([])

const categoryOptions = ['上衣', '裤装', '鞋履', '配饰', '家居服', '运动装备', '数码', '厨房生活', '美妆']
const styleOptions = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']
const conditions = ['全新', '九五新', '九成新', '八成新', '七成新', '六成新']

const photoOptions = [
  '/img/look/1040945.jpg', '/img/look/1183266.jpg', '/img/look/1681010.jpg',
  '/img/look/2884884.jpg', '/img/look/2887766.jpg', '/img/look/2896845.jpg',
  '/img/look/1040880.jpg', '/img/look/6311393.jpg', '/img/look/2065195.jpg',
  '/img/shoe1.png', '/img/shoe2.png', '/img/bag1.png', '/img/digi1.png'
]

const form = reactive({
  enterpriseId: null, title: '', brandName: '', category: '鞋履',
  conditionLevel: '九成新', quantity: 1, price: null,
  styleTag: '街头', images: [], description: ''
})

const selectedEnt = computed(() =>
  enterprises.value.find(e => e.id === form.enterpriseId) || null)

const pendingCount = computed(() =>
  myList.value.filter(x => x.status === 0).length)

function statusText(s) {
  return ['待审核', '已通过', '已驳回', '已撤回'][s] || '—'
}
function statusClass(s) {
  return ['pending', 'passed', 'rejected', 'withdrawn'][s] || ''
}
function fmtTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 16) : ''
}

function togglePhoto(img) {
  const i = form.images.indexOf(img)
  if (i >= 0) form.images.splice(i, 1)
  else if (form.images.length < 5) form.images.push(img)
  else toast.warning('最多选 5 张照片')
}

async function loadEnterprises() {
  try {
    const res = await getEnterpriseList()
    enterprises.value = res.data || []
  } catch (e) {
    enterprises.value = []
  }
}

async function loadMine() {
  if (!user) return
  try {
    const res = await getMyIdle()
    myList.value = res.data || []
  } catch (e) {
    myList.value = []
  }
}

async function doSubmit() {
  if (!user) { router.push('/login'); return }
  if (!form.enterpriseId) { toast.warning('请选择审核企业'); return }
  if (!form.title.trim()) { toast.warning('请填写物品名称'); return }
  if (!form.price) { toast.warning('请填写期望售价'); return }
  if (!form.images.length) { toast.warning('请至少选一张照片'); return }

  submitting.value = true
  try {
    const res = await submitIdle({
      enterpriseId: form.enterpriseId,
      title: form.title,
      category: form.category,
      brandName: form.brandName,
      styleTag: form.styleTag,
      conditionLevel: form.conditionLevel,
      price: form.price,
      quantity: form.quantity,
      images: form.images.join(','),
      description: form.description
    })
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '已提交')
      form.title = ''
      form.brandName = ''
      form.price = null
      form.images = []
      form.description = ''
      tab.value = 'mine'
      await loadMine()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

async function doWithdraw(a) {
  if (!window.confirm('确认撤回这条提交？')) return
  try {
    const res = await withdrawIdle(a.id)
    if ((res.data || {}).success) {
      toast.success('已撤回')
      await loadMine()
    }
  } catch (e) {
    toast.warning('撤回失败')
  }
}

onMounted(async () => {
  await Promise.all([loadEnterprises(), loadMine()])
})
</script>

<style scoped>
.idle-timeline { margin: 10px 0 0; padding-left: 19px; color: var(--text-2); font-size: 13px; line-height: 1.65; overflow-wrap: anywhere; }
.idle-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 1000px; margin: 0 auto; padding: 34px 24px 80px; }

.page-head { margin-bottom: 22px; }
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 9px 0 0; color: var(--text); letter-spacing: -0.5px;
}
.page-sub { font-size: 13px; color: var(--text-3); margin: 9px 0 0; }

/* 流程条 */
.flow {
  display: flex; align-items: center; gap: 12px;
  padding: 16px 20px; margin-bottom: 22px;
  background: var(--ink-3); border: 1px solid var(--line);
  flex-wrap: wrap;
}
.flow-step { display: flex; flex-direction: column; gap: 4px; flex: 1; min-width: 120px; }
.fs-no { font-family: var(--font-mono); font-size: 9.5px; color: var(--acid); }
.fs-title { font-size: 12.5px; font-weight: 700; color: var(--text); }
.fs-desc { font-size: 10.5px; color: var(--text-4); }
.flow-arrow { color: var(--line-strong); font-size: 15px; }

.tabs { display: flex; gap: 4px; border-bottom: 1px solid var(--line); margin-bottom: 20px; }
.tab {
  position: relative; padding: 11px 22px;
  background: none; border: none; color: var(--text-3);
  font-size: 13.5px; font-weight: 600; cursor: pointer; font-family: inherit;
  display: flex; align-items: center; gap: 6px;
}
.tab:hover { color: var(--text); }
.tab.on { color: var(--acid); }
.tab.on::after {
  content: ''; position: absolute; left: 12px; right: 12px; bottom: -1px;
  height: 2px; background: var(--acid);
}
.tb-badge {
  font-family: var(--font-mono); font-size: 9px;
  background: var(--hot); color: #fff; padding: 1px 5px; border-radius: 8px;
}

/* 表单 */
.form-panel { background: var(--ink-3); border: 1px solid var(--line); padding: 22px 24px; }
.row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 15px; }
.row.three { grid-template-columns: repeat(3, 1fr); }
@media (max-width: 700px) { .row, .row.three { grid-template-columns: 1fr; } }

.field { display: flex; flex-direction: column; gap: 7px; }
.field.full { margin-bottom: 15px; }
.flabel { font-family: var(--font-mono); font-size: 10px; letter-spacing: 1px; color: var(--text-3); }
.flabel em { color: var(--hot); font-style: normal; }
.field input, .field select, .field textarea {
  background: var(--ink-4); border: 1px solid var(--line-strong);
  color: var(--text); padding: 10px 12px; font-size: 13.5px;
  font-family: inherit; outline: none; transition: border-color 0.2s;
  width: 100%; box-sizing: border-box; resize: vertical;
}
.field input:focus, .field select:focus, .field textarea:focus { border-color: var(--acid); }

/* 企业选择 */
.ent-grid {
  display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 9px; margin-bottom: 15px;
}
.ent-card {
  display: flex; align-items: center; gap: 10px;
  padding: 10px 12px; background: transparent;
  border: 1px solid var(--line-strong); cursor: pointer;
  font-family: inherit; transition: all 0.18s; text-align: left;
}
.ent-card:hover { border-color: var(--acid); }
.ent-card.on { border-color: var(--acid); background: rgba(217,164,65,0.12); }
.ent-card img { width: 34px; height: 34px; object-fit: cover; flex-shrink: 0; }
.ec-name { font-size: 12.5px; font-weight: 700; color: var(--text); }
.ent-card.on .ec-name { color: var(--acid); }
.ec-tag { font-family: var(--font-mono); font-size: 9px; color: var(--text-4); margin-top: 3px; }

/* 照片选择 */
.photo-grid {
  display: grid; grid-template-columns: repeat(auto-fill, minmax(74px, 1fr));
  gap: 8px; margin-bottom: 6px;
}
.photo {
  position: relative; aspect-ratio: 3/4;
  padding: 0; overflow: hidden; background: var(--ink-2);
  border: 1px solid var(--line); cursor: pointer; transition: all 0.18s;
}
.photo:hover { border-color: var(--acid); }
.photo.on { border-color: var(--acid); box-shadow: 0 0 0 2px var(--acid-glow); }
.photo img { width: 100%; height: 100%; object-fit: cover; display: block; }
.photo-check {
  position: absolute; top: 3px; right: 3px;
  width: 17px; height: 17px;
  display: flex; align-items: center; justify-content: center;
  background: var(--acid); color: var(--ink);
  font-size: 10px; font-weight: 800;
}
.fhint { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); }

.submit-bar {
  display: flex; align-items: center; justify-content: space-between;
  gap: 16px; padding-top: 18px; margin-top: 6px;
  border-top: 1px solid var(--line); flex-wrap: wrap;
}
.sb-info { font-size: 12.5px; color: var(--text-3); }
.sb-info em { color: var(--acid); font-style: normal; font-weight: 700; }
.sb-info .warn { color: var(--hot); }

/* 我的提交 */
.mine-list { display: flex; flex-direction: column; gap: 12px; }
.mine-card {
  display: flex; gap: 15px; padding: 14px;
  background: var(--ink-3); border: 1px solid var(--line);
}
.mc-img { width: 84px; height: 84px; object-fit: cover; flex-shrink: 0; background: var(--ink-2); }
.mc-body { flex: 1; min-width: 0; }
.mc-top { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.mc-title { font-size: 14px; font-weight: 700; color: var(--text); margin: 0; }
.mc-status {
  font-family: var(--font-mono); font-size: 9.5px;
  padding: 2px 8px; border: 1px solid;
}
.mc-status.pending { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.mc-status.passed { color: #6fa86f; border-color: rgba(111,168,111,0.5); }
.mc-status.rejected { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.mc-status.withdrawn { color: var(--text-4); border-color: var(--line); }
.mc-meta {
  display: flex; gap: 14px; margin-top: 8px;
  font-family: var(--font-mono); font-size: 10.5px; color: var(--text-3);
}
.mc-remark {
  font-size: 11.5px; color: var(--hot); margin-top: 9px;
  padding: 7px 11px; background: rgba(194,90,58,0.08);
  border-left: 2px solid var(--hot);
}
.mc-time { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); margin-top: 8px; }
.mc-actions { display: flex; flex-direction: column; gap: 6px; flex-shrink: 0; }

.btn {
  padding: 8px 16px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12px; cursor: pointer; font-family: inherit;
  transition: all 0.18s; white-space: nowrap;
}
.btn:hover { border-color: var(--acid); color: var(--acid); }
.btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.btn.primary:hover { background: #fff; }
.btn.small { padding: 5px 13px; font-size: 11px; }
.btn.danger { color: var(--hot); border-color: rgba(194,90,58,0.4); }
.btn.big { padding: 11px 32px; }
.btn:disabled { opacity: 0.6; cursor: not-allowed; }

.empty { text-align: center; padding: 60px 20px; }
.empty p { color: var(--text-4); font-size: 13px; margin-bottom: 16px; }
</style>
