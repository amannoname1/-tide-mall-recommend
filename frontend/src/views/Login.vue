<template>
  <div class="auth-page">
    <!-- 左侧：品牌叙事区（潮牌必须先把"态度"立住） -->
    <div class="auth-brand">
      <div class="brand-grid"></div>
      <div class="brand-inner">
        <div class="brand-logo" @click="$router.push('/')">TIDE<sup>®</sup></div>
        <h1 class="brand-title">WEAR<br /><span class="accent">THE CULTURE.</span></h1>
        <p class="brand-desc">
          基于 SpringCloud 微服务的潮牌电商个性化推荐系统<br />
          <span class="mono">ItemCF 协同过滤 · 内容推荐 · 时间衰变热度 · AI 穿搭助手</span>
        </p>
        <div class="brand-marquee">
          <span>国潮 · 街头 · 机能 · 日系 · 复古 · 未来感 · 极简</span>
        </div>
      </div>
    </div>

    <!-- 右侧：登录表单 -->
    <div class="auth-form-wrap">
      <div class="auth-card">
        <div class="card-head">
          <span class="tag-acid">LOGIN</span>
          <h2>登录账户</h2>
        </div>

        <!-- 登录方式切换 -->
        <div class="mode-tabs">
          <button
            class="mode-tab"
            :class="{ on: mode === 'password' }"
            @click="switchMode('password')"
          >
            密码登录
          </button>
          <button
            class="mode-tab"
            :class="{ on: mode === 'sms' }"
            @click="switchMode('sms')"
          >
            验证码登录
          </button>
        </div>

        <!-- ===== 密码登录 ===== -->
        <el-form v-if="mode === 'password'" :model="form" size="large" @keyup.enter="submit">
          <el-form-item>
            <el-input v-model="form.username" placeholder="用户名" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" type="password" placeholder="密码" show-password />
          </el-form-item>
          <button class="submit-btn" :disabled="loading" @click.prevent="submit">
            {{ loading ? '登录中…' : '登 录' }}
          </button>
        </el-form>

        <!-- ===== 验证码登录 ===== -->
        <div v-else class="sms-form">
          <el-input
            v-model="smsForm.phone"
            size="large"
            maxlength="11"
            placeholder="请输入手机号"
            class="sms-phone"
          />
          <div class="sms-code-row">
            <el-input
              v-model="smsForm.code"
              size="large"
              maxlength="6"
              placeholder="6 位验证码"
              @keyup.enter="submitSms"
            />
            <button
              class="code-btn"
              :disabled="countdown > 0 || sending"
              @click="sendCode"
            >
              {{ sending ? '发送中…' : countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
            </button>
          </div>

          <!-- 本地模拟模式下展示验证码，方便演示 -->
          <div v-if="devCode" class="dev-code">
            <span class="dev-label">演示模式 · 未接真实短信</span>
            <span class="dev-value">{{ devCode }}</span>
            <span class="dev-hint">验证码同时已打印到后端日志</span>
          </div>

          <button class="submit-btn" :disabled="smsLoading" @click.prevent="submitSms">
            {{ smsLoading ? '登录中…' : '登 录' }}
          </button>
        </div>

        <div class="auth-link">还没有账号？<router-link to="/register">立即注册 →</router-link></div>

        <div class="demo-tip">
          <div class="tip-title">测试账号</div>
          <template v-if="mode === 'password'">
            <div class="tip-row" @click="quick('admin', '123456')">
              <span class="mono">admin</span><span class="tip-tag">管理员</span>
            </div>
            <div class="tip-row" @click="quick('zhang', '123456')">
              <span class="mono">zhang</span><span class="tip-tag">普通用户</span>
            </div>
            <div class="tip-note">点击即可自动填充 · 密码均为 123456</div>
          </template>
          <template v-else>
            <div class="tip-row" @click="quickPhone('13800000001')">
              <span class="mono">13800000001</span><span class="tip-tag">管理员</span>
            </div>
            <div class="tip-row" @click="quickPhone('13800000002')">
              <span class="mono">13800000002</span><span class="tip-tag">普通用户</span>
            </div>
            <div class="tip-note">点击填充手机号 · 再点「获取验证码」</div>
          </template>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onUnmounted, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toast } from '../utils/toast'
import { login, sendSmsCode, smsLogin } from '../api'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

// ---- 登录方式 ----
const mode = ref('password')
function switchMode(m) {
  mode.value = m
  devCode.value = ''
}

// ---- 短信验证码登录 ----
const smsForm = reactive({ phone: '', code: '' })
const smsLoading = ref(false)
const sending = ref(false)
const countdown = ref(0)
const devCode = ref('')
let timer = null

function quick(u, p) {
  form.username = u
  form.password = p
}

function quickPhone(p) {
  smsForm.phone = p
}

/**
 * 发送验证码。
 * 后端在未配置真实短信通道时会返回 devCode，这里展示出来方便演示。
 */
async function sendCode() {
  const phone = (smsForm.phone || '').trim()
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    toast.warning('请输入正确的手机号')
    return
  }
  sending.value = true
  try {
    const res = await sendSmsCode(phone)
    const d = res.data || {}
    toast.success(d.message || '验证码已发送')
    if (d.devCode) {
      devCode.value = d.devCode
    }
    startCountdown(60)
  } catch (e) {
    // 具体错误信息已由 axios 拦截器提示（如"发送过于频繁"）
  } finally {
    sending.value = false
  }
}

