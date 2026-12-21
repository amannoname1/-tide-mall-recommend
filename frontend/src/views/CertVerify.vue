<template>
  <div class="cert-page">
    <NavBar />

    <div class="container">
      <header class="page-head">
        <span class="page-no">AUTHENTICATE</span>
        <h1 class="page-title">正品鉴定验证</h1>
        <p class="page-sub">输入鉴定码，核验商品真伪与鉴定记录</p>
      </header>

      <!-- 查询区 -->
      <div class="search-box">
        <input
          v-model="certNo"
          class="search-input"
          placeholder="输入鉴定码，如 TIDE-XXXX-XXXX"
          @keyup.enter="doVerify"
        />
        <button class="btn-acid" :disabled="verifying" @click="doVerify">
          {{ verifying ? '核验中…' : '立即验证' }}
        </button>
      </div>

      <!-- 示例码提示 -->
      <div class="sample-hint" v-if="sample && !result">
        不知道填什么？试试示例：
        <span class="sample-code" @click="certNo = sample; doVerify()">{{ sample }}</span>
      </div>

      <!-- 验证结果 -->
      <transition name="rise">
        <div v-if="result" class="result" :class="{ invalid: !result.found || !result.signatureValid }">
          <!-- 结果头部 -->
          <div class="result-head">
            <div class="result-icon">{{ result.found && result.signatureValid ? '✓' : '!' }}</div>
            <div class="result-main">
              <div class="result-title">
                {{ !result.found ? '未查询到该鉴定码'
                   : result.signatureValid ? '正品验证通过' : '证书校验异常' }}
              </div>
              <div class="result-sub">
                {{ !result.found ? '请核对鉴定码是否正确'
                   : result.signatureValid ? '该商品已通过 TIDE 平台鉴定，来源可追溯'
                   : '证书内容与签名不符，可能已被篡改，请谨慎交易' }}
              </div>
            </div>
          </div>

          <!-- 证书详情 -->
          <div v-if="result.found && result.cert" class="cert-detail">
            <div class="cert-item">
              <span class="ci-label">鉴定码</span>
              <span class="ci-value mono highlight">{{ result.cert.certNo }}</span>
            </div>
            <div class="cert-item" v-if="result.product">
              <span class="ci-label">商品名称</span>
              <span class="ci-value">{{ result.product.name }}</span>
            </div>
            <div class="cert-item" v-if="result.product">
              <span class="ci-label">风格 / 品类</span>
              <span class="ci-value">{{ result.product.styleTag }} · {{ result.product.category }}</span>
            </div>
            <div class="cert-item">
              <span class="ci-label">鉴定结论</span>
              <span class="ci-value" :class="{ ok: result.cert.result === 1 }">
                {{ result.cert.result === 1 ? '正品' : '存疑' }}
              </span>
            </div>
            <div class="cert-item">
              <span class="ci-label">鉴定师</span>
              <span class="ci-value">{{ result.cert.inspector }}</span>
            </div>
            <div class="cert-item">
              <span class="ci-label">批次号</span>
              <span class="ci-value mono">{{ result.cert.batchNo }}</span>
            </div>
            <div class="cert-item wide">
              <span class="ci-label">材质检测</span>
              <span class="ci-value">{{ result.cert.material }}</span>
            </div>
            <div class="cert-item wide">
              <span class="ci-label">鉴定时间</span>
              <span class="ci-value mono">{{ result.cert.verifiedAt }}</span>
            </div>
          </div>

          <!-- 签名校验 -->
          <div v-if="result.found" class="sign-block" :class="{ bad: !result.signatureValid }">
            <div class="sign-head">
              <span class="sign-dot" :class="{ bad: !result.signatureValid }"></span>
              <span class="sign-title">
                内容签名校验{{ result.signatureValid ? '通过' : '失败' }}
              </span>
            </div>
            <code class="sign-code">{{ result.cert.signHash }}</code>
            <p class="sign-note">
              证书关键字段经 SHA-256 签名，任何篡改都会导致校验失败。
            </p>
          </div>
        </div>
      </transition>

      <!-- 说明 -->
      <div class="explain">
        <h3>关于 TIDE 鉴定</h3>
        <div class="explain-grid">
          <div class="ex-item">
            <div class="ex-no">01</div>
            <div class="ex-title">平台验货</div>
            <p>每件商品入库前由鉴定师核验材质、工艺与品牌标识。</p>
          </div>
          <div class="ex-item">
            <div class="ex-no">02</div>
            <div class="ex-title">唯一鉴定码</div>
            <p>每张证书对应唯一编号，随机生成、不可猜测、不可复制。</p>
          </div>
          <div class="ex-item">
            <div class="ex-no">03</div>
            <div class="ex-title">防篡改签名</div>
            <p>证书内容经哈希签名保护，改写任何字段都会被检测出来。</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { verifyCert, getCertList } from '../api'

const route = useRoute()
const certNo = ref('')
const result = ref(null)
const verifying = ref(false)
const sample = ref('')

async function doVerify() {
  const code = certNo.value.trim()
  if (!code) {
    toast.warning('请输入鉴定码')
    return
  }
  verifying.value = true
  try {
    const res = await verifyCert(code)
    result.value = res.data
    if (!res.data.found) toast.warning('未查询到该鉴定码')
  } finally {
    verifying.value = false
  }
}

/**
 * 取一个真实鉴定码作为示例，方便演示。
 * 也从路由参数 ?code= 直接带入（便于分享链接直达）。
 */
