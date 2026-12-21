import { defineComponent, h } from 'vue'

/**
 * 全局错误边界。
 *
 * Vue 默认的异常行为是：某个组件渲染时抛错，
 * 整个组件树都会渲染失败，用户看到的是纯白页面——极难定位问题。
 *
 * 这里用 onErrorCaptured 捕获子组件异常，
 * 渲染成一个可读的错误提示（含错误信息与重试按钮），
 * 至少让页面其他部分（如导航栏）还能用。
 */
export default defineComponent({
  name: 'ErrorBoundary',
  data() {
    return {
      error: null
    }
  },
  errorCaptured(err, instance, info) {
    this.error = {
      message: err && err.message ? err.message : String(err),
      info
    }
    // 返回 false 阻止错误继续向上冒泡，避免整棵组件树崩掉
    return false
  },
  methods: {
    retry() {
      this.error = null
      // 强制重新挂载子组件
      this.$forceUpdate()
    }
  },
  render() {
    if (this.error) {
      return h('div', {
        style: {
          minHeight: '60vh',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          gap: '16px',
          padding: '40px 24px',
          textAlign: 'center',
          background: '#0f0c0a',
          color: '#f2ede6',
          fontFamily: 'system-ui, sans-serif'
        }
      }, [
        h('div', { style: { fontSize: '40px', color: '#d9a441' } }, '!'),
        h('div', { style: { fontSize: '17px', fontWeight: '700' } }, '页面加载出错'),
        h('div', {
          style: {
            fontSize: '12.5px',
            color: 'rgba(242,237,230,0.55)',
            maxWidth: '560px',
            lineHeight: '1.7',
            wordBreak: 'break-word'
          }
        }, `${this.error.message}${this.error.info ? ' (' + this.error.info + ')' : ''}`),
        h('button', {
          onClick: this.retry,
          style: {
            marginTop: '8px',
            padding: '10px 26px',
            background: '#d9a441',
            color: '#0f0c0a',
            border: 'none',
            fontSize: '13px',
            fontWeight: '800',
            cursor: 'pointer'
          }
        }, '重试')
      ])
    }
    // 正常时直接渲染子节点
    return this.$slots.default ? this.$slots.default() : null
  }
})