<template>
  <div class="audit-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <div>
          <span class="page-no">SHOP APPLICATIONS</span>
          <h1 class="page-title">开店审批</h1>
          <p class="page-sub">审核用户的开店申请，通过后自动建店并升级为商家</p>
        </div>
        <div class="head-stats">
          <span class="hs-item"><em>{{ countBy(0) }}</em> 待审核</span>
          <span class="hs-item"><em>{{ countBy(1) }}</em> 已通过</span>
          <span class="hs-item"><em>{{ countBy(2) }}</em> 已拒绝</span>
        </div>
      </header>

      <!-- 筛选 -->
      <div class="filter-row">
        <button v-for="f in filters" :key="String(f.value)" class="fchip"
                :class="{ on: filter === f.value }" @click="setFilter(f.value)">
          {{ f.label }}
        </button>
        <button class="fchip refresh" @click="load">刷新</button>
      </div>

      <!-- 申请列表 -->
      <div class="apply-list" v-if="list.length">
        <div v-for="a in list" :key="a.id" class="acard" :class="'st-' + a.status">
          <div class="ac-top">
            <div class="ac-title">
              <span class="ac-shop">{{ a.shopName }}</span>
              <span class="ac-badge" :class="badgeClass(a.status)">{{ statusText(a.status) }}</span>
            </div>
            <span class="ac-time">{{ fmtTime(a.createdAt) }}</span>
          </div>

          <div class="ac-body">
            <div class="ac-col">
              <div class="cl-label">申请人</div>
              <div class="cl-value">{{ a.applicant }}</div>
            </div>
            <div class="ac-col">
              <div class="cl-label">联系电话</div>
              <div class="cl-value mono">{{ a.contactPhone }}</div>
            </div>
            <div class="ac-col">
              <div class="cl-label">所在城市</div>
              <div class="cl-value">{{ a.location || '—' }}</div>
            </div>
          </div>

          <div class="ac-desc" v-if="a.shopDesc">
            <span class="cd-label">店铺简介</span>{{ a.shopDesc }}
          </div>

          <div class="ac-reject" v-if="a.status === 2">拒绝理由：{{ a.rejectReason }}</div>
          <div class="ac-passed" v-if="a.status === 1">已开通店铺 ID：{{ a.shopId }}</div>

          <div class="ac-actions" v-if="a.status === 0">
            <button class="btn danger" @click="doAudit(a, false)">拒绝</button>
            <button class="btn primary" @click="doAudit(a, true)">通过并开店</button>
          </div>
        </div>
      </div>

      <div class="empty" v-else>
        <div class="empty-ico">◈</div>
        <p>{{ loading ? '加载中…' : '暂无申请' }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import NavBar from '../../components/NavBar.vue'
import { toast } from '../../utils/toast'
import { getApplyList, auditApply } from '../../api'

const list = ref([])
const allList = ref([])
const filter = ref(0)
const loading = ref(true)

const filters = [
  { label: '待审核', value: 0 },
  { label: '已通过', value: 1 },
  { label: '已拒绝', value: 2 },
  { label: '全部', value: null }
]

function countBy(s) {
  return allList.value.filter(a => a.status === s).length
}

function statusText(s) {
  return { 0: '待审核', 1: '已通过', 2: '已拒绝' }[s] || '未知'
}

function badgeClass(s) {
  return { 0: 'wait', 1: 'ok', 2: 'no' }[s] || ''
}

function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

async function load() {
  loading.value = true
  try {
    // 全量拉一次用于统计，再按筛选拉列表
    const all = await getApplyList(null)
    allList.value = all.data || []
    list.value = filter.value === null
      ? allList.value
      : allList.value.filter(a => a.status === filter.value)
  } catch (e) {
    allList.value = []
    list.value = []
  } finally {
    loading.value = false
  }
}

function setFilter(v) {
  filter.value = v
  load()
}

async function doAudit(a, pass) {
  let reason = ''
  if (!pass) {
    reason = window.prompt('请填写拒绝理由', '店铺信息不完整，请补充后重新提交')
    if (reason === null) return
  }

  const tip = pass
    ? `确认通过「${a.shopName}」的开店申请？通过后将自动创建店铺并把该用户升级为商家`
    : `确认拒绝「${a.shopName}」的申请？`
  if (!window.confirm(tip)) return

  try {
    const res = await auditApply(a.id, pass, reason)
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '操作成功')
      await load()
    } else {
      toast.warning(d.message || '操作失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.audit-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 960px; margin: 0 auto; padding: 36px 24px 80px; }

.page-head {
  display: flex; align-items: flex-end; justify-content: space-between;
  gap: 20px; padding-bottom: 20px; border-bottom: 1px solid var(--line);
  margin-bottom: 20px; flex-wrap: wrap;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 36px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; }
.head-stats { display: flex; gap: 22px; }
.hs-item { font-size: 11.5px; color: var(--text-3); }
.hs-item em { font-style: normal; font-family: var(--font-display); font-size: 20px; color: var(--acid); margin-right: 5px; }

.filter-row { display: flex; gap: 8px; margin-bottom: 18px; flex-wrap: wrap; }
.fchip {
  padding: 7px 17px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-3); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.18s;
}
.fchip:hover { border-color: var(--acid); color: var(--acid); }
.fchip.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.fchip.refresh { margin-left: auto; }

.apply-list { display: flex; flex-direction: column; gap: 13px; }
.acard {
  background: var(--ink-3); border: 1px solid var(--line);
  border-left: 2px solid var(--line-strong); padding: 16px 18px;
}
.acard.st-0 { border-left-color: var(--hot); }
.acard.st-1 { border-left-color: var(--acid); }
.acard.st-2 { border-left-color: var(--line-strong); }

.ac-top { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 14px; }
.ac-title { display: flex; align-items: center; gap: 11px; flex-wrap: wrap; }
.ac-shop { font-size: 15.5px; font-weight: 700; color: var(--text); }
.ac-badge { font-family: var(--font-mono); font-size: 9.5px; padding: 2px 9px; border: 1px solid; }
.ac-badge.wait { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.ac-badge.ok { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.ac-badge.no { color: var(--text-4); border-color: var(--line); }
.ac-time { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); }

.ac-body { display: flex; gap: 34px; flex-wrap: wrap; }
.ac-col { display: flex; flex-direction: column; gap: 6px; }
.cl-label { font-family: var(--font-mono); font-size: 9.5px; letter-spacing: 1px; color: var(--text-4); }
.cl-value { font-size: 13px; color: var(--text-2); }
.cl-value.mono { font-family: var(--font-mono); }

.ac-desc {
  font-size: 12.5px; color: var(--text-3); line-height: 1.7; margin-top: 14px;
  padding-top: 12px; border-top: 1px solid var(--line);
}
.cd-label { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); margin-right: 9px; }

.ac-reject {
  font-size: 12px; color: var(--hot); margin-top: 12px; padding: 9px 12px;
  background: rgba(194,90,58,0.08); border: 1px solid rgba(194,90,58,0.3);
}
.ac-passed { font-family: var(--font-mono); font-size: 11px; color: var(--acid); margin-top: 12px; }

.ac-actions {
  display: flex; justify-content: flex-end; gap: 10px; margin-top: 15px;
  padding-top: 13px; border-top: 1px solid var(--line);
}
.btn {
  padding: 9px 22px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.18s;
}
.btn:hover { border-color: var(--acid); color: var(--acid); }
.btn.primary { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }
.btn.primary:hover { background: #fff; }
.btn.danger { border-color: rgba(194,90,58,0.5); color: var(--hot); }
.btn.danger:hover { background: rgba(194,90,58,0.14); border-color: var(--hot); }

.empty { text-align: center; padding: 80px 20px; }
.empty-ico { font-size: 42px; color: var(--acid); opacity: 0.45; margin-bottom: 13px; }
.empty p { color: var(--text-4); font-size: 13.5px; }
</style>