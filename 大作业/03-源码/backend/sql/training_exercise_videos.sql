-- 为内置动作设置OSS 教学动画及封面。可安全重跑，替换原 B 站视频链接。
SET NAMES utf8mb4;

UPDATE training_exercise AS exercise
JOIN (
    SELECT '杠铃卧推' AS exercise_name, 'CHEST' AS muscle_group, 'benchPress' AS animation
    UNION ALL SELECT '哑铃飞鸟', 'CHEST', 'dumbbellFly'
    UNION ALL SELECT '上斜卧推', 'CHEST', 'inclinePress'
    UNION ALL SELECT '俯卧撑', 'CHEST', 'pushUp'
    UNION ALL SELECT '引体向上', 'BACK', 'pullUp'
    UNION ALL SELECT '杠铃划船', 'BACK', 'barbellRow'
    UNION ALL SELECT '高位下拉', 'BACK', 'latPulldown'
    UNION ALL SELECT '硬拉', 'BACK', 'deadlift'
    UNION ALL SELECT '深蹲', 'LEG', 'squat'
    UNION ALL SELECT '腿举', 'LEG', 'legPress'
    UNION ALL SELECT '箭步蹲', 'LEG', 'lunge'
    UNION ALL SELECT '罗马尼亚硬拉', 'LEG', 'rdl'
    UNION ALL SELECT '站姿推举', 'SHOULDER', 'overheadPress'
    UNION ALL SELECT '侧平举', 'SHOULDER', 'lateralRaise'
    UNION ALL SELECT '面拉', 'SHOULDER', 'facePull'
    UNION ALL SELECT '哑铃弯举', 'ARM', 'curl'
    UNION ALL SELECT '绳索臂屈伸', 'ARM', 'pushdown'
    UNION ALL SELECT '平板支撑', 'CORE', 'plank'
    UNION ALL SELECT '卷腹', 'CORE', 'crunch'
    UNION ALL SELECT '跑步机慢跑', 'CARDIO', 'jog'
    UNION ALL SELECT '跳绳', 'CARDIO', 'jumpRope'
) AS video ON video.exercise_name = exercise.name AND video.muscle_group = exercise.muscle_group
SET exercise.video_url = CONCAT('https://lzzzc.oss-cn-beijing.aliyuncs.com/exercise-videos/0e2c52cbcfcb/', video.animation, '.mp4'),
    exercise.cover_url = CONCAT('https://lzzzc.oss-cn-beijing.aliyuncs.com/exercise-videos/0e2c52cbcfcb/', video.animation, '.jpg')
WHERE exercise.video_url IS NULL
   OR TRIM(exercise.video_url) = ''
   OR LOWER(TRIM(exercise.video_url)) REGEXP
      '^https?://([a-z0-9-]+[.])*(bilibili[.]com|bilibili[.]tv|b23[.]tv|bili2233[.]cn)[.]?([:/?#]|$)';
