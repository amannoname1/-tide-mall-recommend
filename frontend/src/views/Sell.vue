<template>
  <div class="sell-page">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <div>
          <span class="page-no">SELL YOUR ITEM</span>
          <h1 class="page-title">我出售</h1>
          <p class="page-sub">填写完整信息，发布后立刻进入商城可被购买</p>
        </div>
        <button class="back-btn" @click="$router.push('/my-listings')">我的上架 →</button>
      </header>

      <div class="sell-layout">
        <!-- ============ 左侧：表单 ============ -->
        <div class="form-col">
          <!-- 基本信息 -->
          <section class="fcard">
            <div class="fcard-head">
              <h3>基本信息</h3>
              <span class="fcard-note">带 <em>*</em> 为必填</span>
            </div>

            <label class="field">
              <span class="fl">商品名称 <em>*</em></span>
              <input v-model="form.name" class="fi" maxlength="150"
                     placeholder="例如：复古红黑格纹衬衫" />
              <span class="fhint">{{ form.name.length }}/150</span>
            </label>

            <label class="field">
              <span class="fl">副标题</span>
              <input v-model="form.subtitle" class="fi" maxlength="300"
                     placeholder="一句话卖点，例如：法兰绒面料 / 宽松版型" />
            </label>

            <div class="field-row">
              <label class="field">
                <span class="fl">分类 <em>*</em></span>
                <select v-model="form.category" class="fi">
                  <option value="">请选择</option>
                  <option v-for="c in options.categories" :key="c" :value="c">{{ c }}</option>
                </select>
              </label>

              <label class="field">
                <span class="fl">风格 <em>*</em></span>
                <select v-model="form.styleTag" class="fi">
                  <option value="">请选择</option>
                  <option v-for="s in options.styles" :key="s" :value="s">{{ s }}</option>
                </select>
              </label>
            </div>

            <div class="field">
              <span class="fl">成色 <em>*</em></span>
              <div class="cond-picker">
                <button v-for="c in options.conditions" :key="c" class="cond-btn"
                        :class="{ on: form.conditionLevel === c }"
                        @click="form.conditionLevel = c">{{ c }}</button>
              </div>
            </div>
          </section>

          <!-- 价格与库存 -->
          <section class="fcard">
            <div class="fcard-head"><h3>价格与库存</h3></div>

            <div class="field-row">
              <label class="field">
                <span class="fl">售价 (元) <em>*</em></span>
                <input v-model.number="form.price" class="fi" type="number" min="0.01" step="0.01"
                       placeholder="0.00" />
              </label>

              <label class="field">
                <span class="fl">原价 (元)</span>
                <input v-model.number="form.originalPrice" class="fi" type="number" min="0" step="0.01"
                       placeholder="选填，须不低于售价" />
              </label>

              <label class="field">
                <span class="fl">出售数量 <em>*</em></span>
                <input v-model.number="form.stock" class="fi" type="number" min="1" max="999"
                       placeholder="1" />
              </label>
            </div>

            <!-- 价格提示 -->
            <div class="price-tip" v-if="priceWarning">
              <span class="pt-icon">!</span>{{ priceWarning }}
            </div>

            <div class="field">
              <span class="fl">可选尺码</span>
              <div class="size-input-row">
                <input v-model="sizeInput" class="fi size-input"
                       placeholder="输入后回车添加，如 S / M / L / 42"
                       @keyup.enter="addSize" />
                <button class="add-size-btn" @click="addSize">添加</button>
              </div>
              <div class="size-chips" v-if="form.sizes.length">
                <span v-for="(s, i) in form.sizes" :key="i" class="sz-chip">
                  {{ s }}
                  <button class="sz-del" @click="form.sizes.splice(i, 1)">×</button>
                </span>
              </div>
              <span class="fhint block">不填则视为均码</span>
            </div>
          </section>

          <!-- 图文详情 -->
          <section class="fcard">
            <div class="fcard-head"><h3>图文详情</h3></div>

            <div class="field">
              <span class="fl">商品图片 <em>*</em></span>
              <div class="img-picker">
                <div class="img-preview" :class="{ empty: !form.image }">
                  <img v-if="form.image" :src="form.image" alt="预览" />
                  <span v-else class="ip-empty">未选择</span>
                </div>
                <div class="img-opts">
                  <span class="fhint block">从图库中选择（系统内已有商品图）</span>
                  <div class="img-grid">
                    <button v-for="img in imageOptions" :key="img"
                            class="img-opt" :class="{ on: form.image === img }"
                            @click="form.image = img">
                      <img :src="img" alt="" loading="lazy" />
                    </button>
                  </div>
                  <input v-model="form.image" class="fi" style="margin-top:10px"
                         placeholder="或直接粘贴图片地址 /img/xx.png" />
                </div>
              </div>
            </div>

            <label class="field">
              <span class="fl">商品描述 <em>*</em></span>
              <textarea v-model="form.description" class="fi ft" rows="6" maxlength="2000"
                        placeholder="描述材质、尺码、穿着情况、有无瑕疵等（至少 5 个字）"></textarea>
              <span class="fhint">{{ form.description.length }}/2000</span>
            </label>
          </section>

          <!-- 提交 -->
          <div class="submit-row">
            <div class="check-status">
              <span v-if="missingFields.length" class="cs-miss">
                还需填写：{{ missingFields.join('、') }}
              </span>
              <span v-else class="cs-ok">✓ 信息完整，可以发布</span>
            </div>
            <button class="publish-btn" :disabled="missingFields.length > 0 || submitting"
                    @click="doPublish">
              {{ submitting ? '发布中…' : '立即上架' }}
            </button>
          </div>
        </div>

        <!-- ============ 右侧：实时预览 ============ -->
        <aside class="preview-col">
          <div class="preview-sticky">
            <div class="pv-label">买家看到的卡片</div>
            <div class="pv-card">
              <div class="pv-img">
                <img v-if="form.image" :src="form.image" alt="" />
                <div v-else class="pv-noimg">TIDE</div>
                <span class="pv-cond" v-if="form.conditionLevel">{{ form.conditionLevel }}</span>
              </div>
              <div class="pv-body">
                <div class="pv-name">{{ form.name || '商品名称' }}</div>
                <div class="pv-sub">{{ form.subtitle || '副标题会显示在这里' }}</div>
                <div class="pv-price-row">
                  <span class="pv-price">¥{{ form.price || '0.00' }}</span>
                  <span class="pv-origin" v-if="form.originalPrice > form.price">
                    ¥{{ form.originalPrice }}
                  </span>
                </div>
                <div class="pv-meta">
                  <span class="pv-tag" v-if="form.styleTag">{{ form.styleTag }}</span>
                  <span class="pv-tag" v-if="form.category">{{ form.category }}</span>
                  <span class="pv-stock">库存 {{ form.stock || 0 }}</span>
                </div>
              </div>
            </div>

            <div class="pv-note">
              发布后商品会立即进入商城，可被搜索、推荐和直接下单购买。
            </div>
          </div>
        </aside>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getListingOptions, publishListing, getProducts } from '../api'

