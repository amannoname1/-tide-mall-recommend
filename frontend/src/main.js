import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
// 主题必须在 element-plus 样式之后引入，才能覆盖其默认亮色变量
import './styles/theme.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import App from './App.vue'
import router from './router'

const app = createApp(App)

/**
 * 全局错误兜底。
 *
 * 生产构建下 Vue 的组件渲染异常默认只在控制台报，
 * 页面上表现为整屏空白，非常难排查（尤其演示时）。
 * 这里把致命错误直接渲染到页面上，至少能看到是什么原因。
 */
app.config.errorHandler = (err, instance, info) => {
  console.error('[Vue Error]', err, info)
  const el = document.getElementById('app')
  if (el && !el.dataset.errored) {
    el.dataset.errored = '1'
    el.innerHTML =
      '<div style="min-height:60vh;display:flex;flex-direction:column;align-items:center;' +
      'justify-content:center;gap:14px;padding:40px;text-align:center;color:#f2ede6;' +
      'background:#0f0c0a;font-family:system-ui,sans-serif">' +
      '<div style="font-size:34px;color:#d9a441">!</div>' +
      '<div style="font-size:16px;font-weight:700">页面渲染出错</div>' +
      '<div style="font-size:12px;color:rgba(242,237,230,.6);max-width:640px;line-height:1.7;' +
      'word-break:break-word">' + (err && err.message ? err.message : String(err)) +
      (info ? '<br><span style="opacity:.6">' + info + '</span>' : '') + '</div>' +
      '</div>'
  }
}

window.addEventListener('unhandledrejection', (e) => {
  console.error('[Unhandled Promise]', e.reason)
})

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')
