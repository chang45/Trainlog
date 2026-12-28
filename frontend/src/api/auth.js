import { http, saveToken, saveUser } from './http'

/**
 * 把后端返回的登录信息落盘：token + 头名 + 当前用户
 */
function persistSession(data) {
  saveToken(data.token, data.tokenName)
  saveUser(data.user)
}

/**
 * backend1: GET /api/captcha -> { id, image, ttlSeconds }
 * 这里统一成前端使用的 captchaId / expiresIn，视图层不用关心后端字段名
 */
export function fetchCaptcha() {
  return http.get('/captcha').then((res) => {
    const data = res.data || {}
    return {
      captchaId: data.id,
      image: data.image,
      expiresIn: data.ttlSeconds ?? 120
    }
  })
}

/**
 * backend1: POST /api/auth/login
 * 入参 { username, password, captchaId, captchaCode }
 * 返回 { token, tokenName, expiresIn, user }
 */
export function login(payload) {
  return http.post('/auth/login', payload).then((res) => {
    persistSession(res.data)
    return res.data
  })
}

/**
 * backend1: POST /api/auth/register
 * 注册成功直接返回 token（注册即登录），不需要再调一次登录
 */
export function register(payload) {
  return http.post('/auth/register', payload).then((res) => {
    persistSession(res.data)
    return res.data
  })
}

/** 当前登录用户信息（含身高体重） */
export function fetchMe() {
  return http.get('/auth/me').then((res) => res.data)
}

/** 保存身高体重 */
export function updateProfile(payload) {
  return http.put('/auth/profile', payload).then((res) => res.data)
}

export function changePassword({ currentPassword, newPassword }) {
  return http.put('/auth/password', { currentPassword, newPassword })
}

/** 复用通用图片上传接口，再保存到当前用户资料。 */
export async function uploadAvatar(file, profileVersion) {
  const data = new FormData()
  data.append('file', file)
  const uploaded = await http.post('/common/upload', data, { timeout: 30000 })
  return http.put('/auth/avatar', { avatarUrl: uploaded.data, profileVersion }).then((res) => res.data)
}

/** 退出登录：让后端把 token 加入黑名单 */
export function logout() {
  return http.post('/auth/logout').then((res) => res.data)
}
