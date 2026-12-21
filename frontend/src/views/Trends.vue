<template>
  <div>
    <NavBar />
    <div class="trends-page">
      <div class="trends-header">
        <span class="trends-no">00</span>
        <h1 class="trends-title">TRENDS / 潮流趋势热点分析</h1>
        <span class="trends-sub">SALES DATA · STYLE HEATMAP · HOT RANKING</span>
      </div>

      <!-- 概览卡片 -->
      <div class="overview-cards">
        <div class="ov-card">
          <div class="ov-label">总订单数</div>
          <div class="ov-value">{{ overview.totalOrders || 0 }}</div>
        </div>
        <div class="ov-card">
          <div class="ov-label">已付款订单</div>
          <div class="ov-value">{{ overview.paidOrders || 0 }}</div>
        </div>
        <div class="ov-card">
          <div class="ov-label">销售总额</div>
          <div class="ov-value">¥{{ overview.totalAmount || 0 }}</div>
        </div>
        <div class="ov-card">
          <div class="ov-label">商品总数</div>
          <div class="ov-value">{{ overview.totalProducts || 0 }}</div>
        </div>
      </div>

      <!-- 销售趋势图 -->
      <div class="chart-row">
        <div class="chart-card wide">
          <div class="chart-head">
            <h3>近7天销售趋势</h3>
            <span class="chart-note">SALES TREND / 7D</span>
          </div>
          <div ref="trendChartRef" class="chart"></div>
        </div>
      </div>

      <div class="chart-row">
        <!-- 风格分布饼图 -->
        <div class="chart-card">
          <div class="chart-head">
            <h3>风格销量分布</h3>
            <span class="chart-note">STYLE DISTRIBUTION</span>
          </div>
          <div ref="styleChartRef" class="chart"></div>
        </div>

        <!-- 热门商品排行 -->
        <div class="chart-card">
          <div class="chart-head">
            <h3>热门商品 TOP10</h3>
            <span class="chart-note">HOT PRODUCTS</span>
          </div>
          <div ref="topChartRef" class="chart"></div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import NavBar from '../components/NavBar.vue'
import { getStatsOverview, getSalesTrend, getStyleDistribution, getTopProducts } from '../api'

const trendChartRef = ref(null)
const styleChartRef = ref(null)
const topChartRef = ref(null)
const overview = ref({})

// 风格配色：改用与品牌一致的暗底可读色（酸性荧光 + 电光色系）
const styleColors = {
  '国潮': '#d9a441',
  '街头': '#c25a3a',
  '机能': '#7ba3c4',
  '复古': '#e09a4a',
  '日系': '#e8dcc6',
  '未来感': '#a583c4',
  '极简': '#9aa0aa'
}

// 暗色图表通用配置：坐标轴/网格/图例文字都要适配深色背景，
// 否则默认的浅灰在暗底上几乎不可见。
const AXIS_LINE = 'rgba(255,255,255,0.18)'
const SPLIT_LINE = 'rgba(255,255,255,0.07)'
const TEXT_COLOR = 'rgba(244,244,246,0.66)'

const darkAxisLabel = { color: TEXT_COLOR, fontSize: 11 }
const darkLegend = {
  textStyle: { color: TEXT_COLOR, fontSize: 11 },
  itemWidth: 12,
  itemHeight: 8
}
const darkTooltip = {
  backgroundColor: '#1c1713',
  borderColor: 'rgba(255,255,255,0.18)',
  textStyle: { color: '#f4f4f6', fontSize: 12 }
}

async function loadOverview() {
  const res = await getStatsOverview()
  overview.value = res.data
}

async function renderTrendChart() {
  const res = await getSalesTrend()
  const data = res.data
  await nextTick()
  const chart = echarts.init(trendChartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis', ...darkTooltip },
    legend: { data: ['销售额', '订单数'], right: 20, top: 4, ...darkLegend },
    grid: { left: 56, right: 40, top: 54, bottom: 34 },
    xAxis: {
      type: 'category', data: data.dates,
      axisLine: { lineStyle: { color: AXIS_LINE } },
      axisLabel: darkAxisLabel
    },
    yAxis: [
      {
        type: 'value', name: '销售额(¥)', nameTextStyle: darkAxisLabel,
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisLabel: darkAxisLabel,
        splitLine: { lineStyle: { color: SPLIT_LINE } }
      },
      {
        type: 'value', name: '订单数', nameTextStyle: darkAxisLabel,
        axisLine: { lineStyle: { color: AXIS_LINE } },
        axisLabel: darkAxisLabel,
        splitLine: { show: false }
      }
    ],
    series: [
      {
        name: '销售额', type: 'line', smooth: true, data: data.amounts,
        itemStyle: { color: '#d9a441' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(217, 164, 65,0.32)' },
            { offset: 1, color: 'rgba(217, 164, 65,0.02)' }
          ])
        },
        lineStyle: { width: 3, color: '#d9a441' }
      },
      {
        name: '订单数', type: 'bar', yAxisIndex: 1, data: data.counts,
        itemStyle: { color: 'rgba(0,229,255,0.55)' },
        barWidth: 20
      }
    ]
  })
}

