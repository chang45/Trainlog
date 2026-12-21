-- 升级已有动作库，仅迁移本批已上传的文件。自定义地址和已迁移的记录保持原样。
SET NAMES utf8mb4;
SET @oss_root = 'https://lzzzc.oss-cn-beijing.aliyuncs.com/exercise-videos/0e2c52cbcfcb/';
SET @media_names = '^/exercise-videos/(backExtension|barCurl|barbellRow|benchPress|chestDip|climber|crunch|curl|dbBridge|dbPress|deadBug|deadlift|dumbbellFly|facePull|frontRaise|gobletSquat|hammerCurl|inclinePress|jog|jumpRope|jumpingJack|kickback|kneePushUp|latPulldown|lateralRaise|legCurl|legExtension|legPress|legRaise|lunge|overheadPress|plank|pullUp|pushUp|pushdown|rdl|reverseFly|seatedPress|seatedRow|singleRow|squat|squatAngles|twist)[.]';

START TRANSACTION;
UPDATE training_exercise
SET video_url = CONCAT(@oss_root, SUBSTRING_INDEX(video_url, '/', -1))
WHERE BINARY video_url REGEXP CONCAT(@media_names, 'mp4$');

UPDATE training_exercise
SET cover_url = CONCAT(@oss_root, SUBSTRING_INDEX(cover_url, '/', -1))
WHERE BINARY cover_url REGEXP CONCAT(@media_names, 'jpg$');
COMMIT;
