<template>
  <div class="apply-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <span class="page-no">BECOME A MERCHANT</span>
        <h1 class="page-title">申请开店</h1>
        <p class="page-sub">通过审核后即可上架商品、管理订单、发券与办活动</p>
      </header>

      <!-- 已提交的申请 -->
      <div v-if="applies.length" class="apply-list">
        <div v-for="a in applies" :key="a.id" class="acard" :class="'st-' + a.status">
          <div class="ac-head">
            <span class="ac-name">{{ a.shopName }}</span>
            <span class="ac-badge" :class="statusClass(a.status)">{{ statusText(a.status) }}</span>
          </div>
          <div class="ac-meta">提交时间 {{ fmtTime(a.createdAt) }}</div>
          <div class="ac-reject" v-if="a.status === 2">
            拒绝理由：{{ a.rejectReason }}
          </div>
          <div class="ac-ok" v-if="a.status === 1">
            店铺已开通，<button class="link" @click="$router.push('/merchant')">进入商家中心 →</button>
          </div>
        </div>
      </div>

      <!-- 申请表单（有通过的申请就不显示） -->
      <div v-if="!hasApproved" class="form-card">
        <div class="fc-head">
          <h3>填写店铺信息</h3>
          <span class="fc-note">提交后由管理员审核</span>
        </div>

        <label class="field">
          <span class="fl">店铺名称 <em>*</em></span>
          <input v-model="form.shopName" maxlength="50" placeholder="例如：小李街头工作室" />
          <span class="fh">{{ form.shopName.length }}/50</span>
        </label>

        <label class="field">
          <span class="fl">店铺简介</span>
          <textarea v-model="form.shopDesc" rows="3" maxlength="200"
                    placeholder="介绍你的主营方向、风格定位"></textarea>
        </label>

        <div class="field-row">
          <label class="field">
            <span class="fl">联系电话 <em>*</em></span>
            <input v-model="form.contactPhone" maxlength="11" placeholder="11 位手机号" />
          </label>
          <label class="field">
            <span class="fl">所在城市</span>
            <input v-model="form.location" maxlength="50" placeholder="例如：广州" />
          </label>
        </div>

        <div class="notice">
          <span class="nt-icon">!</span>
          <div>
            <div class="nt-title">开店后你将获得</div>
            <div class="nt-list">
              · 上架自己的商品并管理库存<br />
              · 审核买家订单（接单后买家才能付款）<br />
              · 发布店铺专属优惠券<br />
              · 发起限量发售活动
            </div>
          </div>
        </div>

        <button class="submit-btn" :disabled="submitting" @click="submit">
          {{ submitting ? '提交中…' : '提交申请' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { applyShop, getMyApplies } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')

const applies = ref([])
const submitting = ref(false)
const form = reactive({ shopName: '', shopDesc: '', contactPhone: '', location: '' })

const hasApproved = computed(() => applies.value.some(a => a.status === 1))

function statusText(s) {
  return { 0: '审核中', 1: '已通过', 2: '已拒绝' }[s] || '未知'
}

function statusClass(s) {
  return { 0: 'wait', 1: 'ok', 2: 'no' }[s] || ''
}

function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

async function load() {
  if (!user.id) { router.push('/login'); return }
  try {
    const res = await getMyApplies(user.id)
    applies.value = res.data || []
  } catch (e) { applies.value = [] }
}

async function submit() {
  if (!form.shopName.trim() || form.shopName.trim().length < 2) {
    toast.warning('店铺名至少 2 个字')
    return
  }
  if (!/^1[3-9]\d{9}$/.test(form.contactPhone.trim())) {
    toast.warning('请填写正确的手机号')
    return
  }

  submitting.value = true
  try {
    const res = await applyShop({
      userId: user.id,
      shopName: form.shopName,
      shopDesc: form.shopDesc,
      contactPhone: form.contactPhone,
      location: form.location
    })
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '申请已提交')
      form.shopName = ''
      form.shopDesc = ''
      form.contactPhone = ''
      form.location = ''
      await load()
    } else {
      toast.warning(d.message || '提交失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.apply-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 760px; margin: 0 auto; padding: 40px 24px 80px; }

.page-head { padding-bottom: 20px; border-bottom: 1px solid var(--line); margin-bottom: 24px; }
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; letter-spacing: 1px; }

/* 已有申请 */
.apply-list { display: flex; flex-direction: column; gap: 12px; margin-bottom: 20px; }
.acard {
  background: var(--ink-3); border: 1px solid var(--line); padding: 16px 18px;
  border-left: 2px solid var(--line-strong);
}
.acard.st-0 { border-left-color: var(--electric); }
.acard.st-1 { border-left-color: var(--acid); }
.acard.st-2 { border-left-color: var(--hot); }
.ac-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.ac-name { font-size: 15px; font-weight: 700; color: var(--text); }
.ac-badge { font-family: var(--font-mono); font-size: 10px; padding: 2px 10px; border: 1px solid; }
.ac-badge.wait { color: var(--electric); border-color: rgba(123,163,196,0.5); }
.ac-badge.ok { color: var(--acid); border-color: rgba(217,164,65,0.5); }
.ac-badge.no { color: var(--hot); border-color: rgba(194,90,58,0.5); }
.ac-meta { font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); margin-top: 8px; }
.ac-reject {
  font-size: 12px; color: var(--hot); margin-top: 10px; padding: 9px 12px;
  background: rgba(194,90,58,0.08); border: 1px solid rgba(194,90,58,0.3);
}
.ac-ok { font-size: 12.5px; color: var(--text-2); margin-top: 10px; }
.link { background: none; border: none; color: var(--acid); cursor: pointer; font-family: inherit; font-size: 12.5px; text-decoration: underline; text-underline-offset: 3px; }

/* 表单 */
.form-card { background: var(--ink-3); border: 1px solid var(--line); padding: 22px 24px; }
.fc-head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 20px; }
.fc-head h3 { font-size: 15px; font-weight: 700; color: var(--text); margin: 0; }
.fc-note { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }

.field { display: block; margin-bottom: 16px; position: relative; }
.field-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
@media (max-width: 600px) { .field-row { grid-template-columns: 1fr; } }
.fl { display: block; font-family: var(--font-mono); font-size: 10.5px; letter-spacing: 1px; color: var(--text-3); margin-bottom: 8px; }
.fl em { color: var(--hot); font-style: normal; }
.field input, .field textarea {
  width: 100%; background: var(--ink-4); border: 1px solid var(--line-strong);
  color: var(--text); padding: 11px 13px; font-size: 14px; outline: none;
  font-family: inherit; box-sizing: border-box; resize: vertical; transition: border-color 0.2s;
}
.field input:focus, .field textarea:focus { border-color: var(--acid); }
.fh { display: block; text-align: right; margin-top: 6px; font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }

.notice {
  display: flex; gap: 13px; padding: 15px 17px;
  background: rgba(217,164,65,0.07); border: 1px solid rgba(217,164,65,0.28);
  margin-bottom: 20px;
}
.nt-icon {
  width: 20px; height: 20px; flex-shrink: 0; display: flex; align-items: center;
  justify-content: center; background: var(--acid); color: var(--ink);
  font-size: 12px; font-weight: 800;
}
.nt-title { font-size: 13px; font-weight: 700; color: var(--acid); margin-bottom: 8px; }
.nt-list { font-size: 12px; color: var(--text-3); line-height: 2; }

.submit-btn {
  width: 100%; padding: 13px; background: var(--acid); border: none; color: var(--ink);
  font-size: 14px; font-weight: 800; letter-spacing: 1px; cursor: pointer;
  font-family: inherit; transition: all 0.2s;
}
.submit-btn:hover:not(:disabled) { background: #fff; box-shadow: 0 0 0 1px var(--acid), 0 8px 24px var(--acid-glow); }
.submit-btn:disabled { opacity: 0.6; cursor: not-allowed; }
</style>