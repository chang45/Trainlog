import { test } from 'node:test'
import assert from 'node:assert/strict'
import { proteinTargetForGoal, summarizeDiet, summarizeTrainingEnergy, formatNutritionValue } from '../src/utils/nutrition.js'

test('蛋白质参考值根据计划切换，缺少资料不伪造目标', () => {
  const user = { proteinNormal:60, proteinBulk:120, proteinCut:133 }
  assert.equal(proteinTargetForGoal(user,'BULK'),120)
  assert.equal(proteinTargetForGoal(user,'CUT'),133)
  assert.equal(proteinTargetForGoal(user,'MAINTAIN'),60)
  assert.equal(proteinTargetForGoal({},'BULK'),null)
})
test('饮食摄入汇总所有记录并处理字符串、空值和小数', () => {
  assert.deepEqual(summarizeDiet([
    {calories:'300',protein:'25.6',carbs:40,fat:4},
    {calories:450,protein:12.4,carbs:null,fat:10}
  ]),{calories:750,protein:38,carbs:40,fat:14})
})
test('训练消耗只累计已完成的值，包含手填零值并保留待处理数量', () => {
  assert.deepEqual(summarizeTrainingEnergy([
    {calorieStatus:'READY',calories:169},
    {calorieStatus:'READY',calories:0},
    {calorieStatus:'PENDING',calories:null},
    {calorieStatus:'PROCESSING',calories:null},
    {calorieStatus:'FAILED',calories:null},
    {calories:null}
  ]),{total:6,known:2,pending:2,failed:1,missing:1,calories:169})
})
test('没有训练与所有记录尚未估算显示不同', () => {
  assert.equal(summarizeTrainingEnergy([]).calories,0)
  assert.equal(summarizeTrainingEnergy([{calorieStatus:'PROCESSING'}]).calories,null)
  assert.equal(formatNutritionValue(null),'—')
  assert.equal(formatNutritionValue(1234),'1,234')
  assert.equal(formatNutritionValue(25.56,1),'25.6')
})