function startCountdown(sec) {
  countdown.value = sec
  if (timer) clearInterval(timer)
  timer = setInterval(() => {
    countdown.value--
    if (countdown.value <= 0) {
      clearInterval(timer)
      timer = null
    }
  }, 1000)
}

async function submitSms() {
  const phone = (smsForm.phone || '').trim()
  const code = (smsForm.code || '').trim()
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    toast.warning('请输入正确的手机号')
    return
  }
  if (!/^\d{6}$/.test(code)) {
    toast.warning('请输入 6 位数字验证码')
    return
  }
  smsLoading.value = true
  try {
    const res = await smsLogin(phone, code)
    localStorage.setItem('token', res.data.token)
    localStorage.setItem('user', JSON.stringify(res.data.user))
    toast.success('登录成功，欢迎回来！')
    router.push(route.query.redirect || '/')
  } finally {
    smsLoading.value = false
  }
}

async function submit() {
  if (!form.username || !form.password) {
    toast.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const res = await login(form)
    localStorage.setItem('token', res.data.token)
    localStorage.setItem('user', JSON.stringify(res.data.user))
    toast.success('登录成功，欢迎回来！')
    router.push(route.query.redirect || '/')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  // 支持 /login?mode=sms 直接进入验证码登录，便于分享与演示
  if (route.query.mode === 'sms') {
    mode.value = 'sms'
  }
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  background: var(--ink);
}
@media (max-width: 900px) {
  .auth-page { grid-template-columns: 1fr; }
  .auth-brand { display: none; }
}

/* ---- 左侧品牌区 ---- */
.auth-brand {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  padding: 60px;
  background:
    radial-gradient(700px 380px at 85% 12%, rgba(217, 164, 65, 0.14), transparent 62%),
    radial-gradient(560px 340px at -5% 95%, rgba(0, 229, 255, 0.1), transparent 60%),
    var(--ink-2);
  border-right: 1px solid var(--line);
}
.brand-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.03) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.03) 1px, transparent 1px);
  background-size: 54px 54px;
  mask-image: radial-gradient(circle at 40% 45%, #000 20%, transparent 76%);
}
.brand-inner { position: relative; max-width: 620px; }
.brand-logo {
  font-family: var(--font-display);
  font-size: 34px;
  color: var(--acid);
  cursor: pointer;
  letter-spacing: 1px;
  filter: drop-shadow(0 0 20px var(--acid-glow));
}
.brand-logo sup { font-size: 12px; }
.brand-title {
  font-family: var(--font-display);
  font-size: clamp(46px, 6vw, 82px);
  line-height: 0.95;
  letter-spacing: -1.5px;
  margin: 30px 0 26px;
  color: var(--text);
}
.brand-title .accent {
  background: linear-gradient(96deg, var(--acid) 10%, #e8c87a 55%, #b8763c 95%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.brand-desc {
  color: var(--text-2);
  font-size: 13.5px;
  line-height: 2;
}
.brand-desc .mono {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  letter-spacing: 0.5px;
}
.brand-marquee {
  margin-top: 38px;
  padding-top: 20px;
  border-top: 1px solid var(--line);
  font-family: var(--font-mono);
  font-size: 11px;
  letter-spacing: 3px;
  color: var(--acid);
}

/* ---- 右侧表单区 ---- */
.auth-form-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
}
.auth-card {
  width: 100%;
  max-width: 380px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 38px 34px;
}
.card-head { margin-bottom: 20px; }