const router = useRouter()
const user = JSON.parse(localStorage.getItem('user') || '{}')

const options = reactive({ categories: [], styles: [], conditions: [] })

const form = reactive({
  name: '',
  subtitle: '',
  category: '',
  styleTag: '',
  conditionLevel: '',
  price: null,
  originalPrice: null,
  stock: 1,
  image: '',
  description: '',
  sizes: []
})

const sizeInput = ref('')
const imageOptions = ref([])
const submitting = ref(false)

/** 原价低于售价时提示（不阻止，但要让用户知道） */
const priceWarning = computed(() => {
  if (!form.price || !form.originalPrice) return ''
  if (Number(form.originalPrice) < Number(form.price)) {
    return '原价低于售价，买家会觉得价格不真实，建议调整'
  }
  return ''
})

/**
 * 缺失的必填项实时计算，用于禁用提交按钮。
 * 与后端校验保持同一套规则，前端只是提前告诉用户。
 */
const missingFields = computed(() => {
  const miss = []
  if (!form.name || form.name.trim().length < 2) miss.push('商品名称')
  if (!form.category) miss.push('分类')
  if (!form.styleTag) miss.push('风格')
  if (!form.conditionLevel) miss.push('成色')
  if (!form.price || Number(form.price) <= 0) miss.push('售价')
  if (!form.stock || Number(form.stock) < 1) miss.push('数量')
  if (!form.image) miss.push('商品图片')
  if (!form.description || form.description.trim().length < 5) miss.push('商品描述')
  return miss
})

function addSize() {
  const v = sizeInput.value.trim()
  if (!v) return
  if (form.sizes.includes(v)) {
    toast.warning('该尺码已添加')
    return
  }
  if (form.sizes.length >= 8) {
    toast.warning('最多添加 8 个尺码')
    return
  }
  form.sizes.push(v)
  sizeInput.value = ''
}

async function doPublish() {
  if (missingFields.value.length) {
    toast.warning('请先填完必填项')
    return
  }
  if (priceWarning.value) {
    // 原价倒挂属于明显错误，后端也会拒绝，这里提前挡住
    toast.warning('原价不能低于售价')
    return
  }

  submitting.value = true
  try {
    const res = await publishListing({
      userId: user.id,
      ...form,
      originalPrice: form.originalPrice || null
    })
    const d = res.data || {}
    if (d.success) {
      toast.success(d.message || '上架成功')
      router.push('/my-listings')
    } else {
      toast.warning(d.message || '上架失败')
    }
  } catch (e) {
    toast.warning(e?.response?.data?.message || '上架失败')
  } finally {
    submitting.value = false
  }
}

