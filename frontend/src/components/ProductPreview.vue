<template>
  <transition name="preview">
    <div v-if="visible" class="preview-mask" @click.self="close">
      <div class="preview-card">
        <button class="close-btn" @click="close">CLOSE ✕</button>

        <!-- 左侧：商品大图 -->
        <div class="preview-media">
          <div class="media-no">{{ no }}</div>
          <el-image :src="product.image || fallback" fit="cover" class="media-img">
            <template #error>
              <div class="media-error">{{ product.styleTag }}</div>
            </template>
          </el-image>
          <span v-if="product.isHot === 1" class="hot-tag">HOT</span>
        </div>

        <!-- 右侧：超排印信息 -->
        <div class="preview-info">
          <div class="info-meta">
            <span>{{ no }} — PRODUCT</span>
            <span>{{ product.styleTag }} / 2026</span>
          </div>

          <h2 class="info-title">
            <span v-for="(line, i) in titleLines" :key="i" class="title-line">{{ line }}</span>
          </h2>

          <div class="info-desc" v-if="product.subtitle">{{ product.subtitle }}</div>

          <div class="info-specs">
            <div class="spec"><span class="spec-k">STYLE/风格</span><span class="spec-v">{{ product.styleTag }}</span></div>
            <div class="spec"><span class="spec-k">BRAND/品牌</span><span class="spec-v">{{ product.brandName || 'TIDE' }}</span></div>
            <div class="spec"><span class="spec-k">SALES/销量</span><span class="spec-v">{{ product.sales }} 件</span></div>
            <div class="spec" v-if="product.originalPrice">
              <span class="spec-k">PRICE/原价</span>
              <span class="spec-v original">¥{{ product.originalPrice }}</span>
            </div>
          </div>

          <div class="price-block">
            <span class="price-label">PRICE/售价</span>
            <span class="price-value"><em>¥</em>{{ product.price }}</span>
          </div>

          <button class="detail-btn" @click="goDetail">
            VIEW FULL DETAILS / 查看完整详情 <span class="arrow">→</span>
          </button>
        </div>
      </div>
    </div>
  </transition>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  product: { type: Object, required: true },
  no: { type: String, default: '01' }
})
const visible = ref(false)
const router = useRouter()

const fallback = 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="600" height="600"><rect width="100%25" height="100%25" fill="%23f0f0f0"/><text x="50%25" y="50%25" font-size="40" fill="%23999" text-anchor="middle" dominant-baseline="middle">TIDE</text></svg>'

const titleLines = computed(() => {
  const name = props.product.name || 'TIDE'
  if (name.length <= 4) return [name]
  const mid = Math.ceil(name.length / 2)
  return [name.slice(0, mid), name.slice(mid)]
})

function open() {
  visible.value = true
}
function close() {
  visible.value = false
}
function goDetail() {
  close()
  router.push('/product/' + props.product.id)
}

// ESC 关闭
watch(visible, (v) => {
  if (v) document.addEventListener('keydown', onKey)
  else document.removeEventListener('keydown', onKey)
})
function onKey(e) {
  if (e.key === 'Escape') close()
}

defineExpose({ open, close })
</script>

<style scoped>
.preview-mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: rgba(7, 7, 10, 0.86);
  backdrop-filter: blur(18px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 30px;
}
.preview-card {
  position: relative;
  width: 1080px;
  max-width: 96vw;
  max-height: 92vh;
  background: #f7f7f8;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  overflow: hidden;
  border-radius: 2px;
  box-shadow: 0 60px 140px rgba(0, 0, 0, 0.65);
}
@media (max-width: 800px) {
  .preview-card { grid-template-columns: 1fr; overflow-y: auto; }
  .preview-media { max-height: 46vh; }
}

/* 关闭 */
.close-btn {
  position: absolute;
  top: 16px;
  right: 18px;
  z-index: 5;
  background: #0f0c0a;
  border: none;
  color: #fff;
  font-size: 11px;
  letter-spacing: 2px;
  padding: 8px 14px;
  cursor: pointer;
  transition: all 0.2s;
  font-family: inherit;
}
.close-btn:hover {
  background: var(--hot);
}

