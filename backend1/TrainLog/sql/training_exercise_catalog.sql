-- 扩充动作库（74 个动作）。适用于 MySQL 5.7/8.0，重复执行不会重复插入。
-- 保留已有 ID、描述、视频及封面；仅更正哑铃臀桥的主肌群。
SET NAMES utf8mb4;
START TRANSACTION;
UPDATE training_exercise SET muscle_group = 'HIPS' WHERE name = '哑铃臀桥' AND muscle_group = 'LEG' AND category = 'STRENGTH';

INSERT INTO training_exercise (name, muscle_group, category, difficulty, equipment, description, tips, sort_order)
SELECT seed.name, seed.muscle_group, seed.category, seed.difficulty, seed.equipment, seed.description, seed.tips, seed.sort_order
FROM (
    -- 胸部
    SELECT '上斜哑铃卧推' AS name, 'CHEST' AS muscle_group, 'STRENGTH' AS category, 'INTERMEDIATE' AS difficulty, '哑铃、上斜凳' AS equipment, '主要训练胸大肌上部。' AS description, '肩胛稳定；手腕对齐肘部；缓慢下放' AS tips, 300 AS sort_order
    UNION ALL SELECT '下斜哑铃卧推', 'CHEST', 'STRENGTH', 'INTERMEDIATE', '哑铃、下斜凳', '以下斜角度进行胸部推举。', '固定双脚；控制下放；保持肩部舒适', 305
    UNION ALL SELECT '器械坐姿推胸', 'CHEST', 'STRENGTH', 'BEGINNER', '推胸机', '固定轨迹的胸部推举。', '调整座椅；握把与胸部大致同高；控制伸肘', 310
    UNION ALL SELECT '蝴蝶机夹胸', 'CHEST', 'STRENGTH', 'BEGINNER', '夹胸机', '通过肩关节水平内收训练胸肌。', '背部贴垫；肘部微屈；控制回程', 315
    UNION ALL SELECT '绳索夹胸', 'CHEST', 'STRENGTH', 'INTERMEDIATE', '龙门架', '利用绳索阻力进行胸部夹胸。', '站稳；双臂弧形合拢；避免耸肩', 320
    UNION ALL SELECT '低位绳索夹胸', 'CHEST', 'STRENGTH', 'INTERMEDIATE', '龙门架', '从低位向前上方合拢双臂。', '核心收紧；肘部微屈；控制绳索回落', 325
    UNION ALL SELECT '窄距俯卧撑', 'CHEST', 'STRENGTH', 'INTERMEDIATE', '自重', '窄手位推起身体，胸肌和肱三头肌共同发力。', '身体保持直线；肘部自然靠近身体；控制下放', 330
    UNION ALL SELECT '上斜俯卧撑', 'CHEST', 'STRENGTH', 'BEGINNER', '固定支撑台', '抬高手部以降低俯卧撑难度。', '确认支撑稳固；保持躯干直线；胸口靠近支撑面', 335
    UNION ALL SELECT '哑铃地板卧推', 'CHEST', 'STRENGTH', 'BEGINNER', '哑铃、瑜伽垫', '仰卧地面完成胸部推举。', '肘部轻触地面；手腕保持平直；平稳推起', 340
    -- 背部
    UNION ALL SELECT '宽握高位下拉', 'BACK', 'STRENGTH', 'BEGINNER', '高位下拉机', '从上方拉下横杆，训练背阔肌。', '肩胛下沉；拉至胸前；缓慢还原', 345
    UNION ALL SELECT '反握高位下拉', 'BACK', 'STRENGTH', 'BEGINNER', '高位下拉机', '掌心朝向自己，下拉训练背阔肌。', '避免后仰借力；肘部向下；控制回程', 350
    UNION ALL SELECT '窄握下拉', 'BACK', 'STRENGTH', 'BEGINNER', '高位下拉机、V把', '使用窄握把训练背阔肌。', '胸部自然抬起；肘部朝髋侧拉；勿过度后仰', 355
    UNION ALL SELECT '器械辅助引体向上', 'BACK', 'STRENGTH', 'BEGINNER', '辅助引体机', '借助辅助重量练习垂直拉。', '选择适当辅助；肩胛下沉；全程控制', 360
    UNION ALL SELECT '胸托哑铃划船', 'BACK', 'STRENGTH', 'BEGINNER', '哑铃、上斜凳', '胸部支撑减少躯干借力，训练中上背。', '胸部贴凳；肘部后拉；缓慢回落', 365
    UNION ALL SELECT 'T杠划船', 'BACK', 'STRENGTH', 'INTERMEDIATE', 'T杠划船机', '沿固定轨迹进行水平拉。', '髋部稳定；背部自然中立；控制顶端收缩', 370
    UNION ALL SELECT '直臂绳索下压', 'BACK', 'STRENGTH', 'INTERMEDIATE', '龙门架', '保持手臂接近伸直，将绳索拉向大腿。', '肘部微屈；肩膀下沉；躯干保持稳定', 375
    UNION ALL SELECT '器械单臂划船', 'BACK', 'STRENGTH', 'BEGINNER', '划船机', '分别训练左右侧背部。', '坐稳；肘部朝后拉；两侧交替', 380
    UNION ALL SELECT '鸟狗式', 'CORE', 'STRENGTH', 'BEGINNER', '瑜伽垫', '四点支撑练习背部与核心稳定。', '脊柱中立；伸展对侧手脚；避免骨盆旋转', 385
    -- 腿部
    UNION ALL SELECT '保加利亚分腿蹲', 'LEG', 'STRENGTH', 'INTERMEDIATE', '哑铃、平凳', '后脚抬高的单腿下蹲，训练大腿及臀部。', '前脚踩稳；膝盖朝脚尖方向；控制深度', 390
    UNION ALL SELECT '哈克深蹲', 'LEG', 'STRENGTH', 'INTERMEDIATE', '哈克深蹲机', '固定轨迹的下肢蹲起训练。', '背部贴垫；脚掌均匀发力；避免锁死膝盖', 395
    UNION ALL SELECT '史密斯深蹲', 'LEG', 'STRENGTH', 'INTERMEDIATE', '史密斯机', '在导轨辅助下进行蹲起。', '设置安全挡位；保持躯干稳定；膝盖跟随脚尖', 400
    UNION ALL SELECT '箱式深蹲', 'LEG', 'STRENGTH', 'BEGINNER', '固定训练箱', '通过固定高度练习蹲起控制。', '训练箱稳固；轻触箱面；用脚掌推地站起', 405
    UNION ALL SELECT '反向箭步蹲', 'LEG', 'STRENGTH', 'BEGINNER', '自重或哑铃', '后撤一步完成单腿蹲起。', '前脚稳定；控制屈膝；交替练习', 410
    UNION ALL SELECT '坐姿腿弯举', 'LEG', 'STRENGTH', 'BEGINNER', '坐姿腿弯举机', '屈膝训练大腿后侧。', '膝关节对准转轴；臀部贴住座椅；慢速回程', 415
    UNION ALL SELECT '站姿提踵', 'LEG', 'STRENGTH', 'BEGINNER', '自重或提踵机', '伸展踝关节训练小腿后侧。', '站稳；缓慢提踵；控制下降', 420
    UNION ALL SELECT '坐姿提踵', 'LEG', 'STRENGTH', 'BEGINNER', '坐姿提踵机', '屈膝坐姿进行小腿训练。', '脚掌前部踩稳；控制起落；避免弹震', 425
    UNION ALL SELECT '侧向箭步蹲', 'LEG', 'STRENGTH', 'INTERMEDIATE', '自重或哑铃', '侧向移动训练大腿内侧及下肢控制。', '臀部向后；支撑膝朝脚尖；两侧交替', 430
    -- 臀部
    UNION ALL SELECT '杠铃臀推', 'HIPS', 'STRENGTH', 'INTERMEDIATE', '杠铃、平凳', '背部支撑在凳面，伸髋训练臀大肌。', '凳面固定；脚掌踩稳；顶端避免腰部过伸', 435
    UNION ALL SELECT '自重臀桥', 'HIPS', 'STRENGTH', 'BEGINNER', '瑜伽垫', '仰卧屈膝伸髋，训练臀部。', '脚掌压地；腹部收紧；缓慢还原', 440
    UNION ALL SELECT '单腿臀桥', 'HIPS', 'STRENGTH', 'INTERMEDIATE', '瑜伽垫', '单侧伸髋训练臀部与骨盆稳定。', '骨盆保持水平；支撑脚踩稳；左右交替', 445
    UNION ALL SELECT '器械臀推', 'HIPS', 'STRENGTH', 'BEGINNER', '臀推机', '固定轨迹的伸髋训练。', '调整靠垫；控制上下；避免腰部代偿', 450
    UNION ALL SELECT '绳索后踢腿', 'HIPS', 'STRENGTH', 'INTERMEDIATE', '龙门架、脚踝带', '单侧向后伸髋训练臀大肌。', '支撑腿微屈；躯干稳定；控制回程', 455
    UNION ALL SELECT '坐姿髋外展', 'HIPS', 'STRENGTH', 'BEGINNER', '髋外展机', '向外打开双腿，训练臀中肌等外展肌群。', '坐稳；缓慢打开；控制合拢', 460
    UNION ALL SELECT '弹力带侧向走', 'HIPS', 'STRENGTH', 'BEGINNER', '弹力带', '侧向步行练习髋外展和臀部稳定。', '膝盖微屈；步幅可控；保持带子张力', 465
    UNION ALL SELECT '四点跪姿后踢腿', 'HIPS', 'STRENGTH', 'BEGINNER', '瑜伽垫', '四点支撑下单侧伸髋。', '腹部收紧；避免塌腰；左右交替', 470
    UNION ALL SELECT '台阶上步', 'HIPS', 'STRENGTH', 'BEGINNER', '稳固台阶', '单腿登上台阶，臀部和下肢共同发力。', '全脚掌踩稳；避免后脚蹬地借力；控制下降', 475
    -- 肩部
    UNION ALL SELECT '器械肩部推举', 'SHOULDER', 'STRENGTH', 'BEGINNER', '肩部推举机', '固定轨迹的肩部推举。', '座椅高度合适；背部贴垫；控制下放', 480
    UNION ALL SELECT '阿诺德推举', 'SHOULDER', 'STRENGTH', 'INTERMEDIATE', '哑铃', '在推举中加入手臂旋转。', '选择轻重量；控制转动；避免过度后仰', 485
    UNION ALL SELECT '单臂绳索侧平举', 'SHOULDER', 'STRENGTH', 'INTERMEDIATE', '龙门架', '持续阻力训练三角肌中束。', '肘部微屈；抬至舒适高度；避免耸肩', 490
    UNION ALL SELECT '器械侧平举', 'SHOULDER', 'STRENGTH', 'BEGINNER', '侧平举机', '固定支撑下训练三角肌中束。', '肘部贴垫；缓慢抬起；控制回落', 495
    UNION ALL SELECT '反向蝴蝶机飞鸟', 'SHOULDER', 'STRENGTH', 'BEGINNER', '反向飞鸟机', '水平打开手臂训练三角肌后束。', '胸部贴垫；肩膀放松；控制展开', 500
    UNION ALL SELECT '哑铃耸肩', 'SHOULDER', 'STRENGTH', 'BEGINNER', '哑铃', '提肩训练上斜方肌。', '手臂自然垂下；直上直下；不转动肩部', 505
    UNION ALL SELECT '地雷管单臂推举', 'SHOULDER', 'STRENGTH', 'INTERMEDIATE', '地雷杆、杠铃', '沿斜向轨迹进行单臂推举。', '躯干稳定；控制推起；左右交替', 510
    UNION ALL SELECT '弹力带肩外旋', 'SHOULDER', 'STRENGTH', 'BEGINNER', '弹力带', '轻阻力练习肩部外旋控制。', '肘部贴近躯干；范围舒适；缓慢还原', 515
    -- 手臂
    UNION ALL SELECT '上斜哑铃弯举', 'ARM', 'STRENGTH', 'INTERMEDIATE', '哑铃、上斜凳', '伸展位屈肘训练肱二头肌。', '背部贴凳；上臂稳定；控制下放', 520
    UNION ALL SELECT '牧师凳弯举', 'ARM', 'STRENGTH', 'BEGINNER', '牧师凳、曲杆', '上臂有支撑的屈肘练习。', '腋下贴垫；避免快速伸直；控制回程', 525
    UNION ALL SELECT '绳索弯举', 'ARM', 'STRENGTH', 'BEGINNER', '龙门架', '绳索阻力下训练肱二头肌。', '肘部稳定；手腕自然；避免摆动', 530
    UNION ALL SELECT '集中弯举', 'ARM', 'STRENGTH', 'INTERMEDIATE', '哑铃、平凳', '坐姿单臂弯举，减少身体借力。', '上臂靠大腿内侧；缓慢屈肘；换侧', 535
    UNION ALL SELECT '绳索过顶臂屈伸', 'ARM', 'STRENGTH', 'INTERMEDIATE', '龙门架', '过顶姿势伸肘训练肱三头肌。', '肘部靠近头侧；核心稳定；控制回落', 540
    UNION ALL SELECT '仰卧曲杆臂屈伸', 'ARM', 'STRENGTH', 'INTERMEDIATE', '曲杆、平凳', '仰卧屈伸肘部训练肱三头肌。', '上臂保持稳定；重量适中；缓慢还原', 545
    UNION ALL SELECT '单臂绳索下压', 'ARM', 'STRENGTH', 'BEGINNER', '龙门架', '单臂伸肘训练肱三头肌。', '肘部贴体；手腕稳定；控制回程', 550
    UNION ALL SELECT '哑铃腕弯举', 'ARM', 'STRENGTH', 'BEGINNER', '哑铃、平凳', '训练前臂屈肌。', '前臂支撑；手腕缓慢屈伸；使用轻重量', 555
    UNION ALL SELECT '反握杠铃弯举', 'ARM', 'STRENGTH', 'INTERMEDIATE', '杠铃', '掌心向下屈肘训练前臂和肱桡肌。', '握稳杠铃；上臂固定；控制速度', 560
    -- 核心
    UNION ALL SELECT '侧平板支撑', 'CORE', 'STRENGTH', 'BEGINNER', '瑜伽垫', '训练腹斜肌及侧向躯干稳定。', '肘部对准肩；骨盆保持稳定；正常呼吸', 565
    UNION ALL SELECT '反向卷腹', 'CORE', 'STRENGTH', 'BEGINNER', '瑜伽垫', '通过骨盆后卷训练腹部。', '膝盖屈曲；腹部带动骨盆；缓慢还原', 570
    UNION ALL SELECT '绳索跪姿卷腹', 'CORE', 'STRENGTH', 'INTERMEDIATE', '龙门架', '借助绳索阻力进行躯干屈曲。', '髋部稳定；用腹部卷起；避免拉扯颈部', 575
    UNION ALL SELECT '悬垂屈膝举腿', 'CORE', 'STRENGTH', 'INTERMEDIATE', '单杠', '悬垂中抬膝训练腹部与骨盆控制。', '肩部稳定；避免摆荡；控制下放', 580
    UNION ALL SELECT '罗马椅屈膝举腿', 'CORE', 'STRENGTH', 'BEGINNER', '罗马椅举腿架', '前臂支撑举腿架，屈膝抬腿训练腹部与髋屈肌。区别于罗马椅背伸。', '背部贴垫；用腹部控制抬膝；避免摆腿借力', 585
    UNION ALL SELECT '斜板卷腹', 'CORE', 'STRENGTH', 'INTERMEDIATE', '斜板腹肌凳', '在斜板上进行腹部卷曲训练。', '固定双脚；控制躯干卷起；避免拉颈', 590
    UNION ALL SELECT '腹肌轮滚动', 'CORE', 'STRENGTH', 'ADVANCED', '腹肌轮、瑜伽垫', '抗伸展训练，强调腹部稳定。', '以跪姿起步；保持腰背稳定；控制滚动距离', 595
    UNION ALL SELECT '帕洛夫推举', 'CORE', 'STRENGTH', 'BEGINNER', '弹力带或绳索', '抗旋转训练，提高核心稳定控制。', '侧向站立；骨盆和胸廓保持正向；缓慢推出', 600
    UNION ALL SELECT '仰卧交替触踝', 'CORE', 'STRENGTH', 'BEGINNER', '瑜伽垫', '左右交替侧屈，训练腹斜肌。', '轻抬肩胛；颈部放松；交替触向脚踝', 605
    -- 有氧
    UNION ALL SELECT '跑步机快走', 'CARDIO', 'CARDIO', 'BEGINNER', '跑步机', '通过连续快走训练心肺耐力。', '先从舒适速度开始；保持步态自然；逐步减速', 610
    UNION ALL SELECT '跑步机爬坡', 'CARDIO', 'CARDIO', 'BEGINNER', '跑步机', '通过坡度增加步行运动负荷。', '选择合适坡度；保持身体直立；不依靠扶手拉拽', 615
    UNION ALL SELECT '户外跑步', 'CARDIO', 'CARDIO', 'BEGINNER', '跑鞋', '在合适场地连续跑步。', '选择平坦安全路线；按自身体能调整速度；注意落地控制', 620
    UNION ALL SELECT '动感单车', 'CARDIO', 'CARDIO', 'BEGINNER', '动感单车', '通过骑行训练心肺与下肢耐力。', '调整座高；保持踩踏平稳；逐渐调整阻力', 625
    UNION ALL SELECT '户外骑行', 'CARDIO', 'CARDIO', 'BEGINNER', '自行车', '户外骑行耐力训练。', '佩戴头盔；选择安全路线；保持适当车距', 630
    UNION ALL SELECT '椭圆机', 'CARDIO', 'CARDIO', 'BEGINNER', '椭圆机', '利用联动踏板进行全身有氧运动。', '双脚踩稳；保持躯干稳定；从低阻力开始', 635
    UNION ALL SELECT '坐姿划船机有氧', 'CARDIO', 'CARDIO', 'INTERMEDIATE', '划船机', '通过腿部推蹬与拉桨连续运动。', '先蹬腿再拉手；保持背部中立；按节奏还原', 640
    UNION ALL SELECT '楼梯机登阶', 'CARDIO', 'CARDIO', 'INTERMEDIATE', '楼梯机', '连续登阶训练心肺及下肢耐力。', '脚掌踩稳；保持平衡；调至舒适速度', 645
    UNION ALL SELECT '自由泳', 'CARDIO', 'CARDIO', 'INTERMEDIATE', '泳池', '连续游泳训练心肺耐力。', '在具备安全条件的泳池练习；保持呼吸节奏；按能力休息', 650
    UNION ALL SELECT '低冲击开合步', 'CARDIO', 'CARDIO', 'BEGINNER', '自重', '以交替迈步代替跳跃的有氧动作。', '左右交替迈步；保持膝盖方向稳定；控制节奏', 655
    UNION ALL SELECT '波比跳', 'CARDIO', 'CARDIO', 'ADVANCED', '自重', '结合蹲起、支撑与起身的全身间歇动作。', '先掌握基础变式；保持躯干稳定；按体能控制节奏', 660
    UNION ALL SELECT '间歇跑', 'CARDIO', 'CARDIO', 'INTERMEDIATE', '跑步机或跑道', '交替进行较快和恢复速度的跑步。', '先热身；恢复段降低速度；根据体能设置间隔', 665
) AS seed
LEFT JOIN training_exercise AS existing ON existing.name = seed.name
WHERE existing.id IS NULL
ORDER BY seed.sort_order;
COMMIT;