async function loadOptions() {
  try {
    const res = await getListingOptions()
    Object.assign(options, res.data || {})
  } catch (e) { /* 忽略 */ }

  // 从已有商品里取一批图片作为可选素材
  try {
    const res = await getProducts({ page: 1, size: 24 })
    const list = (res.data && res.data.list) || []
    imageOptions.value = list.map(p => p.image).filter(Boolean).slice(0, 18)
  } catch (e) {
    imageOptions.value = []
  }
}

onMounted(() => {
  if (!localStorage.getItem('token')) {
    router.push({ path: '/login', query: { redirect: '/sell' } })
    return
  }
  loadOptions()
})
</script>

<style scoped>
.sell-page { min-height: 100vh; background: var(--ink); }
.container { max-width: 1200px; margin: 0 auto; padding: 36px 24px 80px; }

.page-head {
  display: flex; align-items: flex-end; justify-content: space-between;
  gap: 20px; padding-bottom: 20px; border-bottom: 1px solid var(--line);
  margin-bottom: 26px; flex-wrap: wrap;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; letter-spacing: 1px; }
.back-btn {
  padding: 9px 20px; background: transparent; border: 1px solid var(--acid);
  color: var(--acid); font-size: 12.5px; font-weight: 700; cursor: pointer;
  font-family: inherit; transition: all 0.2s;
}
.back-btn:hover { background: var(--acid); color: var(--ink); }

/* 两栏布局 */
.sell-layout { display: grid; grid-template-columns: 1fr 320px; gap: 24px; align-items: start; }
@media (max-width: 900px) { .sell-layout { grid-template-columns: 1fr; } .preview-col { display: none; } }

/* 表单卡片 */
.fcard {
  background: var(--ink-3); border: 1px solid var(--line);
  padding: 20px 22px; margin-bottom: 16px;
}
.fcard-head {
  display: flex; align-items: baseline; justify-content: space-between;
  margin-bottom: 18px; gap: 12px;
}
.fcard-head h3 { font-size: 15px; font-weight: 700; color: var(--text); margin: 0; }
.fcard-note { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); }
.fcard-note em, .fl em { color: var(--hot); font-style: normal; }

.field { display: block; margin-bottom: 16px; position: relative; }
.field:last-child { margin-bottom: 0; }
.fl {
  display: block; font-family: var(--font-mono); font-size: 10.5px;
  letter-spacing: 1px; color: var(--text-3); margin-bottom: 8px;
}
.fi {
  width: 100%; background: var(--ink-4); border: 1px solid var(--line-strong);
  color: var(--text); padding: 11px 13px; font-size: 14px; outline: none;
  font-family: inherit; box-sizing: border-box; transition: border-color 0.2s;
}
.fi:focus { border-color: var(--acid); }
.ft { resize: vertical; line-height: 1.75; }
.field-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
@media (max-width: 640px) { .field-row { grid-template-columns: 1fr; } }
.field-row .field { margin-bottom: 16px; }
.fhint {
  display: block; margin-top: 6px; font-family: var(--font-mono);
  font-size: 10px; color: var(--text-4); text-align: right;
}
.fhint.block { text-align: left; }

/* 成色选择 */
.cond-picker { display: flex; gap: 9px; flex-wrap: wrap; }
.cond-btn {
  padding: 8px 18px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.18s;
}
.cond-btn:hover { border-color: var(--acid); color: var(--acid); }
.cond-btn.on { background: var(--acid); border-color: var(--acid); color: var(--ink); font-weight: 700; }

/* 价格提示 */
.price-tip {
  display: flex; align-items: center; gap: 9px; padding: 10px 13px;
  background: rgba(194,90,58,0.1); border: 1px solid rgba(194,90,58,0.35);
  font-size: 12px; color: var(--hot); margin-bottom: 16px;
}
.pt-icon {
  width: 16px; height: 16px; flex-shrink: 0; display: flex;
  align-items: center; justify-content: center; border: 1px solid var(--hot);
  font-size: 10px; font-weight: 700;
}