async function renderStyleChart() {
  const res = await getStyleDistribution()
  const data = res.data
  await nextTick()
  const chart = echarts.init(styleChartRef.value)
  chart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c}件 ({d}%)', ...darkTooltip },
    legend: { orient: 'vertical', right: 10, top: 'center', ...darkLegend },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      center: ['38%', '50%'],
      avoidLabelOverlap: true,
      // 描边用页面底色而非白色，避免暗色页面上出现刺眼白圈
      itemStyle: { borderColor: '#1c1713', borderWidth: 2 },
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold', color: '#fff' } },
      data: data.map(d => ({
        name: d.name,
        value: d.value,
        itemStyle: { color: styleColors[d.name] || '#9aa0aa' }
      }))
    }]
  })
}

async function renderTopChart() {
  const res = await getTopProducts()
  const data = res.data
  await nextTick()
  const chart = echarts.init(topChartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, ...darkTooltip },
    grid: { left: 130, right: 46, top: 20, bottom: 30 },
    xAxis: {
      type: 'value',
      axisLine: { lineStyle: { color: AXIS_LINE } },
      axisLabel: darkAxisLabel,
      splitLine: { lineStyle: { color: SPLIT_LINE } }
    },
    yAxis: {
      type: 'category',
      data: data.map(d => d.name).reverse(),
      axisLine: { lineStyle: { color: AXIS_LINE } },
      axisLabel: { color: TEXT_COLOR, width: 110, overflow: 'truncate', fontSize: 11 }
    },
    series: [{
      type: 'bar',
      data: data.map(d => d.sales).reverse(),
      itemStyle: {
        // 横向渐变：酸性荧光 → 电光蓝，与品牌主色一致
        color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
          { offset: 0, color: '#d9a441' },
          { offset: 1, color: '#7ba3c4' }
        ])
      },
      barWidth: 16,
      label: { show: true, position: 'right', fontSize: 11, color: TEXT_COLOR }
    }]
  })
}

onMounted(async () => {
  await loadOverview()
  await Promise.all([renderTrendChart(), renderStyleChart(), renderTopChart()])
  window.addEventListener('resize', () => {
    echarts.getInstanceByDom(trendChartRef.value)?.resize()
    echarts.getInstanceByDom(styleChartRef.value)?.resize()
    echarts.getInstanceByDom(topChartRef.value)?.resize()
  })
})
</script>

<style scoped>
.trends-page {
  max-width: var(--max-w);
  margin: 0 auto;
  padding: 44px 24px 80px;
}
.trends-header {
  display: flex;
  align-items: baseline;
  gap: 16px;
  margin-bottom: 32px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}
.trends-no {
  font-family: var(--font-mono);
  font-size: 13px;
  font-weight: 700;
  color: var(--acid);
  letter-spacing: 2px;
}
.trends-title {
  font-family: var(--font-display);
  font-size: clamp(24px, 3.2vw, 34px);
  letter-spacing: -0.5px;
  color: var(--text);
  text-transform: uppercase;
}
.trends-sub {
  margin-left: auto;
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  letter-spacing: 2px;
}
.overview-cards {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
  margin-bottom: 28px;
}
/* 概览卡：暗底 + 左侧酸性色条，替代原先的深蓝渐变 */
.ov-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  color: var(--text);
  padding: 24px;
  position: relative;
  overflow: hidden;
}
.ov-card::before {
  content: '';
  position: absolute;
  top: 0; left: 0;
  width: 3px; height: 100%;
  background: linear-gradient(180deg, var(--acid), var(--electric));
}
.ov-label {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-3);
  letter-spacing: 1.5px;
  margin-bottom: 10px;
  text-transform: uppercase;
}
.ov-value {
  font-family: var(--font-display);
  font-size: 27px;
  color: var(--acid);
}
.chart-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
  margin-bottom: 20px;
}
.chart-card {
  background: var(--ink-3);
  border: 1px solid var(--line);
  padding: 20px;
}
.chart-card.wide {
  grid-column: 1 / -1;
}
.chart-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}
.chart-head h3 {
  font-family: var(--font-display);
  font-size: 16px;
  letter-spacing: 0.5px;
  color: var(--text);
  text-transform: uppercase;
}
.chart-note {
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--text-4);
}
.chart {
  width: 100%;
  height: 320px;
}
</style>