/* 登录方式切换：两个等宽 tab */
.mode-tabs {
  display: flex;
  gap: 0;
  margin-bottom: 22px;
  border-bottom: 1px solid var(--line);
}
.mode-tab {
  flex: 1;
  position: relative;
  padding: 11px 0;
  background: none;
  border: none;
  color: var(--text-3);
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
  transition: color 0.2s;
}
.mode-tab:hover { color: var(--text); }
.mode-tab.on { color: var(--acid); }
.mode-tab.on::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: var(--acid);
  box-shadow: 0 0 10px var(--acid-glow);
}

/* 验证码登录表单 */
.sms-form { display: flex; flex-direction: column; gap: 13px; }
.sms-code-row {
  display: flex;
  gap: 10px;
}
.sms-code-row :deep(.el-input) { flex: 1; }
.code-btn {
  flex: 0 0 132px;
  background: transparent;
  border: 1px solid var(--acid);
  color: var(--acid);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
  white-space: nowrap;
}
.code-btn:hover:not(:disabled) {
  background: var(--acid);
  color: var(--ink);
}
.code-btn:disabled {
  border-color: var(--line-strong);
  color: var(--text-4);
  cursor: not-allowed;
}

/* 本地模拟模式提示 */
.dev-code {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
  padding: 10px 13px;
  background: rgba(217, 164, 65, 0.08);
  border: 1px dashed rgba(217, 164, 65, 0.4);
}
.dev-label {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 0.8px;
  color: var(--text-3);
}
.dev-value {
  font-family: var(--font-mono);
  font-size: 17px;
  font-weight: 700;
  color: var(--acid);
  letter-spacing: 3px;
}
.dev-hint {
  font-size: 10.5px;
  color: var(--text-4);
  margin-left: auto;
}
.card-head h2 {
  font-family: var(--font-display);
  font-size: 26px;
  margin: 14px 0 0;
  letter-spacing: 0.5px;
  text-transform: uppercase;
  color: var(--text);
}
.submit-btn {
  width: 100%;
  padding: 14px;
  background: var(--acid);
  color: var(--ink);
  border: none;
  font-family: inherit;
  font-weight: 800;
  font-size: 14px;
  letter-spacing: 3px;
  cursor: pointer;
  transition: all 0.22s;
  margin-top: 6px;
}
.submit-btn:hover:not(:disabled) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--acid), 0 12px 34px var(--acid-glow);
}
.submit-btn:disabled { opacity: 0.5; cursor: not-allowed; }

.auth-link {
  text-align: center;
  margin-top: 20px;
  font-size: 13.5px;
  color: var(--text-3);
}
.auth-link a {
  color: var(--acid);
  text-decoration: none;
  font-weight: 600;
}
.auth-link a:hover { text-decoration: underline; }

.demo-tip {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}
.tip-title {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2px;
  color: var(--text-3);
  margin-bottom: 10px;
  text-transform: uppercase;
}
.tip-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 11px;
  border: 1px solid var(--line);
  margin-bottom: 7px;
  cursor: pointer;
  transition: all 0.18s;
}
.tip-row:hover { border-color: var(--acid); background: rgba(217, 164, 65, 0.06); }
.tip-row .mono {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--text-2);
}
.tip-tag {
  font-size: 10.5px;
  color: var(--acid);
  border: 1px solid rgba(217, 164, 65, 0.4);
  padding: 1px 7px;
}
.tip-note {
  font-size: 11px;
  color: var(--text-4);
  margin-top: 9px;
  text-align: center;
}
</style>