<template>
  <div class="auth-page">
    <div class="auth-brand">
      <div class="brand-grid"></div>
      <div class="brand-inner">
        <div class="brand-logo" @click="$router.push('/')">TIDE<sup>®</sup></div>
        <h1 class="brand-title">JOIN<br /><span class="accent">THE CULTURE.</span></h1>
        <p class="brand-desc">
          选择你偏好的风格，推荐算法会立即为你生成个性化首页<br />
          <span class="mono">偏好标签越准确 · 冷启动推荐越精准</span>
        </p>
        <div class="brand-marquee">
          <span>国潮 · 街头 · 机能 · 日系 · 复古 · 未来感 · 极简</span>
        </div>
      </div>
    </div>

    <div class="auth-form-wrap">
      <div class="auth-card">
        <div class="card-head">
          <span class="tag-acid">SIGN UP</span>
          <h2>创建账户</h2>
        </div>

        <el-form :model="form" size="large">
          <el-form-item>
            <el-input v-model="form.username" placeholder="用户名" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" type="password" placeholder="密码" show-password />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.confirm" type="password" placeholder="确认密码" show-password />
          </el-form-item>
          <el-form-item>
            <el-select
              v-model="form.styleTags"
              multiple
              placeholder="选择偏好的潮流风格（可多选）"
              style="width: 100%"
            >
              <el-option v-for="s in styles" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item>
          <button class="submit-btn" :disabled="loading" @click.prevent="submit">
            {{ loading ? '注册中…' : '注 册' }}
          </button>
        </el-form>

        <div class="auth-link">已有账号？<router-link to="/login">去登录 →</router-link></div>
        <div class="tip-note">风格偏好将作为内容推荐的重要依据，影响首页“为你推荐”结果</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { toast } from '../utils/toast'
import { register } from '../api'

const router = useRouter()
const loading = ref(false)
const styles = ['国潮', '街头', '机能', '日系', '复古', '未来感', '极简']
const form = reactive({ username: '', password: '', confirm: '', styleTags: [] })

async function submit() {
  if (!form.username || !form.password) {
    toast.warning('请填写用户名和密码')
    return
  }
  if (form.password !== form.confirm) {
    toast.warning('两次密码不一致')
    return
  }
  loading.value = true
  try {
    await register({
      username: form.username,
      password: form.password,
      styleTags: form.styleTags.join(',')
    })
    toast.success('注册成功，请登录')
    router.push('/login')
  } finally {
    loading.value = false
  }
}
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
.auth-brand {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  padding: 60px;
  background:
    radial-gradient(700px 380px at 85% 12%, rgba(177, 74, 255, 0.16), transparent 62%),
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
  font-size: clamp(44px, 5.6vw, 76px);
  line-height: 0.95;
  letter-spacing: -1.5px;
  margin: 30px 0 26px;
  color: var(--text);
}
.brand-title .accent {
  background: linear-gradient(96deg, var(--violet) 8%, var(--electric) 90%);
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

.auth-form-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
}
.auth-card {
  width: 100%;
  max-width: 400px;
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 38px 34px;
}
.card-head { margin-bottom: 26px; }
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
.auth-link a { color: var(--acid); text-decoration: none; font-weight: 600; }
.auth-link a:hover { text-decoration: underline; }
.tip-note {
  font-size: 11px;
  color: var(--text-4);
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
  line-height: 1.8;
  text-align: center;
}
</style>