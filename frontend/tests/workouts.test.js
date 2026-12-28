import { test } from 'node:test'
import assert from 'node:assert/strict'
import { calorieLabel, caloriePending, calendarCells, defaultExerciseType, filterExercises, groupExercises, exerciseGroupOf, exerciseGroupLabel, repeatSets, setVolume, targetStatus } from '../src/utils/workouts.js'

test('不同负重组的容量分别累加，自重不算外部负重', () => {
  assert.equal(setVolume([{weightKg:60,reps:8},{weightKg:65,reps:6},{weightKg:'',reps:10}]),870)
})
test('动作库肌群与有氧名称匹配训练类型', () => {
  assert.equal(defaultExerciseType({category:'STRENGTH',muscleGroup:'CORE',name:'卷腹'}),'ABS')
  assert.equal(defaultExerciseType({category:'CARDIO',name:'动感单车'}),'CYCLING')
})
test('日历正确处理跨月和闰年', () => {
  const feb = calendarCells(new Date(2024,1,1))
  assert.equal(feb.filter(c=>c.inMonth).length,29)
  assert.equal(feb[0].date,'2024-01-29')
})
test('目标达成率保留超过100%的实际训练量', () => {
  assert.deepEqual(targetStatus(75,60),{actual:75,target:60,percent:125})
  assert.equal(targetStatus(0,null),null)
})
test('一次复制到四组，保留重量、次数、休息且每组独立', () => {
  const original = [{ key:'first', weightKg:60, reps:8, restSeconds:90 }]
  let key = 0
  const copies = repeatSets(original, 4, {}, () => 'copy-' + ++key)
  assert.equal(copies.length, 3)
  assert.deepEqual(copies[0], {key:'copy-1', weightKg:60, reps:8, restSeconds:90})
  assert.equal(new Set(copies.map(s => s.key)).size, 3)
  copies[0].weightKg = 65
  assert.equal(copies[1].weightKg, 60)
  assert.equal(original[0].weightKg, 60)
  assert.equal(repeatSets([...original, ...copies], 3).length, 0)
})
test('组数最多99组，保留零负重与零休息', () => {
  const original = Array.from({length:98}, () => ({weightKg:0, reps:12, restSeconds:0}))
  assert.deepEqual(repeatSets(original, 100), [{weightKg:0,reps:12,restSeconds:0}])
  assert.equal(repeatSets(original, -2).length, 0)
})
test('搜索动作名称、肌群、器械及多个关键词', () => {
  const library = [
    {id:1,name:'杠铃卧推',category:'STRENGTH',muscleGroup:'CHEST',equipment:'杠铃'},
    {id:2,name:'哑铃卧推',category:'STRENGTH',muscleGroup:'CHEST',equipment:'哑铃'},
    {id:3,name:'动感单车',category:'CARDIO',muscleGroup:'CARDIO',equipment:'单车'}
  ]
  assert.deepEqual(filterExercises(library,' 卧推 ').map(e=>e.id),[1,2])
  assert.deepEqual(filterExercises(library,'胸部 哑铃').map(e=>e.id),[2])
  assert.deepEqual(filterExercises(library,'CARDIO').map(e=>e.id),[3])
  assert.equal(filterExercises(library,'不存在').length,0)
  assert.equal(filterExercises(library,'').length,3)
})
test('自动估算状态与手填零热量正确展示', () => {
  assert.equal(caloriePending({calorieStatus:'PENDING'}),true)
  assert.equal(calorieLabel({calorieStatus:'PROCESSING'}),'估算中…')
  assert.equal(calorieLabel({calorieStatus:'READY',calories:120}),'120 千卡')
  assert.equal(calorieLabel({calorieStatus:'READY',calories:0}),'0 千卡')
  assert.equal(calorieLabel({calorieStatus:'FAILED'}),'估算失败')
  assert.equal(caloriePending({calorieStatus:'READY'}),false)
})

test('罗马椅背伸和屈膝举腿、腿部与臀部保持独立分类', () => {
  const library = [
    {id:1,name:'罗马椅挺身',category:'STRENGTH',muscleGroup:'BACK'},
    {id:2,name:'罗马椅屈膝举腿',category:'STRENGTH',muscleGroup:'CORE'},
    {id:3,name:'杠铃臀推',category:'STRENGTH',muscleGroup:'HIPS'},
    {id:4,name:'腿举',category:'STRENGTH',muscleGroup:'LEG'}
  ]
  assert.equal(defaultExerciseType(library[0]), 'BACK')
  assert.equal(defaultExerciseType(library[1]), 'ABS')
  assert.equal(defaultExerciseType(library[2]), 'HIPS')
  assert.equal(exerciseGroupOf({category:'STRENGTH',muscleGroup:'GLUTES'}), 'HIPS')
  assert.equal(exerciseGroupLabel(library[1]), '核心 / 腹部')
  assert.deepEqual(groupExercises(library).map(g=>g.value), ['BACK','LEG','HIPS','CORE'])
  assert.deepEqual(filterExercises(library,'罗马椅 腹部').map(item=>item.id), [2])
})

test('新增有氧动作不再默认归为跑步', () => {
  const cases = [
    ['跑步机快走', 'WALKING'], ['跳绳', 'JUMP_ROPE'], ['坐姿划船机有氧', 'ROWING'],
    ['椭圆机','ELLIPTICAL'], ['自由泳','SWIMMING'], ['低冲击开合步','AEROBICS'],
    ['间歇跑','HIIT'], ['跑步机爬坡','INCLINE'], ['动感单车','CYCLING'], ['户外跑步','RUNNING']
  ]
  for (const [name,type] of cases) assert.equal(defaultExerciseType({name,category:'CARDIO',muscleGroup:'CARDIO'}), type)
})