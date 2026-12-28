import { exerciseGroupOf, filterExercises } from './workouts.js'

// IDs match the last segment of named meshes in anatomy.glb. The model uses
// centimetres and faces +Z. Angles describe each area's clearest initial view.
function target(id, group, label, name, height, angle, exercises) {
  return { id, group, label, name, height, yaw: angle * Math.PI / 180, exercises: exercises.split(' ') }
}

// A movement may work several areas. These are discovery tags, never record types.
export const TRAINING_TARGETS = [
  target('upper', 'CHEST', '上胸', '胸大肌上部', 135, 0,
    '上斜哑铃卧推 上斜卧推 低位绳索夹胸'),
  target('middle', 'CHEST', '中胸', '胸大肌中部', 129, 0,
    '杠铃卧推 哑铃卧推 器械坐姿推胸 哑铃飞鸟 蝴蝶机夹胸 绳索夹胸 俯卧撑 跪姿俯卧撑 窄距俯卧撑 哑铃地板卧推'),
  target('lower', 'CHEST', '下胸', '胸大肌下部', 123, 0,
    '下斜哑铃卧推 双杠臂屈伸 上斜俯卧撑'),
  target('lats', 'BACK', '背阔', '背阔肌', 118, 180,
    '引体向上 高位下拉 直臂绳索下压 宽握高位下拉 反握高位下拉 窄握下拉 器械辅助引体向上 单臂哑铃划船 器械单臂划船 坐姿绳索划船 杠铃划船 T杠划船'),
  target('traps', 'BACK', '斜方', '斜方肌', 136, 180,
    '哑铃耸肩 面拉 胸托哑铃划船 杠铃划船'),
  target('scapula', 'BACK', '肩胛区', '肩胛区', 131, 180,
    '坐姿绳索划船 胸托哑铃划船 面拉 弹力带肩外旋 T杠划船 单臂哑铃划船 器械单臂划船'),
  target('lumbar', 'BACK', '下背', '下背部', 103, 180,
    '罗马椅挺身 硬拉 鸟狗式 罗马尼亚硬拉'),
  target('anterior', 'SHOULDER', '前束', '三角肌前束', 136, 26,
    '哑铃前平举 站姿推举 坐姿哑铃推举 器械肩部推举 阿诺德推举 地雷管单臂推举'),
  target('lateral', 'SHOULDER', '中束', '三角肌中束', 135, 71,
    '侧平举 单臂绳索侧平举 器械侧平举 站姿推举 坐姿哑铃推举'),
  target('rear', 'SHOULDER', '后束', '三角肌后束', 133, 153,
    '俯身哑铃反向飞鸟 反向蝴蝶机飞鸟 面拉'),
  target('biceps', 'ARM', '肱二头', '肱二头肌', 121, 16,
    '哑铃弯举 杠铃弯举 上斜哑铃弯举 牧师凳弯举 绳索弯举 集中弯举 交替锤式弯举'),
  target('triceps', 'ARM', '肱三头', '肱三头肌', 120, 162,
    '绳索臂屈伸 绳索过顶臂屈伸 俯身哑铃臂屈伸 仰卧曲杆臂屈伸 单臂绳索下压 窄距俯卧撑 双杠臂屈伸'),
  target('forearm', 'ARM', '前臂', '前臂肌群', 99, 22,
    '哑铃腕弯举 反握杠铃弯举 交替锤式弯举'),
  target('quad', 'LEG', '股四头', '股四头肌', 57, 0,
    '坐姿腿屈伸 深蹲 腿举 哈克深蹲 史密斯深蹲 高脚杯深蹲 箭步蹲 保加利亚分腿蹲 箱式深蹲 反向箭步蹲 侧向箭步蹲'),
  target('ham', 'LEG', '腘绳肌', '腘绳肌', 57, 180,
    '俯卧腿弯举 坐姿腿弯举 罗马尼亚硬拉 硬拉'),
  target('inner', 'LEG', '内收', '大腿内收肌群', 58, 0,
    '侧向箭步蹲 高脚杯深蹲 深蹲'),
  target('calf', 'LEG', '小腿', '小腿肌群', 29, 180,
    '站姿提踵 坐姿提踵'),
  target('maximus', 'HIPS', '臀大肌', '臀大肌', 83, 180,
    '杠铃臀推 哑铃臀桥 自重臀桥 单腿臀桥 器械臀推 绳索后踢腿 四点跪姿后踢腿 台阶上步 保加利亚分腿蹲 罗马尼亚硬拉'),
  target('medius', 'HIPS', '臀中肌', '臀中肌', 86, 129,
    '坐姿髋外展 弹力带侧向走 单腿臀桥'),
  target('abs', 'CORE', '腹直肌', '腹直肌', 109, 0,
    '卷腹 反向卷腹 绳索跪姿卷腹 斜板卷腹 死虫式 仰卧举腿 悬垂屈膝举腿 罗马椅屈膝举腿 腹肌轮滚动 平板支撑'),
  target('side', 'CORE', '侧腹', '腹斜肌', 108, 42,
    '侧平板支撑 俄罗斯转体 帕洛夫推举 仰卧交替触踝 鸟狗式')
]
export const TARGET_BY_ID = Object.fromEntries(TRAINING_TARGETS.map(t => [t.id, t]))

