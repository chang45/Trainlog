import { caloriePending } from './workouts.js'

export function proteinTargetForGoal(user, goal) {
  const field = goal === 'BULK' ? 'proteinBulk' : goal === 'CUT' ? 'proteinCut' : 'proteinNormal'
  const value = Number(user?.[field])
  return Number.isFinite(value) && value > 0 ? value : null
}

export function summarizeDiet(records) {
  return records.reduce((total, item) => {
    for (const key of ['calories', 'protein', 'carbs', 'fat']) {
      const value = Number(item[key])
      if (Number.isFinite(value) && value >= 0) total[key] += value
    }
    return total
  }, { calories: 0, protein: 0, carbs: 0, fat: 0 })
}

// 仅汇总已有训练热量，待处理或失败的记录不能被算成已完成的 0 千卡。
export function summarizeTrainingEnergy(records) {
  const summary = { total: records.length, known: 0, pending: 0, failed: 0, missing: 0, calories: 0 }
  for (const record of records) {
    if (caloriePending(record)) summary.pending++
    else if (record.calorieStatus === 'FAILED') summary.failed++
    else if (record.calories != null && record.calories !== '' && Number.isFinite(Number(record.calories)) && Number(record.calories) >= 0) {
      summary.known++
      summary.calories += Number(record.calories)
    } else summary.missing++
  }
  if (summary.total && !summary.known) summary.calories = null
  return summary
}

export function formatNutritionValue(value, decimals = 0) {
  if (value == null || !Number.isFinite(Number(value))) return '—'
  return Number(value).toLocaleString('zh-CN', { maximumFractionDigits: decimals })
}
