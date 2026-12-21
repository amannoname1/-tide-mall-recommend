<template>
  <div class="mk-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <div>
          <span class="page-no">MARKETING CENTER</span>
          <h1 class="page-title">营销管理</h1>
          <p class="page-sub">平台券发布 · 限量抽签发布 · 全站券管理</p>
        </div>
        <div class="head-stats">
          <span class="hs"><em>{{ coupons.length }}</em> 券总数</span>
          <span class="hs"><em>{{ drops.length }}</em> 抽签活动</span>
        </div>
      </header>

      <!-- 标签 -->
      <div class="mtabs">
        <button class="mtab" :class="{ on: tab === 'coupon' }" @click="tab = 'coupon'">发布优惠券</button>
        <button class="mtab" :class="{ on: tab === 'couponList' }" @click="tab = 'couponList'">券管理</button>
        <button class="mtab" :class="{ on: tab === 'drop' }" @click="tab = 'drop'">发布抽签</button>
        <button class="mtab" :class="{ on: tab === 'dropList' }" @click="tab = 'dropList'">抽签管理</button>
      </div>

      <!-- ============ 发布优惠券 ============ -->
      <div v-if="tab === 'coupon'">
        <div class="sec">
          <div class="sec-head">
            <h3>选择券档位</h3>
            <span class="sec-note">平台券全场通用，比商家券档位更丰富</span>
          </div>
          <div class="preset-grid">
            <button v-for="p in presets" :key="p.key" class="preset"
                    :class="{ on: cf.presetKey === p.key }"
                    @click="cf.presetKey = p.key">
              <div class="pr-name">{{ p.name }}</div>
              <div class="pr-desc">{{ p.desc }}</div>
            </button>
          </div>

          <label class="ff full">
            <span>券名称（留空用档位默认名）</span>
            <input v-model="cf.customName" maxlength="50" placeholder="例如：双十一全场通用券" />
          </label>

          <div class="form-row">
            <label class="ff">
              <span>发行数量</span>
              <input v-model.number="cf.totalCount" type="number" min="1" max="100000" />
              <span class="fh">1 - 100000 张</span>
            </label>
            <label class="ff">
              <span>有效天数</span>
              <input v-model.number="cf.validDays" type="number" min="1" max="365" />
              <span class="fh">1 - 365 天</span>
            </label>
            <label class="ff">
              <span>每人限领</span>
              <input v-model.number="cf.limitPerUser" type="number" min="1" max="10" />
              <span class="fh">1 - 10 张</span>
            </label>
            <button class="btn primary big" :disabled="issuing" @click="doIssue">
              {{ issuing ? '发布中…' : '发布平台券' }}
            </button>
          </div>
        </div>
      </div>

      <!-- ============ 券管理 ============ -->
      <div v-if="tab === 'couponList'">
        <div class="sec">
          <div class="sec-head"><h3>全部优惠券</h3></div>
          <div class="tbl" v-if="coupons.length">
            <div class="tbl-head">
              <span>券名称</span><span>面额</span><span>发放方</span>
              <span>发行/已领</span><span>状态</span><span>操作</span>
            </div>
            <div v-for="c in coupons" :key="c.id" class="tbl-row" :class="{ off: c.status === 0 }">
              <span class="td-name">{{ c.name }}</span>
              <span class="td-amount">
                <template v-if="c.type === 1">¥{{ Number(c.amount).toFixed(0) }}</template>
                <template v-else>{{ (Number(c.discount) * 10).toFixed(1) }}折</template>
              </span>
              <span class="td-issuer">
                {{ c.issuerType === 0 ? '平台' : (c.shopName || '商家') }}
              </span>
              <span class="td-count">{{ c.issuedCount }}/{{ c.totalCount }}</span>
              <span class="td-state" :class="c.status === 1 ? 'on' : 'off'">
                {{ c.status === 1 ? '启用中' : '已停用' }}
              </span>
              <span class="td-act">
                <button class="btn small" @click="toggleCoupon(c)">
                  {{ c.status === 1 ? '停用' : '启用' }}
                </button>
              </span>
            </div>
          </div>
          <div class="empty" v-else><p>暂无优惠券</p></div>
        </div>
      </div>

      <!-- ============ 发布抽签 ============ -->
      <div v-if="tab === 'drop'">
        <div class="sec">
          <div class="sec-head">
            <h3>发布限量抽签</h3>
            <span class="sec-note">名额不能超过商品库存</span>
          </div>

          <label class="ff full">
            <span>活动标题</span>
            <input v-model="df.title" maxlength="50" placeholder="例如：国潮新品限量抽签" />
          </label>

          <label class="ff full">
            <span>抽签商品</span>
            <select v-model="df.productId">
              <option :value="null">请选择商品</option>
              <option v-for="p in products" :key="p.id" :value="p.id">
                {{ p.name }}（库存 {{ p.stock }}）
              </option>
            </select>
          </label>

          <div class="form-row">
            <label class="ff">
              <span>限量名额</span>
              <input v-model.number="df.totalStock" type="number" min="1" />
            </label>
            <label class="ff">
              <span>几小时后开始</span>
              <input v-model.number="df.startHours" type="number" min="0" max="720" />
              <span class="fh">0 = 立即开始</span>
            </label>
            <label class="ff">
              <span>报名时长（小时）</span>
              <input v-model.number="df.durationHours" type="number" min="1" max="720" />
            </label>
            <label class="ff">
              <span>开奖延迟（小时）</span>
              <input v-model.number="df.drawDelayHours" type="number" min="0" max="720" />
            </label>
          </div>
          <button class="btn primary big" style="margin-top:16px" :disabled="creating" @click="doCreate">
            {{ creating ? '发布中…' : '发布抽签' }}
          </button>
        </div>
      </div>

      <!-- ============ 抽签管理 ============ -->
      <div v-if="tab === 'dropList'">
        <div class="sec">
          <div class="sec-head"><h3>抽签活动</h3></div>
          <div class="drop-list" v-if="drops.length">
            <div v-for="d in drops" :key="d.id" class="dcard" :class="{ over: d.status === 2 }">
              <img :src="d.productImage" alt="" />
              <div class="dc-info">
                <div class="dc-title">{{ d.title }}</div>
                <div class="dc-meta">{{ d.productName }} · 名额 {{ d.totalStock }} · 已参与 {{ d.participantCount }}</div>
                <div class="dc-time">报名截止 {{ fmtTime(d.endTime) }} · 开奖 {{ fmtTime(d.drawTime) }}</div>
              </div>
              <span class="dc-state" :class="d.status === 1 ? 'live' : (d.status === 0 ? 'wait' : 'over')">
                {{ d.status === 1 ? '进行中' : (d.status === 0 ? '未开始' : '已结束') }}
              </span>
              <button v-if="d.status !== 2" class="btn small primary" @click="doDraw(d)">
                  {{ d.participantCount > 0 ? '开奖' : '开奖(无参与者)' }}
                </button>
                <button v-if="d.status !== 2" class="btn small" @click="doClose(d)">结束</button>
            </div>
          </div>
          <div class="empty" v-else><p>暂无抽签活动</p></div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import NavBar from '../../components/NavBar.vue'
