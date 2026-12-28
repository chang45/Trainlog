import { reactive } from 'vue'

/** 全局确认弹窗状态：由 askConfirm 驱动，ConfirmDialog 渲染 */
export const confirmState = reactive({
  open: false,
  title: '',
  message: '',
  confirmText: '删除',
  cancelText: '取消',
  resolve: null
})

export function askConfirm(options = {}) {
  if (confirmState.resolve) {
    const previous = confirmState.resolve
    confirmState.resolve = null
    previous(false)
  }
  return new Promise((resolve) => {
    confirmState.title = options.title || '确认操作'
    confirmState.message = options.message || ''
    confirmState.confirmText = options.confirmText || '删除'
    confirmState.cancelText = options.cancelText || '取消'
    confirmState.resolve = resolve
    confirmState.open = true
  })
}

export function settleConfirm(value) {
  confirmState.open = false
  const resolve = confirmState.resolve
  confirmState.resolve = null
  resolve?.(value)
}
