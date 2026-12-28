-- 为已有动作库补充 21 个动作。按名称和肌群去重，保留已配置的动作资料和视频。
SET NAMES utf8mb4;

INSERT INTO training_exercise
    (name, muscle_group, category, difficulty, equipment, description, tips, video_url, cover_url, sort_order)
SELECT seed.name, seed.muscle_group,
       CASE WHEN seed.muscle_group = 'CARDIO' THEN 'CARDIO' ELSE 'STRENGTH' END,
       seed.difficulty, seed.equipment, seed.description, seed.tips,
       CONCAT('https://lzzzc.oss-cn-beijing.aliyuncs.com/exercise-videos/0e2c52cbcfcb/', seed.animation, '.mp4'),
       CONCAT('https://lzzzc.oss-cn-beijing.aliyuncs.com/exercise-videos/0e2c52cbcfcb/', seed.animation, '.jpg'), seed.sort_order
FROM (
    SELECT '哑铃卧推' AS name, 'CHEST' AS muscle_group, 'BEGINNER' AS difficulty, '哑铃、平凳' AS equipment,
           '仰卧在平凳上，用双手分别推起哑铃，锻炼胸大肌和肱三头肌。' AS description,
           '双脚踩稳，肩胛贴住凳面；下放时让手腕保持在肘部上方；双手同时向上推，顶端避免碰撞哑铃' AS tips,
           12 AS sort_order, 'dbPress' AS animation
    UNION ALL SELECT '跪姿俯卧撑', 'CHEST', 'BEGINNER', '自重',
           '用膝盖支撑身体，减轻上肢负荷，练习俯卧撑的推起和下放。',
           '双手撑地，略宽于肩；从头到膝保持一条直线；屈肘让胸口靠近地面，再把身体整体推起',
           42, 'kneePushUp'
    UNION ALL SELECT '双杠臂屈伸', 'CHEST', 'ADVANCED', '双杠',
           '在双杠上略微前倾，屈伸手臂，主要锻炼胸大肌和肱三头肌。',
           '双手稳握双杠，肩膀远离耳朵；屈肘缓慢下降到肩部舒适的深度；掌根向下推，避免摆腿借力',
           44, 'chestDip'
    UNION ALL SELECT '单臂哑铃划船', 'BACK', 'BEGINNER', '哑铃、平凳',
           '单手和同侧膝盖撑在凳上，另一手将哑铃拉向腰侧，分别训练左右背部。',
           '支撑侧手掌压稳凳面；肘部贴近躯干，朝髋部方向拉；缓慢放低哑铃，保持躯干稳定；左右两侧交替练习',
           62, 'singleRow'
    UNION ALL SELECT '坐姿绳索划船', 'BACK', 'BEGINNER', '坐姿划船器',
           '坐姿将低位绳索手柄拉向腹部，锻炼背阔肌和肩胛骨之间的肌群。',
           '双脚蹬稳踏板，膝盖微屈；肘部向后拉，肩胛自然靠拢；缓慢送回手柄，避免上身前后摇摆',
           64, 'seatedRow'
    UNION ALL SELECT '罗马椅挺身', 'BACK', 'INTERMEDIATE', '罗马椅',
           '利用罗马椅固定双腿，以髋部为支点抬起躯干，锻炼臀部、腿后侧和背部。',
           '支撑垫上沿放在髋部折痕下方；双臂交叉，保持背部自然平直；从髋部前倾，再伸髋回到身体成直线的位置',
           82, 'backExtension'
    UNION ALL SELECT '高脚杯深蹲', 'LEG', 'BEGINNER', '哑铃',
           '双手把一只哑铃抱在胸前下蹲，训练大腿前侧和臀部。',
           '双脚踩稳，脚尖略向外；哑铃贴近胸口，屈髋屈膝下蹲；膝盖朝向脚尖，脚掌均匀发力站起',
           92, 'gobletSquat'
    UNION ALL SELECT '坐姿腿屈伸', 'LEG', 'BEGINNER', '腿屈伸机',
           '坐在器械上伸直膝盖抬起滚垫，集中锻炼股四头肌。',
           '调整座椅，让膝关节对准转轴；滚垫贴在脚踝上方；保持臀部贴紧坐垫，伸膝抬起后慢慢还原',
           102, 'legExtension'
    UNION ALL SELECT '俯卧腿弯举', 'LEG', 'BEGINNER', '腿弯举机',
           '俯卧屈膝，把滚垫向臀部方向勾起，重点训练大腿后侧。',
           '膝关节对准器械转轴；滚垫贴住脚踝后侧上方；髋部贴住垫面，屈膝后控制回落',
           104, 'legCurl'
    UNION ALL SELECT '哑铃臀桥', 'LEG', 'BEGINNER', '哑铃、瑜伽垫',
           '仰卧屈膝，将哑铃放在髋部，伸髋抬起骨盆，主要锻炼臀大肌。',
           '双脚与髋同宽，双手扶稳哑铃；脚掌压地，把髋部抬到肩、髋、膝大致成一直线；顶端收紧臀部，避免腰部过度后仰',
           122, 'dbBridge'
    UNION ALL SELECT '坐姿哑铃推举', 'SHOULDER', 'INTERMEDIATE', '哑铃、靠背凳',
           '坐姿从肩部两侧向上推起哑铃，训练三角肌和肱三头肌。',
           '双脚踩稳，背部贴住靠背；肘部略在身体前方，手腕对齐肘部；双手平稳推起，再慢慢降到肩部两侧',
           132, 'seatedPress'
    UNION ALL SELECT '哑铃前平举', 'SHOULDER', 'BEGINNER', '哑铃',
           '双手同时把哑铃从大腿前方向前抬起，重点锻炼三角肌前束。',
           '手肘保持微屈；抬至接近肩高，肩膀放松；缓慢下放，避免后仰借力',
           142, 'frontRaise'
    UNION ALL SELECT '俯身哑铃反向飞鸟', 'SHOULDER', 'INTERMEDIATE', '哑铃',
           '俯身向两侧打开手臂，训练三角肌后束和上背部。',
           '屈髋俯身，背部保持平直；肘部略弯，向两侧展开手臂；控制哑铃沿原路回落，躯干保持稳定',
           152, 'reverseFly'
    UNION ALL SELECT '交替锤式弯举', 'ARM', 'BEGINNER', '哑铃',
           '掌心相对，左右手交替弯举哑铃，锻炼肱肌、肱桡肌和肱二头肌。',
           '拇指朝上，手腕保持平直；上臂靠近身体，单侧屈肘举起；控制下放，再换另一侧',
           162, 'hammerCurl'
    UNION ALL SELECT '杠铃弯举', 'ARM', 'BEGINNER', '杠铃',
           '双手掌心向上握杠，同时屈肘把杠铃举向肩部，重点锻炼肱二头肌。',
           '双手约与肩同宽；肘部留在身体两侧，手腕保持平直；缓慢下放杠铃，避免腰背摆动',
           164, 'barCurl'
    UNION ALL SELECT '俯身哑铃臂屈伸', 'ARM', 'INTERMEDIATE', '哑铃、平凳',
           '单侧支撑在平凳上，向后伸直持铃手臂，集中锻炼肱三头肌。',
           '支撑手和同侧膝盖压稳凳面；持铃侧上臂贴近躯干，固定肘部位置；伸肘向后推，再屈肘还原；换侧重复',
           172, 'kickback'
    UNION ALL SELECT '死虫式', 'CORE', 'BEGINNER', '瑜伽垫',
           '仰卧交替伸展对侧手脚，在四肢移动时维持躯干稳定。',
           '双手朝上，髋膝屈曲约九十度；呼气时伸展一侧手臂和对侧腿；腰背保持稳定，回到起点再换侧',
           182, 'deadBug'
    UNION ALL SELECT '仰卧举腿', 'CORE', 'INTERMEDIATE', '瑜伽垫',
           '仰卧同时抬起双腿，训练腹部稳定性和髋屈肌的控制能力。',
           '双手放在身体两侧；收紧腹部，双腿并拢抬起；缓慢放低双腿，在腰部即将拱起前停下',
           192, 'legRaise'
    UNION ALL SELECT '俄罗斯转体', 'CORE', 'INTERMEDIATE', '瑜伽垫',
           '屈膝坐姿下左右转动上半身，训练腹斜肌和躯干旋转控制。',
           '双脚跟着地，上身略向后倾；双手合拢放在胸前；胸廓带动双手转向两侧，骨盆保持稳定',
           194, 'twist'
    UNION ALL SELECT '登山跑', 'CARDIO', 'INTERMEDIATE', '自重',
           '从直臂支撑开始，左右交替向胸前提膝，兼顾心肺和核心训练。',
           '手掌撑在肩部下方；双脚交替蹬地提膝；保持髋部稳定，动作熟练后再逐渐加快速度',
           212, 'climber'
    UNION ALL SELECT '开合跳', 'CARDIO', 'BEGINNER', '自重',
           '跳开双脚的同时举起双臂，再跳回并脚站姿，练习全身协调和心肺耐力。',
           '双脚并拢，手臂自然垂下；向两侧跳开，双臂从侧面上举；落地时膝盖微屈，跳回起点时双臂放下',
           214, 'jumpingJack'
) AS seed
LEFT JOIN training_exercise AS existing
    ON existing.name = seed.name AND existing.muscle_group = seed.muscle_group
WHERE existing.id IS NULL
ORDER BY seed.sort_order;
