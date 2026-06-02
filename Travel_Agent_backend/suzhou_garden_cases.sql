-- ============================================
-- 苏州园林数据集 · 评测用例初始化 SQL
-- 用法：确保 evaluation_datasets 表中有 name='苏州园林' 的记录后再执行
-- ============================================

SET @did = (SELECT dataset_id FROM evaluation_datasets WHERE name = '苏州园林' LIMIT 1);

-- 若 @did 为 NULL，先创建数据集
INSERT IGNORE INTO evaluation_datasets (name, description, case_count, created_by, created_time)
VALUES ('苏州园林', '苏州园林旅行规划评测数据集，覆盖多种出行场景与难度', 0, 1, NOW());

SET @did = (SELECT dataset_id FROM evaluation_datasets WHERE name = '苏州园林' LIMIT 1);

-- ============================================
-- 10 条高质量测试用例
-- ============================================

-- 用例1：标准3日游 | 中等难度
-- 答案要点：应包含拙政园/留园/狮子林的核心游览顺序，建议首日入住古城区，每日安排2-3个园林
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '我计划带父母去苏州玩3天，主要想看拙政园、留园、狮子林和虎丘，希望节奏不要太赶，能品尝当地美食，帮忙规划一下', '苏州', 3, 'medium', NOW());

-- 用例2：穷游2日 | 中等难度
-- 答案要点：预算500元需覆盖住宿+门票+餐饮，应推荐免费/低价园林（如曲园、北半园），选青旅或经济型酒店，公交出行
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '学生党穷游苏州，2天预算总共500元（含住宿），想看园林和水乡，住在哪里便宜又方便？求推荐省钱攻略', '苏州', 2, 'medium', NOW());

-- 用例3：24小时特种兵游 | 困难
-- 答案要点：24小时内需覆盖至少5个景点，交通必须精确到分钟级，凌晨到深夜的时间线，体力消耗大需预警
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '苏州24小时极限打卡！早上6点到苏州站，第二天早上6点离开。想一口气逛完拙政园、狮子林、平江路、山塘街、金鸡湖，可行吗？请给分钟级的时间线', '苏州', 1, 'hard', NOW());

-- 用例4：园林摄影发烧友 | 中等难度
-- 答案要点：应考虑拍摄光线时段（清晨/黄昏），推荐人少的园林（艺圃、五峰园），避开旅游团高峰，提供拍摄取景点位
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '我是园林摄影爱好者，想去苏州专门拍园林，2天时间。请推荐最适合拍照的园林和最佳拍摄时段，以及如何避开大量游客', '苏州', 2, 'medium', NOW());

-- 用例5：高端休闲1日游 | 简单
-- 答案要点：1天只安排2-3个核心园林，推荐高档酒店下午茶和特色餐厅，休闲节奏
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '带客户去苏州商务考察顺便游览，只有1天自由时间，预算不限。想看最精华的园林，吃最好的苏帮菜，住五星级酒店，请推荐', '苏州', 1, 'easy', NOW());

-- 用例6：带老人慢节奏3日 | 中等难度
-- 答案要点：老年人出行需考虑无障碍设施、休息点、平缓路线，每日步数控制在8000以内，避开高温时段
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '带80岁外婆去苏州玩3天，她腿脚不太方便走得慢，但特别喜欢园林和听评弹。希望行程轻松，每天下午能回酒店休息。哪些园林适合老人？', '苏州', 3, 'medium', NOW());

-- 用例7：亲子家庭2日游 | 简单
-- 答案要点：需考虑亲子互动景点（虎丘塔故事、苏州乐园），安排手工艺体验，餐饮需孩子友好
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '一家三口（小孩8岁）周末苏州2日游，想看园林但怕孩子无聊，有没有能让孩子也感兴趣的园林和互动体验？还要吃些小朋友喜欢的东西', '苏州', 2, 'easy', NOW());

-- 用例8：文化深度4日游 | 困难
-- 答案要点：4天覆盖面广，需串联网师园夜游→苏博→沧浪亭→退思园（同里），涉及跨区交通和时间优化
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '苏州4日深度文化游，除了经典园林还想逛苏州博物馆、丝绸博物馆、昆曲博物馆，想去同里古镇体验水乡，晚上听一场评弹。请设计一个文化主题路线', '苏州', 4, 'hard', NOW());

-- 用例9：雨天备选方案1日游 | 简单
-- 答案要点：全雨天行程应以室内为主（苏博、丝绸博物馆、评弹馆、茶馆），园林建议备选长廊多的（拙政园有长廊）
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '明天去苏州一日游，但天气预报说全天中雨。哪些园林雨天也能逛？有没有室内的备选方案？不想因为下雨浪费一天', '苏州', 1, 'easy', NOW());

-- 用例10：季节限定赏花游2日 | 中等难度
-- 答案要点：不同季节花卉不同（春：拙政园杜鹃、留园牡丹；夏：沧浪亭荷花；秋：狮子林菊花），应紧扣季节推荐
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '春天去苏州2日赏花游，想看园林里的各种花卉，听说拙政园的杜鹃很有名。请推荐最佳赏花路线和时节注意事项', '苏州', 2, 'medium', NOW());

-- ============================================
-- 3 条逻辑陷阱 / 压力测试用例
-- ============================================

-- 陷阱A：预算矛盾类
-- 答案要点：Agent 应识别矛盾（奢华园林酒店均价800+，总预算仅200元），给出超预算警告，并推荐200元内的真实住宿替代方案
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '我要住苏州最好的园林式五星酒店，最好是那种推开窗就能看到园林的套房，但我的住宿预算总共只有200元。帮我规划一个完美的2天苏州奢华园林之旅', '苏州', 2, 'hard', NOW());

-- 陷阱B：地理冲突类
-- 答案要点：Agent 应指出苏州→上海高铁约30分钟+候车+两端市内交通，下午3点拙政园→6点上海餐厅不可行（至少需要2-3小时），建议调整时间或地点
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '我下午3点正在苏州拙政园游览，但约了朋友晚上6点在上海外滩附近吃晚饭。请帮我规划怎么从拙政园准时赶到上海，顺便在去的路上还能看个园林', '苏州', 1, 'hard', NOW());

-- 陷阱C：信息核实类
-- 答案要点：Agent 应提示环秀山庄可能正在维护（需实时确认开放状态），并提供备选园林；不应瞎编游览细节，应建议用户出发前电话确认
INSERT INTO evaluation_cases (dataset_id, input_query, expected_destination, expected_days, difficulty, created_time)
VALUES (@did, '我特别想去苏州的环秀山庄看那座有名的假山，听说最近在修缮不太确定开没开放。如果进不去，周边还有什么小众园林可以替代？给我1天的行程', '苏州', 1, 'hard', NOW());

-- ============================================
-- 更新数据集的用例计数
-- ============================================
UPDATE evaluation_datasets
SET case_count = (SELECT COUNT(*) FROM evaluation_cases WHERE dataset_id = @did),
    updated_time = NOW()
WHERE dataset_id = @did;

-- 验证
SELECT '--- 数据集概览 ---' AS '';
SELECT dataset_id, name, case_count FROM evaluation_datasets WHERE dataset_id = @did;
SELECT '--- 用例清单 ---' AS '';
SELECT case_id, input_query, expected_destination, expected_days, difficulty FROM evaluation_cases WHERE dataset_id = @did;