/* 尺码输入 */
.size-input-row { display: flex; gap: 9px; }
.size-input { flex: 1; }
.add-size-btn {
  padding: 0 20px; background: transparent; border: 1px solid var(--line-strong);
  color: var(--text-2); font-size: 12.5px; cursor: pointer; font-family: inherit;
  transition: all 0.18s; white-space: nowrap;
}
.add-size-btn:hover { border-color: var(--acid); color: var(--acid); }
.size-chips { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 11px; }
.sz-chip {
  display: inline-flex; align-items: center; gap: 7px; padding: 5px 10px;
  background: rgba(217,164,65,0.12); border: 1px solid rgba(217,164,65,0.4);
  color: var(--acid); font-family: var(--font-mono); font-size: 12px;
}
.sz-del {
  background: none; border: none; color: var(--acid); cursor: pointer;
  font-size: 14px; line-height: 1; padding: 0; opacity: 0.7;
}
.sz-del:hover { opacity: 1; color: var(--hot); }

/* 图片选择 */
.img-picker { display: flex; gap: 16px; flex-wrap: wrap; }
.img-preview {
  width: 150px; height: 150px; flex-shrink: 0; background: var(--ink-2);
  border: 1px solid var(--line-strong); display: flex;
  align-items: center; justify-content: center; overflow: hidden;
}
.img-preview img { width: 100%; height: 100%; object-fit: cover; }
.img-preview.empty { border-style: dashed; }
.ip-empty { font-family: var(--font-mono); font-size: 11px; color: var(--text-4); }
.img-opts { flex: 1; min-width: 240px; }
.img-grid {
  display: grid; grid-template-columns: repeat(6, 1fr); gap: 7px; margin-top: 9px;
}
.img-opt {
  aspect-ratio: 1; padding: 0; background: var(--ink-2);
  border: 1px solid var(--line); cursor: pointer; overflow: hidden;
  transition: all 0.18s;
}
.img-opt img { width: 100%; height: 100%; object-fit: cover; display: block; }
.img-opt:hover { border-color: var(--acid); }
.img-opt.on { border-color: var(--acid); box-shadow: 0 0 0 2px var(--acid-glow); }

/* 提交行 */
.submit-row {
  display: flex; align-items: center; justify-content: space-between;
  gap: 18px; padding: 18px 22px; background: var(--ink-3);
  border: 1px solid var(--line); border-left: 2px solid var(--acid); flex-wrap: wrap;
}
.check-status { font-size: 12.5px; }
.cs-miss { color: var(--hot); }
.cs-ok { color: var(--acid); }
.publish-btn {
  padding: 13px 40px; background: var(--acid); border: none; color: var(--ink);
  font-size: 14px; font-weight: 800; letter-spacing: 1px; cursor: pointer;
  font-family: inherit; transition: all 0.2s;
}
.publish-btn:hover:not(:disabled) { background: #fff; box-shadow: 0 0 0 1px var(--acid), 0 8px 24px var(--acid-glow); }
.publish-btn:disabled { background: var(--ink-4); color: var(--text-4); cursor: not-allowed; }

/* 右侧预览 */
.preview-sticky { position: sticky; top: 24px; }
.pv-label {
  font-family: var(--font-mono); font-size: 10px; letter-spacing: 1.5px;
  color: var(--text-4); margin-bottom: 12px;
}
.pv-card {
  background: var(--ink-3); border: 1px solid var(--line); overflow: hidden;
}
.pv-img {
  position: relative; aspect-ratio: 1; background: var(--ink-2);
  display: flex; align-items: center; justify-content: center; overflow: hidden;
}
.pv-img img { width: 100%; height: 100%; object-fit: cover; }
.pv-noimg {
  font-family: var(--font-display); font-size: 22px;
  color: var(--text-4); letter-spacing: 2px;
}
.pv-cond {
  position: absolute; top: 10px; left: 10px;
  font-family: var(--font-mono); font-size: 9px; color: var(--ink);
  background: var(--acid); padding: 2px 8px;
}
.pv-body { padding: 14px 15px 16px; }
.pv-name {
  font-size: 14px; font-weight: 700; color: var(--text); line-height: 1.5;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.pv-sub {
  font-size: 11.5px; color: var(--text-3); margin-top: 6px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.pv-price-row { display: flex; align-items: baseline; gap: 8px; margin-top: 12px; }
.pv-price { font-family: var(--font-display); font-size: 22px; color: var(--acid); }
.pv-origin { font-size: 12px; color: var(--text-4); text-decoration: line-through; }
.pv-meta { display: flex; align-items: center; gap: 7px; margin-top: 11px; flex-wrap: wrap; }
.pv-tag {
  font-family: var(--font-mono); font-size: 9px; color: var(--text-3);
  border: 1px solid var(--line-strong); padding: 1px 7px;
}
.pv-stock { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); margin-left: auto; }
.pv-note {
  font-size: 11.5px; color: var(--text-4); line-height: 1.75;
  margin-top: 14px; padding-top: 13px; border-top: 1px solid var(--line);
}
</style>