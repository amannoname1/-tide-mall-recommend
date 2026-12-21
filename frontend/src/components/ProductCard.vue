<template>
  <div class="product-card" @click="onClick">
    <div class="img-wrap">
      <el-image :src="product.image || fallback" fit="cover" lazy>
        <template #error>
          <div class="img-error">{{ product.styleTag }}</div>
        </template>
      </el-image>
      <span v-if="product.isHot === 1" class="hot-tag">HOT</span>
      <!-- hover 时浮出的查看层，与首页卡片保持一致的交互语言 -->
      <div class="overlay"><span>VIEW →</span></div>
    </div>
    <div class="info">
      <div class="style-tag">{{ product.styleTag }}</div>
      <div class="name">{{ product.name }}</div>
      <div class="subtitle">{{ product.subtitle }}</div>
      <div class="bottom">
        <span class="price">¥{{ product.price }}</span>
        <span v-if="product.originalPrice" class="original">¥{{ product.originalPrice }}</span>
        <span class="sales">已售{{ product.sales }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { defineProps, defineEmits } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  product: { type: Object, required: true },
  preview: { type: Boolean, default: false }
})
const emit = defineEmits(['preview'])
const router = useRouter()

// 图片缺失时的占位：改用暗色，避免在暗色主题里出现一块刺眼的白色
const fallback =
  'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="300" height="300">' +
  '<rect width="100%25" height="100%25" fill="%2316161c"/>' +
  '<text x="50%25" y="50%25" font-size="22" fill="%23d9a441" text-anchor="middle" ' +
  'dominant-baseline="middle" font-family="monospace">TIDE</text></svg>'

function onClick() {
  if (props.preview) emit('preview', props.product)
  else router.push('/product/' + props.product.id)
}
</script>

<style scoped>
/* 商品卡片：暗黑街头风格
   原实现为白底 + 12px 大圆角 + 红色点缀，与全局暗色主题严重割裂，
   视觉上像"贴了一块白纸"。这里统一为暗色卡片 + 酸性荧光描边。 */
.product-card {
  position: relative;
  background: var(--ink-3);
  border: 1px solid var(--line);
  border-radius: 2px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.3s cubic-bezier(0.2, 0.8, 0.2, 1),
              box-shadow 0.3s, border-color 0.3s;
}
.product-card:hover {
  transform: translateY(-6px);
  border-color: var(--acid);
  box-shadow: 0 0 0 1px var(--acid), 0 24px 55px rgba(0, 0, 0, 0.6);
}
.img-wrap {
  position: relative;
  aspect-ratio: 1;
  overflow: hidden;
  background: var(--ink-2);
}
.img-wrap :deep(.el-image),
.img-wrap :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
  transition: transform 0.55s cubic-bezier(0.2, 0.8, 0.2, 1);
}
.product-card:hover .img-wrap :deep(.el-image__inner) {
  transform: scale(1.07);
}
.overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(217, 164, 65, 0.85);
  opacity: 0;
  transition: opacity 0.25s;
}
.overlay span {
  font-family: var(--font-display);
  font-size: 15px;
  color: var(--ink);
  letter-spacing: 2px;
}
.product-card:hover .overlay {
  opacity: 1;
}
.img-error {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--ink-2);
  color: var(--text-3);
  font-family: var(--font-display);
  font-size: 16px;
  letter-spacing: 4px;
}
.hot-tag {
  position: absolute;
  top: 10px;
  left: 10px;
  z-index: 2;
  background: var(--hot);
  color: #fff;
  font-family: var(--font-mono);
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 1.5px;
  padding: 3px 7px;
}
.info {
  padding: 13px 14px 15px;
}
.style-tag {
  display: inline-block;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 1.2px;
  color: var(--acid);
  border: 1px solid rgba(217, 164, 65, 0.35);
  padding: 1px 6px;
  margin-bottom: 7px;
  text-transform: uppercase;
}
.name {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  letter-spacing: 0.3px;
}
.subtitle {
  font-size: 12px;
  color: var(--text-3);
  margin-top: 3px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.bottom {
  margin-top: 9px;
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.price {
  font-family: var(--font-display);
  font-size: 17px;
  color: var(--acid);
}
.original {
  color: var(--text-4);
  font-size: 12px;
  text-decoration: line-through;
}
.sales {
  margin-left: auto;
  font-family: var(--font-mono);
  color: var(--text-3);
  font-size: 11px;
}
</style>