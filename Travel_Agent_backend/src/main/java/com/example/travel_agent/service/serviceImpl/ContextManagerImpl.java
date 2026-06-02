package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.service.ContextManager;
import com.example.travel_agent.service.LlmPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ContextManagerImpl implements ContextManager {

    @Value("${travel.context.max-session-history-tokens:1500}")
    private int maxSessionHistoryTokens;

    @Value("${travel.context.summary-trigger-tokens:1200}")
    private int summaryTriggerTokens;

    @Value("${travel.context.max-reply-tokens:200}")
    private int maxReplyTokens;

    private final LlmPlanService llmPlanService;

    // 缓存每个会话的摘要，key = sessionId
    private final ConcurrentHashMap<String, String> summaryCache = new ConcurrentHashMap<>();

    @Autowired
    public ContextManagerImpl(LlmPlanService llmPlanService) {
        this.llmPlanService = llmPlanService;
    }

    @Override
    public int estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        int tokens = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN) {
                tokens += 1;
            } else if (Character.isWhitespace(c)) {
                // whitespace作为分隔符计入
            } else if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9') {
                // 英文/数字按单词计，粗略近似
            }
        }
        // 对于非中文文本，统计英文单词数
        String[] words = text.split("[\\s，。！？、；：“”‘’（）《》\\[\\]【】]+");
        int nonChineseTokens = 0;
        for (String word : words) {
            boolean hasChinese = false;
            for (int i = 0; i < word.length(); i++) {
                if (Character.UnicodeScript.of(word.charAt(i)) == Character.UnicodeScript.HAN) {
                    hasChinese = true;
                    break;
                }
            }
            if (!hasChinese && !word.isEmpty()) {
                nonChineseTokens++;
            }
        }
        tokens += nonChineseTokens;
        return Math.max(tokens, 1);
    }

    @Override
    public String buildSessionHistory(List<PlanTask> sessionTasks, String currentTaskId, Integer userId) {
        if (sessionTasks == null || sessionTasks.isEmpty()) return null;

        // 过滤：排除当前任务、无finalPlan的任务
        List<PlanTask> completedTasks = sessionTasks.stream()
                .filter(t -> t.getFinalPlan() != null && !t.getTaskId().equals(currentTaskId))
                .filter(t -> "completed".equals(t.getStatus()))
                .collect(Collectors.toList());

        if (completedTasks.isEmpty()) return null;

        // 计算每条记录(query+reply)的token数
        List<Map.Entry<PlanTask, Integer>> entriesWithTokens = new ArrayList<>();
        for (PlanTask task : completedTasks) {
            int queryTokens = estimateTokens(task.getInputQuery());
            int replyTokens = estimateTokens(task.getFinalPlan());
            entriesWithTokens.add(new LinkedHashMap.SimpleEntry<>(task, queryTokens + replyTokens));
        }

        // 从最近到最早构建滑动窗口
        int totalTokens = 0;
        int keptCount = 0;
        int omittedCount = 0;
        StringBuilder recentSection = new StringBuilder();
        List<PlanTask> toSummarize = new ArrayList<>();

        for (int i = entriesWithTokens.size() - 1; i >= 0; i--) {
            Map.Entry<PlanTask, Integer> entry = entriesWithTokens.get(i);
            int pairTokens = Math.min(entry.getValue(), maxReplyTokens * 2);
            if (totalTokens + pairTokens > maxSessionHistoryTokens) {
                toSummarize.add(0, entry.getKey());
                omittedCount++;
            } else {
                totalTokens += pairTokens;
                keptCount++;
                // 格式化为最近对话
                String query = entry.getKey().getInputQuery();
                String reply = entry.getKey().getFinalPlan();
                if (reply != null && estimateTokens(reply) > maxReplyTokens) {
                    reply = truncateByTokens(reply, maxReplyTokens) + "...";
                }

                StringBuilder entryBlock = new StringBuilder();
                entryBlock.insert(0, "\n助手：[规划结果] " + (reply != null ? reply : ""))
                        .insert(0, "\n用户：" + (query != null ? query : ""));
                recentSection.insert(0, entryBlock.toString());
            }
        }

        // 如果有被省略的条目，生成摘要
        String summary = null;
        if (!toSummarize.isEmpty() && userId != null) {
            String sessionId = toSummarize.get(0).getSessionId();
            summary = summaryCache.get(sessionId);
            if (summary == null) {
                summary = generateSummary(toSummarize);
                if (summary != null) {
                    summaryCache.put(sessionId, summary);
                }
            }
        }

        StringBuilder result = new StringBuilder();
        result.append("\n## 对话历史（短期记忆）\n");

        if (summary != null && !summary.isEmpty()) {
            result.append("【历史摘要】").append(summary).append("\n");
            if (!recentSection.toString().isEmpty()) {
                result.append("\n【最近对话】");
            }
        }
        result.append(recentSection);

        if (omittedCount > 0) {
            result.append("\n（已省略 ").append(omittedCount).append(" 轮更早的对话以控制上下文长度）\n");
        }

        return result.toString();
    }

    private String generateSummary(List<PlanTask> olderTasks) {
        if (olderTasks.isEmpty()) return null;
        StringBuilder input = new StringBuilder();
        input.append("请用中文简洁总结以下历史旅行规划对话的核心信息，控制在200字以内。");
        input.append("重点保留：目的地城市、用户偏好（如景点类型、节奏、避开项）、同行人、预算等信息。\n\n");

        for (PlanTask t : olderTasks) {
            input.append("用户需求：").append(t.getInputQuery()).append("\n");
            if (t.getFinalPlan() != null) {
                String shortPlan = truncateByTokens(t.getFinalPlan(), 400);
                input.append("规划结果：").append(shortPlan).append("\n\n");
            }
        }

        try {
            return llmPlanService.generateGeneralReply(input.toString());
        } catch (Exception e) {
            // 摘要生成失败时降级为简单截断
            if (!olderTasks.isEmpty()) {
                PlanTask first = olderTasks.get(0);
                return "历史对话涉及目的地：" + (first.getInputQuery() != null ?
                        first.getInputQuery().substring(0, Math.min(first.getInputQuery().length(), 50)) : "未知");
            }
            return "（历史对话摘要不可用）";
        }
    }

    private String truncateByTokens(String text, int maxTokens) {
        if (text == null || text.isEmpty()) return "";
        int tokens = 0;
        int charIdx = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN) {
                tokens++;
            } else if (!Character.isWhitespace(c)) {
                // 不计空白，每4个ASCII字符 ≈ 1 token
                if (tokens * 4 < charIdx) tokens++;
            }
            charIdx++;
            if (tokens >= maxTokens) return text.substring(0, i + 1);
        }
        return text;
    }
}