import { toast } from '../../utils/toast'
import {
  getAdminCouponPresets, adminIssueCoupon, getAdminCouponList, adminSetCouponStatus,
  getDroppableProducts, getDropAdminList, createDrop, closeDrop, adminDrawDrop
} from '../../api'

const tab = ref('coupon')

const presets = ref([])
const coupons = ref([])
const products = ref([])
const drops = ref([])
const issuing = ref(false)
const creating = ref(false)

const cf = reactive({
  presetKey: 'newbie', customName: '', totalCount: 1000, validDays: 30, limitPerUser: 1
})
const df = reactive({
  title: '', productId: null, totalStock: 10,
  startHours: 0, durationHours: 72, drawDelayHours: 1
})

function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

async function load() {
  try {
    const p = await getAdminCouponPresets()
    presets.value = p.data || []
  } catch (e) { presets.value = [] }

  try {
    const c = await getAdminCouponList()
    coupons.value = c.data || []
  } catch (e) { coupons.value = [] }

  try {
    const pr = await getDroppableProducts()
    products.value = pr.data || []
  } catch (e) { products.value = [] }

  try {
    const d = await getDropAdminList()
    drops.value = d.data || []
  } catch (e) { drops.value = [] }
}

async function doIssue() {
  issuing.value = true
  try {
    const res = await adminIssueCoupon({ ...cf })
    if ((res.data || {}).success) {
      toast.success('平台券已发布')
      await load()
      tab.value = 'couponList'
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发布失败')
  } finally {
    issuing.value = false
  }
}

async function toggleCoupon(c) {
  try {
    const res = await adminSetCouponStatus(c.id, c.status === 1 ? 0 : 1)
    if ((res.data || {}).success) {
      toast.success((res.data || {}).message || '操作成功')
      await load()
    }
  } catch (e) {
    toast.warning('操作失败')
  }
}

async function doCreate() {
  if (!df.title.trim()) { toast.warning('请填写活动标题'); return }
  if (!df.productId) { toast.warning('请选择商品'); return }
  creating.value = true
  try {
    const res = await createDrop({ ...df })
    if ((res.data || {}).success) {
      toast.success('限量抽签已发布')
      df.title = ''
      df.productId = null
      await load()
      tab.value = 'dropList'
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '发布失败')
  } finally {
    creating.value = false
  }
}

/**
 * 手动开奖。
 * 开奖后中签名单会对所有人公示，所以这里做二次确认。
 */
async function doDraw(d) {
  var msg = '确认对活动开奖？开奖后中签名单将对所有人公示，不可撤销'
  if (!window.confirm(msg)) return
  try {
    const res = await adminDrawDrop(d.id)
    const data = res.data || {}
    if (data.success) {
      toast.success(data.message || '开奖完成')
      await load()
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '开奖失败')
  }
}

async function doClose(d) {
  if (!window.confirm('确认结束该抽签活动？')) return
  try {
    const res = await closeDrop(d.id)
    if ((res.data || {}).success) {
      toast.success('活动已结束')
      await load()
    }
  } catch (e) {
    toast.warning('操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.mk-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 1100px; margin: 0 auto; padding: 36px 24px 80px; }

.page-head {
  display: flex; align-items: flex-end; justify-content: space-between; gap: 20px;
  padding-bottom: 20px; border-bottom: 1px solid var(--line); margin-bottom: 20px; flex-wrap: wrap;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 36px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; }
.head-stats { display: flex; gap: 20px; }
.hs { font-size: 11.5px; color: var(--text-3); }
.hs em { font-style: normal; font-family: var(--font-display); font-size: 20px; color: var(--acid); margin-right: 5px; }

.mtabs { display: flex; gap: 4px; border-bottom: 1px solid var(--line); margin-bottom: 20px; flex-wrap: wrap; }
.mtab {
  position: relative; padding: 11px 22px; background: none; border: none;
  color: var(--text-3); font-size: 13.5px; font-weight: 600; cursor: pointer; font-family: inherit;
}
.mtab:hover { color: var(--text); }
.mtab.on { color: var(--acid); }
.mtab.on::after {
  content: ''; position: absolute; left: 12px; right: 12px; bottom: -1px;
  height: 2px; background: var(--acid); box-shadow: 0 0 10px var(--acid-glow);
}

.sec { background: var(--ink-3); border: 1px solid var(--line); padding: 20px 22px; margin-bottom: 16px; }
.sec-head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; margin-bottom: 16px; flex-wrap: wrap; }
.sec-head h3 { font-size: 15px; font-weight: 700; color: var(--text); margin: 0; }
.sec-note { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }

.preset-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-bottom: 18px; }
@media (max-width: 800px) { .preset-grid { grid-template-columns: repeat(2, 1fr); } }
.preset {
  padding: 15px 12px; background: transparent; border: 1px solid var(--line-strong);
  cursor: pointer; font-family: inherit; text-align: center; transition: all 0.18s;
}
.preset:hover { border-color: var(--acid); }
.preset.on { background: rgba(217,164,65,0.14); border-color: var(--acid); }
.pr-name { font-size: 14px; font-weight: 700; color: var(--text); }
.preset.on .pr-name { color: var(--acid); }
.pr-desc { font-size: 10.5px; color: var(--text-4); margin-top: 6px; }

.form-row { display: flex; gap: 14px; align-items: flex-end; flex-wrap: wrap; }
.ff { display: flex; flex-direction: column; gap: 7px; min-width: 140px; }
.ff.full { width: 100%; margin-bottom: 15px; min-width: 0; }
.ff span { font-family: var(--font-mono); font-size: 10px; letter-spacing: 1px; color: var(--text-3); }
.ff input, .ff select {
  background: var(--ink-4); border: 1px solid var(--line-strong); color: var(--text);
  padding: 10px 12px; font-size: 13.5px; font-family: inherit; outline: none; transition: border-color 0.2s;
}
.ff input:focus, .ff select:focus { border-color: var(--acid); }
.fh { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); }

.btn {
  padding: 8px 20px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.18s; white-space: nowrap;
}
.btn:hover { border-color: var(--acid); color: var(--acid); }
.btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.btn.primary:hover { background: #fff; }
.btn.small { padding: 6px 14px; font-size: 11.5px; }
.btn.big { padding: 11px 30px; }
.btn:disabled { opacity: 0.6; cursor: not-allowed; }

/* 表格 */
.tbl { display: flex; flex-direction: column; }
.tbl-head, .tbl-row {
  display: grid;
  grid-template-columns: 2.2fr 0.8fr 1.2fr 1fr 0.9fr 0.8fr;
  gap: 12px; align-items: center;
  padding: 11px 12px;
}
.tbl-head {
  font-family: var(--font-mono); font-size: 9.5px; letter-spacing: 1px;
  color: var(--text-4); border-bottom: 1px solid var(--line-strong);
}
.tbl-row { border-bottom: 1px solid var(--line); font-size: 12.5px; color: var(--text-2); }
.tbl-row.off { opacity: 0.5; }
.td-name { color: var(--text); font-weight: 600; }
.td-amount { font-family: var(--font-mono); color: var(--acid); }
.td-issuer { font-size: 11.5px; color: var(--text-3); }
.td-count { font-family: var(--font-mono); font-size: 11.5px; }
.td-state { font-family: var(--font-mono); font-size: 10px; }
.td-state.on { color: var(--acid); }
.td-state.off { color: var(--text-4); }

/* 抽签卡片 */
.drop-list { display: flex; flex-direction: column; gap: 11px; }
.dcard {
  display: flex; align-items: center; gap: 14px; padding: 13px 15px;
  background: var(--ink-2); border: 1px solid var(--line);
}
.dcard.over { opacity: 0.55; }
.dcard img { width: 54px; height: 54px; object-fit: cover; flex-shrink: 0; background: var(--ink-3); }
.dc-info { flex: 1; min-width: 0; }
.dc-title { font-size: 13.5px; font-weight: 700; color: var(--text); }
.dc-meta { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-3); margin-top: 5px; }
.dc-time { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); margin-top: 4px; }
.dc-state { font-family: var(--font-mono); font-size: 10px; padding: 3px 10px; border: 1px solid; flex-shrink: 0; }
.dc-state.live { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.dc-state.wait { color: var(--electric); border-color: rgba(123,163,196,0.5); }
.dc-state.over { color: var(--text-4); border-color: var(--line); }

.empty { text-align: center; padding: 50px 20px; }
.empty p { color: var(--text-4); font-size: 13px; }
</style>