import { http } from './http'

/** 成就徽章列表 */
export function fetchAchievements() {
  return http.get('/achievements').then((res) => res.data)
}
