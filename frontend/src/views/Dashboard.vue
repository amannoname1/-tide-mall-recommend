<template>
  <div class="dash">
    <NavBar />
    <div class="container">
      <header class="page-head">
        <div>
          <span class="page-no">DASHBOARD</span>
          <h1 class="page-title">经营看板</h1>
          <p class="page-sub">核心指标 · 转化漏斗 · 趋势分析</p>
        </div>
        <button class="refresh-btn" @click="load">刷新数据</button>
      </header>

      <!-- 核心指标 -->
      <div class="kpi-grid" v-if="kpi">
        <div class="kpi-card">
          <div class="kpi-label">成交总额 GMV</div>
          <div class="kpi-value">¥{{ fmt(kpi.gmv) }}</div>
          <div class="kpi-sub">已支付订单累计</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">订单总数</div>
          <div class="kpi-value">{{ kpi.orderCount }}</div>
          <div class="kpi-sub">其中已支付 {{ kpi.paidCount }}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">客单价</div>
          <div class="kpi-value">¥{{ fmt(kpi.avgOrder) }}</div>
          <div class="kpi-sub">GMV / 支付订单数</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">优惠总额</div>
          <div class="kpi-value accent">¥{{ fmt(kpi.discountTotal) }}</div>
          <div class="kpi-sub">优惠券累计让利</div>
        </div>
      </div>

      <!-- 趋势 + 漏斗 -->
      <div class="row-2">
        <div class="panel">
          <div class="panel-head">
            <h3>近 7 天成交趋势</h3>
            <span class="panel-note">金额 / 单量</span>
          </div>
          <div ref="trendRef" class="chart chart-trend"></div>
        </div>

        <div class="panel">
          <div class="panel-head">
            <h3>转化漏斗</h3>
            <span class="panel-note">相对提交订单</span>
          </div>
          <div class="funnel">
            <div v-for="(f, i) in funnel" :key="i" class="fn-item">
              <div class="fn-info">
                <span class="fn-name">{{ f.name }}</span>
                <span class="fn-rate">{{ f.rate }}%</span>
              </div>
              <div class="fn-bar">
                <div class="fn-fill" :style="{ width: Math.max(f.rate, 2) + '%', opacity: 1 - i * 0.16 }"></div>
              </div>
              <div class="fn-value">{{ f.value }} 单</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 风格分布 + 热销榜 -->
      <div class="row-2">
        <div class="panel">
          <div class="panel-head">
            <h3>风格销量分布</h3>
            <span class="panel-note">按件数</span>
          </div>
          <div ref="styleRef" class="chart chart-pie"></div>
        </div>

        <div class="panel">
          <div class="panel-head">
            <h3>热销商品 TOP 10</h3>
            <span class="panel-note">按销量</span>
          </div>
          <div class="top-list">
            <div v-for="(p, i) in topProducts" :key="p.id" class="top-item">
              <span class="top-rank" :class="{ gold: i < 3 }">{{ i + 1 }}</span>
              <img class="top-img" :src="p.image" :alt="p.name" loading="lazy" />
              <div class="top-info">
                <div class="top-name">{{ p.name }}</div>
                <div class="top-meta">
                  <span class="top-style">{{ p.styleTag }}</span>
                  <span v-if="p.ratingAvg" class="top-rating">★ {{ p.ratingAvg }}</span>
                </div>
              </div>
              <span class="top-sales">{{ p.sales }} 件</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import NavBar from '../components/NavBar.vue'
import { toast } from '../utils/toast'
import { getDashboard } from '../api'

const kpi = ref(null)
const funnel = ref([])
const topProducts = ref([])
const trendRef = ref(null)
const styleRef = ref(null)
let trendChart = null
let styleChart = null

async function load() {
  try {
    const res = await getDashboard()
    const d = res.data || {}
    kpi.value = d.kpi || null
    funnel.value = d.funnel || []
    topProducts.value = d.topProducts || []
    await nextTick()
    renderTrend(d.trend)
    renderStyle(d.styleDistribution)
  } catch (e) {
    toast.error('加载看板数据失败')
  }
}

function renderTrend(trend) {
  if (!trendRef.value || !trend) return
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendRef.value)
  trendChart.setOption({
    grid: { left: 54, right: 20, top: 30, bottom: 34 },
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#1c1713',
      borderColor: 'rgba(255,255,255,0.18)',
      textStyle: { color: '#f2ede6', fontSize: 12 }
    },
    xAxis: {
      type: 'category',
      data: trend.dates,
      axisLine: { lineStyle: { color: 'rgba(255,255,255,0.18)' } },
      axisLabel: { color: 'rgba(242,237,230,0.55)', fontSize: 10 }
    },
    yAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: 'rgba(255,255,255,0.18)' } },
      axisLabel: { color: 'rgba(242,237,230,0.55)', fontSize: 10, formatter: '¥{value}' },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,0.07)' } }
    },
    series: [{
      type: 'bar',
      data: trend.amounts,
      barWidth: '46%',
      itemStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#d9a441' },
          { offset: 1, color: 'rgba(217,164,65,0.25)' }
        ])
      }
    }]
  })
}

