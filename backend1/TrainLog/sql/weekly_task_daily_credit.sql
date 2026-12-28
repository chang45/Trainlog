-- 旧库一次性修正：同一用户、同一天、同一训练类型只计一个周任务。
-- 优先保留具体训练项目完成项；同等条件保留编号较小的完成项。
-- 仅移除重复完成关联，训练记录及计划均不删除；可重复执行。
-- 已有数据库升级时，请先备份，然后停止旧版后端再执行本脚本。
DELETE duplicate_completion
FROM weekly_task_completion duplicate_completion
JOIN training_record duplicate_record ON duplicate_record.id = duplicate_completion.record_id
JOIN weekly_training_task duplicate_task ON duplicate_task.id = duplicate_completion.task_id
JOIN training_record retained_record
  ON retained_record.user_id = duplicate_record.user_id
 AND retained_record.training_date = duplicate_record.training_date
 AND retained_record.type = duplicate_record.type
JOIN weekly_task_completion retained_completion ON retained_completion.record_id = retained_record.id
JOIN weekly_training_task retained_task ON retained_task.id = retained_completion.task_id
WHERE (retained_task.type IS NOT NULL AND duplicate_task.type IS NULL)
   OR ((retained_task.type IS NULL) = (duplicate_task.type IS NULL)
       AND retained_completion.task_id < duplicate_completion.task_id);
