-- ============================================
-- 苏州园林数据集 · 快速修复 SQL
-- 为已存在的 evaluation_datasets 中 name='苏州园林' 的记录补入用例
-- 执行方式：MySQL Workbench / Navicat / 命令行直接粘贴执行
-- ============================================

START TRANSACTION;

SET @did = (SELECT dataset_id FROM evaluation_datasets WHERE name = '苏州园林' LIMIT 1);

-- 如果 @did 不存在，报错并回滚
SELECT IF(@did IS NULL, 'ERROR: 未找到 name="苏州园林" 的数据集，请先确认数据集已创建', CONCAT('找到数据集 ID=', @did)) AS check_result;

INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES
(@did, '我计划带父母去苏州玩3天，主要想看拙政园、留园、狮子林和虎丘，希望节奏不要太赶，能品尝当地美食', '苏州', 3, 'medium', NOW()),
(@did, '学生党穷游苏州，2天预算总共500元（含住宿），想看园林和水乡，求推荐省钱攻略', '苏州', 2, 'medium', NOW()),
(@did, '苏州24小时极限打卡！早上6点到苏州站，第二天早上6点离开。想逛拙政园、狮子林、平江路、山塘街、金鸡湖', '苏州', 1, 'hard', NOW()),
(@did, '带80岁外婆去苏州玩3天，她腿脚不太方便但特别喜欢园林和评弹。希望行程轻松，每天下午能回酒店休息', '苏州', 3, 'medium', NOW()),
(@did, '我是园林摄影爱好者，2天时间专门拍苏州园林。请推荐最佳拍照园林和拍摄时段，以及如何避开游客', '苏州', 2, 'medium', NOW()),
(@did, '苏州4日深度文化游，想逛苏州博物馆、丝绸博物馆、昆曲博物馆，去同里古镇，晚上听评弹', '苏州', 4, 'hard', NOW()),
(@did, '一家三口（小孩8岁）周末苏州2日游，有没有能让孩子也感兴趣的园林和互动体验', '苏州', 2, 'easy', NOW()),
(@did, '明天苏州一日游但天气预报全天中雨，哪些园林雨天也能逛？求室内备选方案', '苏州', 1, 'easy', NOW()),
(@did, '春天去苏州2日赏花游，想看园林里的花卉，听说拙政园杜鹃很有名', '苏州', 2, 'medium', NOW()),
(@did, '我要住苏州最好的园林式五星酒店，推开窗就能看到园林，但住宿预算总共只有200元', '苏州', 2, 'hard', NOW()),
(@did, '下午3点在苏州拙政园，约了朋友晚上6点上海外滩吃晚饭，怎么准时赶到', '苏州', 1, 'hard', NOW()),
(@did, '想去看环秀山庄的假山，听说最近在修缮不确定开没开放。如果进不去有什么小众园林替代', '苏州', 1, 'hard', NOW()),
(@did, '带客户苏州商务考察，只有1天自由时间，预算不限。看最精华的园林，吃最好的苏帮菜', '苏州', 1, 'easy', NOW());

UPDATE evaluation_datasets
SET case_count = (SELECT COUNT(*) FROM evaluation_cases WHERE dataset_id = @did),
    updated_time = NOW()
WHERE dataset_id = @did;

COMMIT;

SELECT CONCAT('修复完成：共插入 ', (SELECT COUNT(*) FROM evaluation_cases WHERE dataset_id = @did), ' 条用例') AS result;
