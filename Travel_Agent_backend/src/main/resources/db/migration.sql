-- 添加全文索引（MySQL 8.0 ngram parser 支持中文分词）
-- 如果索引已存在会报错，可忽略
ALTER TABLE knowledge_items ADD FULLTEXT INDEX ft_knowledge (title, content) WITH PARSER ngram;

-- 为 source_type 添加普通索引加速筛选
ALTER TABLE knowledge_items ADD INDEX idx_source_type (source_type);

-- 为 source_url 添加索引加速去重查询
ALTER TABLE knowledge_items ADD INDEX idx_source_url (user_id, source_url);
