import { fetchExerciseDetail } from '../api/exercise'
import { exerciseDemo } from './exerciseDemos'

const PLATFORM_PAGE = /(^|\.)(bilibili\.com|bilibili\.tv|b23\.tv|bili2233\.cn)\.?$/

export function getExerciseVideo(value) {
  const source = value?.trim()
  if (!source) return ''

  try {
    const url = new URL(source)
    if ((url.protocol === 'https:' || url.protocol === 'http:') && !PLATFORM_PAGE.test(url.hostname)) {
      return url.href
    }
  } catch {
    return ''
  }
  return ''
}

export function exerciseMedia(item) {
  const demo = exerciseDemo(item)
  const custom = getExerciseVideo(item?.playbackUrl) || getExerciseVideo(item?.videoUrl)
  return {
    video: custom || demo?.video || '',
    poster: item?.posterUrl || item?.coverUrl || demo?.poster || '',
    builtIn: !custom && Boolean(demo),
    sourcePage: !custom && demo ? demo.sourcePage : '',
    note: !custom && demo ? demo.note : ''
  }
}

// 长时间停留后，按需重新获取签名。只更新媒体字段，保留正在编辑的表单。
export async function refreshExerciseMedia(item) {
  if (!item?.mediaExpiresAt || Date.now() + 60000 < item.mediaExpiresAt) return
  const latest = await fetchExerciseDetail(item.id)
  if (item.videoUrl !== latest.videoUrl || item.coverUrl !== latest.coverUrl) return
  for (const key of ['playbackUrl', 'posterUrl', 'anglesPlaybackUrl', 'anglesPosterUrl', 'mediaExpiresAt']) {
    item[key] = latest[key]
  }
}