onMounted(async () => {
  if (route.query.code) {
    certNo.value = String(route.query.code)
    doVerify()
    return
  }
  try {
    const list = await getCertList(1)
    if (list.data && list.data.length) {
      sample.value = list.data[0].certNo
    }
  } catch (e) {
    // 示例码获取失败不影响主流程
  }
})
</script>

<style scoped>
.cert-page {
  min-height: 100vh;
  background: var(--ink);
}
.container {
  max-width: 860px;
  margin: 0 auto;
  padding: 44px 24px 80px;
}
.page-head {
  padding-bottom: 22px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 30px;
}
.page-no {
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 2.5px;
  color: var(--acid);
}
.page-title {
  font-family: var(--font-display);
  font-size: clamp(28px, 4.5vw, 42px);
  margin: 10px 0 0;
  letter-spacing: -0.8px;
  text-transform: uppercase;
  color: var(--text);
}
.page-sub {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--text-3);
  margin: 10px 0 0;
  letter-spacing: 1.5px;
}

/* 查询框 */
.search-box {
  display: flex;
  gap: 12px;
  margin-bottom: 14px;
}
.search-input {
  flex: 1;
  background: var(--ink-3);
  border: 1px solid var(--line-strong);
  color: var(--text);
  padding: 15px 18px;
  font-size: 15px;
  font-family: var(--font-mono);
  letter-spacing: 1.5px;
  outline: none;
  transition: border-color 0.2s;
}
.search-input:focus { border-color: var(--acid); }
.search-input::placeholder { color: var(--text-3); letter-spacing: 0.5px; }

.sample-hint {
  font-size: 12px;
  color: var(--text-3);
  margin-bottom: 26px;
}
.sample-code {
  font-family: var(--font-mono);
  color: var(--acid);
  cursor: pointer;
  text-decoration: underline;
  text-underline-offset: 3px;
}
.sample-code:hover { color: #fff; }

/* 结果卡片 */
.result {
  border: 1px solid rgba(217, 164, 65, 0.35);
  background: rgba(217, 164, 65, 0.04);
  margin-bottom: 34px;
}
.result.invalid {
  border-color: rgba(255, 45, 111, 0.45);
  background: rgba(255, 45, 111, 0.05);
}
.result-head {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px 22px;
  border-bottom: 1px solid var(--line);
}
.result-icon {
  width: 46px; height: 46px;
  display: flex; align-items: center; justify-content: center;
  font-size: 22px;
  font-weight: 900;
  background: var(--acid);
  color: var(--ink);
  flex-shrink: 0;
}
.result.invalid .result-icon {
  background: var(--hot);
  color: #fff;
}
.result-title {
  font-family: var(--font-display);
  font-size: 18px;
  letter-spacing: 0.5px;
  color: var(--text);
}
.result-sub {
  font-size: 12.5px;
  color: var(--text-3);
  margin-top: 5px;
  line-height: 1.6;
}
.cert-detail {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px 24px;
  padding: 22px;
}
@media (max-width: 620px) {
  .cert-detail { grid-template-columns: 1fr; }
}
.cert-item { display: flex; flex-direction: column; gap: 5px; }
.cert-item.wide { grid-column: 1 / -1; }
.ci-label {
  font-family: var(--font-mono);
  font-size: 9.5px;
  letter-spacing: 1.2px;
  color: var(--text-3);
  text-transform: uppercase;
}
.ci-value {
  font-size: 13.5px;
  color: var(--text);
  font-weight: 600;
  line-height: 1.6;
}
.ci-value.mono { font-family: var(--font-mono); letter-spacing: 0.5px; }
.ci-value.highlight { color: var(--acid); font-size: 15px; }
.ci-value.ok { color: var(--acid); }

.sign-block {
  margin: 0 22px 22px;
  padding: 15px 16px;
  background: var(--ink-4);
  border-left: 2px solid var(--acid);
}
.sign-block.bad { border-left-color: var(--hot); }
.sign-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 9px;
}
.sign-dot {
  width: 7px; height: 7px;
  background: var(--acid);
  box-shadow: 0 0 8px var(--acid-glow);
}
.sign-dot.bad { background: var(--hot); box-shadow: 0 0 8px rgba(255,45,111,0.4); }
.sign-title {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--text-2);
}
.sign-code {
  display: block;
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-3);
  word-break: break-all;
  line-height: 1.6;
}
.sign-note {
  margin: 9px 0 0;
  font-size: 11px;
  color: var(--text-4);
  line-height: 1.7;
}

/* 说明 */
.explain h3 {
  font-family: var(--font-display);
  font-size: 17px;
  letter-spacing: 0.5px;
  text-transform: uppercase;
  color: var(--text);
  margin: 0 0 18px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line);
}
.explain-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}
@media (max-width: 720px) {
  .explain-grid { grid-template-columns: 1fr; }
}
.ex-item {
  padding: 18px;
  background: var(--ink-3);
  border: 1px solid var(--line);
}
.ex-no {
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--acid);
  letter-spacing: 1.5px;
  margin-bottom: 9px;
}
.ex-title {
  font-size: 14px;
  font-weight: 700;
  color: var(--text);
  margin-bottom: 7px;
}
.ex-item p {
  font-size: 12px;
  color: var(--text-3);
  line-height: 1.75;
  margin: 0;
}
.rise-enter-active { transition: all 0.3s cubic-bezier(0.2, 0.8, 0.2, 1); }
.rise-enter-from { opacity: 0; transform: translateY(14px); }
</style>