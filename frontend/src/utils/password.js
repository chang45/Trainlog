export const passwordPattern = /^(?=.*[A-Za-z])(?=.*\d)[^\r\n\u0085\u2028\u2029]{8,64}$/

/** 只检查是否为空，不裁剪用户实际输入的密码。 */
export function passwordChangeIssue({ currentPassword, newPassword, confirm }, adminReset = false) {
  if (!adminReset && !currentPassword.trim()) return { field: 'currentPassword', message: '请输入当前密码' }
  if (!passwordPattern.test(newPassword)) {
    return { field: 'newPassword', message: '新密码需 8 至 64 位，且包含英文字母和数字' }
  }
  if (!adminReset && currentPassword === newPassword) return { field: 'newPassword', message: '新密码不能与当前密码相同' }
  if (!confirm) return { field: 'confirm', message: '请再次输入新密码' }
  if (newPassword !== confirm) return { field: 'confirm', message: '两次输入的新密码不一致' }
  return null
}

export function passwordChangeError(form) {
  return passwordChangeIssue(form)?.message || ''
}