function renderStyle(dist) {
  if (!styleRef.value || !dist || !dist.length) return
  if (styleChart) styleChart.dispose()
  styleChart = echarts.init(styleRef.value)
  const palette = ['#d9a441', '#b8763c', '#7ba3c4', '#c25a3a', '#a583c4', '#e8c87a', '#8a7d6e']
  styleChart.setOption({
    tooltip: {
      trigger: 'item',
      backgroundColor: '#1c1713',
      borderColor: 'rgba(255,255,255,0.18)',
      textStyle: { color: '#f2ede6', fontSize: 12 },
      formatter: p => `${p.name}<br/>销量 ${p.value} 件（${p.percent}%）`
    },
    legend: {
      orient: 'vertical',
      right: 8,
      top: 'center',
      textStyle: { color: 'rgba(242,237,230,0.7)', fontSize: 11 },
      itemWidth: 9,
      itemHeight: 9
    },
    series: [{
      type: 'pie',
      radius: ['46%', '72%'],
      center: ['38%', '50%'],
      data: dist.map((x, i) => ({
        name: x.name,
        value: x.value,
        itemStyle: { color: palette[i % palette.length] }
      })),
      label: { show: false },
      labelLine: { show: false }
    }]
  })
}

function fmt(n) {
  return Number(n || 0).toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 0 })
}

function onResize() {
  trendChart && trendChart.resize()
  styleChart && styleChart.resize()
}

onMounted(() => {
  load()
  window.addEventListener('resize', onResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  trendChart && trendChart.dispose()
  styleChart && styleChart.dispose()
})
</script>

<style scoped>
.dash { min-height: 100vh; background: var(--ink); }
.container { max-width: 1280px; margin: 0 auto; padding: 36px 24px 80px; }

.page-head {
  display: flex; align-items: flex-end; justify-content: space-between;
  gap: 20px; padding-bottom: 20px; border-bottom: 1px solid var(--line);
  margin-bottom: 24px; flex-wrap: wrap;
}
.page-no { font-family: var(--font-mono); font-size: 10px; letter-spacing: 2px; color: var(--acid); }
.page-title {
  font-family: var(--font-display); font-size: clamp(26px, 4vw, 38px);
  margin: 8px 0 0; letter-spacing: -0.5px; color: var(--text);
}
.page-sub { font-family: var(--font-mono); font-size: 11px; color: var(--text-3); margin: 8px 0 0; letter-spacing: 1.5px; }
.refresh-btn {
  padding: 9px 20px; background: transparent; border: 1px solid var(--acid);
  color: var(--acid); font-size: 12.5px; font-weight: 700; cursor: pointer;
  font-family: inherit; transition: all 0.2s;
}
.refresh-btn:hover { background: var(--acid); color: var(--ink); }

/* KPI */
.kpi-grid {
  display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 20px;
}
@media (max-width: 900px) { .kpi-grid { grid-template-columns: repeat(2, 1fr); } }
.kpi-card {
  background: var(--ink-3); border: 1px solid var(--line);
  border-top: 2px solid var(--acid); padding: 20px 22px;
}
.kpi-label {
  font-family: var(--font-mono); font-size: 10px; letter-spacing: 1.2px;
  color: var(--text-4); margin-bottom: 10px;
}
.kpi-value {
  font-family: var(--font-display); font-size: 32px; color: var(--text); line-height: 1;
}
.kpi-value.accent { color: var(--acid); }
.kpi-sub { font-size: 11px; color: var(--text-4); margin-top: 9px; }

/* 两列布局 */
.row-2 {
  display: grid; grid-template-columns: 1.35fr 1fr; gap: 16px; margin-bottom: 16px;
}
@media (max-width: 1000px) { .row-2 { grid-template-columns: 1fr; } }

.panel { background: var(--ink-3); border: 1px solid var(--line); padding: 20px; }
.panel-head {
  display: flex; align-items: baseline; justify-content: space-between;
  margin-bottom: 16px; gap: 12px;
}
.panel-head h3 {
  font-size: 15px; font-weight: 700; color: var(--text); margin: 0;
}
.panel-note { font-family: var(--font-mono); font-size: 10px; color: var(--text-4); letter-spacing: 0.5px; }

.chart { width: 100%; }
.chart-trend { height: 260px; }
.chart-pie { height: 280px; }

/* 漏斗 */
.funnel { display: flex; flex-direction: column; gap: 17px; padding: 6px 0; }
.fn-item { position: relative; }
.fn-info { display: flex; justify-content: space-between; margin-bottom: 7px; }
.fn-name { font-size: 13px; color: var(--text-2); font-weight: 600; }
.fn-rate { font-family: var(--font-mono); font-size: 11.5px; color: var(--acid); }
.fn-bar { height: 9px; background: var(--ink-4); overflow: hidden; }
.fn-fill { height: 100%; background: var(--acid); transition: width 0.5s cubic-bezier(0.2,0.8,0.2,1); }
.fn-value {
  font-family: var(--font-mono); font-size: 10.5px; color: var(--text-4); margin-top: 6px;
}

/* 热销榜 */
.top-list { display: flex; flex-direction: column; }
.top-item {
  display: flex; align-items: center; gap: 12px;
  padding: 10px 0; border-bottom: 1px solid var(--line);
}
.top-item:last-child { border-bottom: none; }
.top-rank {
  width: 22px; height: 22px; flex-shrink: 0; display: flex; align-items: center; justify-content: center;
  font-family: var(--font-mono); font-size: 11px; color: var(--text-4);
  border: 1px solid var(--line);
}
.top-rank.gold {
  background: var(--acid); color: var(--ink); border-color: var(--acid); font-weight: 800;
}
.top-img { width: 42px; height: 42px; object-fit: cover; flex-shrink: 0; background: var(--ink-2); }
.top-info { flex: 1; min-width: 0; }
.top-name {
  font-size: 12.5px; color: var(--text); font-weight: 600;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.top-meta { display: flex; gap: 10px; margin-top: 4px; }
.top-style {
  font-family: var(--font-mono); font-size: 9px; color: var(--acid);
  border: 1px solid rgba(217,164,65,0.35); padding: 1px 6px;
}
.top-rating { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-4); }
.top-sales {
  font-family: var(--font-mono); font-size: 12px; color: var(--acid); flex-shrink: 0;
}
</style>