/* 左侧大图 */
.preview-media {
  position: relative;
  background: #e8e8ec;
  min-height: 420px;
}
.media-img,
.media-img :deep(.el-image),
.media-img :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
}
.media-img :deep(.el-image__inner) {
  object-fit: cover;
}
.media-error {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-3);
  letter-spacing: 6px;
  font-size: 18px;
}
.media-no {
  position: absolute;
  top: 16px;
  left: 16px;
  z-index: 3;
  background: #0f0c0a;
  color: #fff;
  font-size: 11px;
  font-family: 'SF Mono', Consolas, monospace;
  letter-spacing: 2px;
  padding: 5px 10px;
}
.hot-tag {
  position: absolute;
  top: 16px;
  right: 16px;
  z-index: 3;
  background: linear-gradient(120deg, var(--hot), var(--acid));
  color: #fff;
  font-size: 11px;
  letter-spacing: 2px;
  padding: 5px 12px;
}

/* 右侧信息 */
.preview-info {
  padding: 46px 42px 40px;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
}
.info-meta {
  display: flex;
  justify-content: space-between;
  font-size: 10px;
  letter-spacing: 3px;
  color: var(--text-3);
  font-family: 'SF Mono', Consolas, monospace;
}
.info-title {
  margin: 26px 0 0;
  font-weight: 900;
  line-height: 1.02;
  letter-spacing: -1px;
  color: #0f0c0a;
  font-size: clamp(34px, 4.6vw, 58px);
  font-family: 'Helvetica Neue', 'PingFang SC', sans-serif;
}
.title-line {
  display: block;
}
.info-desc {
  margin-top: 16px;
  color: var(--text-3);
  font-size: 14px;
  line-height: 1.7;
}
.info-specs {
  margin-top: 26px;
  border-top: 1px solid var(--line);
}
.spec {
  display: flex;
  justify-content: space-between;
  padding: 12px 2px;
  border-bottom: 1px solid var(--line);
  font-size: 13px;
}
.spec-k {
  color: var(--text-3);
  font-family: 'SF Mono', Consolas, monospace;
  font-size: 11px;
  letter-spacing: 1px;
  align-self: center;
}
.spec-v {
  color: var(--text);
  font-weight: 600;
}
.spec-v.original {
  color: var(--text-4);
  text-decoration: line-through;
  font-weight: 400;
}
.price-block {
  margin-top: 24px;
  display: flex;
  align-items: baseline;
  gap: 16px;
}
.price-label {
  font-size: 11px;
  letter-spacing: 2px;
  color: var(--text-3);
  font-family: 'SF Mono', Consolas, monospace;
}
.price-value {
  font-size: 40px;
  font-weight: 900;
  color: var(--hot);
  background: linear-gradient(100deg, var(--hot), var(--acid));
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.price-value em {
  font-style: normal;
  font-size: 22px;
}
.detail-btn {
  margin-top: auto;
  padding-top: 26px;
}
.detail-btn {
  background: #0f0c0a;
  border: none;
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 2px;
  padding: 17px 22px;
  cursor: pointer;
  transition: all 0.25s;
  font-family: inherit;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.detail-btn:hover {
  background: linear-gradient(120deg, var(--hot), var(--acid));
  transform: translateY(-2px);
  box-shadow: 0 14px 34px rgba(255, 77, 79, 0.35);
}
.arrow {
  transition: transform 0.25s;
}
.detail-btn:hover .arrow {
  transform: translateX(6px);
}

/* 动画 */
.preview-enter-active {
  transition: opacity 0.28s ease;
}
.preview-enter-active .preview-card {
  transition: transform 0.32s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.28s ease;
}
.preview-enter-from,
.preview-leave-to {
  opacity: 0;
}
.preview-enter-from .preview-card,
.preview-leave-to .preview-card {
  transform: scale(0.94) translateY(14px);
  opacity: 0;
}
.preview-leave-active {
  transition: opacity 0.2s ease;
}
.preview-leave-active .preview-card {
  transition: transform 0.2s ease, opacity 0.2s ease;
}
</style>
