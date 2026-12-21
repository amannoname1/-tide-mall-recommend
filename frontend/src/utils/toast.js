/**
 * 全局提示（Toast）统一封装。
 *
 * 为什么要封装：
 * Element Plus 的 ElMessage 默认 duration = 3000ms，在频繁操作场景下
 * （连续加购、切换筛选、退出登录…）提示会长时间叠在页面上不消失，
 * 遮挡内容、观感拖沓。这里是项目的统一出口，把默认时长收紧到 1800ms，
 * 并对"同一条消息"做去重合并，避免连续点击时堆出一列重复提示。
 *
 * 用法与原 API 保持一致：toast.success('xx') / toast.error('xx')
 * 需要更久时显式传：toast.success('xx', { duration: 4000 })
 */
import { ElMessage } from 'element-plus'

/** 默认展示时长（毫秒）：足够看清文字，又不会长时间滞留 */
const DEFAULT_DURATION = 1800

/** 成功类提示可以更短一些，减少打断感 */
const SUCCESS_DURATION = 1500

/**
 * 内部：统一调用 ElMessage，并开启 grouping。
 * grouping 会把相同内容的提示合并计数，而不是叠加成多条。
 */
function show(type, message, options = {}) {
  const text = String(message ?? '')
  if (!text) return

  const isSuccess = type === 'success'
  return ElMessage({
    type,
    message: text,
    duration: options.duration ?? (isSuccess ? SUCCESS_DURATION : DEFAULT_DURATION),
    // 相同文案合并，避免连续操作时刷屏
    grouping: true,
    // 限制同时显示条数
    max: 3,
    ...options
  })
}

export const toast = {
  success: (msg, opts) => show('success', msg, opts),
  error: (msg, opts) => show('error', msg, opts),
  warning: (msg, opts) => show('warning', msg, opts),
  info: (msg, opts) => show('info', msg, opts),

  /**
   * 关闭当前所有提示（如页面跳转前清理残留）
   */
  closeAll() {
    ElMessage.closeAll()
  }
}

export default toast