function key(name) {
  return String(name || '').normalize('NFKC').replace(/\s+/g, '').toLowerCase()
}

// 快速记录允许手填项目。只认明确的动作或部位名称，避免把「肩部训练」
// 平摊给三束，或把「反向飞鸟」当成胸部飞鸟。
const presses = ['肩推', '推肩', '哑铃推举', '哑铃肩推', '杠铃推举', '坐姿推肩', '坐姿推举', '器械推肩']
const aliases = {
  anterior: ['肩前束', '肩部前束', '前平举', '绳索前平举', '杠铃前平举', ...presses],
  lateral: ['肩中束', '肩部中束', '哑铃侧平举', '绳索侧平举', '坐姿哑铃侧平举', ...presses],
  rear: ['肩后束', '肩部后束', '后束飞鸟', '俯身飞鸟', '俯身哑铃飞鸟', '反向飞鸟', '哑铃反向飞鸟',
    '俯身侧平举', '俯身哑铃侧平举', '蝴蝶机反向飞鸟', '绳索面拉', '肩后束飞鸟', '绳索反向飞鸟', '俯身反向飞鸟'],
  middle: ['卧推', '平板卧推', '平板杠铃卧推', '平板哑铃卧推'],
  upper: ['上斜杠铃卧推'],
  lower: ['下斜卧推', '下斜杠铃卧推']
}
const recordTargets = new Map()
for (const { id, group, name, label, exercises } of TRAINING_TARGETS) {
  for (const title of [name, label, ...exercises, ...(aliases[id] || [])]) {
    const lookup = group + '/' + key(title)
    if (!recordTargets.has(lookup)) recordTargets.set(lookup, new Set())
    recordTargets.get(lookup).add(id)
  }
}

export function matchTrainingTargets(group, title) {
  const movement = key(title)
    .replace(/[（(]?\d+(?:\.\d+)?(?:kg|公斤|千克|组|次|分钟|[x×*]\d+).*$/, '')
    .replace(/训练$/, '')
  return [...(recordTargets.get(group + '/' + movement) || [])]
}

// Friendly names survive different database IDs across installations. Preserve
// the native group for new/custom exercises without a specific mapping.
export function indexTargets(exercises) {
  const byName = new Map(exercises.map(item => [key(item.name), item]))
  const groups = new Map()
  const targets = new Map()
  for (const item of exercises) {
    const group = exerciseGroupOf(item)
    if (!groups.has(group)) groups.set(group, new Set())
    groups.get(group).add(item)
  }
  for (const t of TRAINING_TARGETS) {
    const items = t.exercises.map(name => byName.get(key(name))).filter(item => item && item.category !== 'CARDIO')
    targets.set(t.id, items)
    if (!groups.has(t.group)) groups.set(t.group, new Set())
    for (const item of items) groups.get(t.group).add(item)
  }
  return {
    group: value => value ? Array.from(groups.get(value) || []) : exercises,
    area: id => targets.get(id) || []
  }
}

export function searchTargets(items, query, index) {
  const words = query.trim().split(/\s+/).filter(Boolean)
  return words.reduce((matches, word) => {
    const found = new Set(filterExercises(matches, word))
    for (const t of TRAINING_TARGETS) {
      if (t.name.includes(word) || t.label.includes(word)) {
        for (const item of index.area(t.id)) found.add(item)
      }
    }
    return matches.filter(item => found.has(item))
  }, items)
}
