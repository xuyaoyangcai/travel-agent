package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.dto.AgentPlanRequest;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.po.User;
import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.service.AgentService;
import com.example.travel_agent.service.ContextManager;
import com.example.travel_agent.service.ConversationService;
import com.example.travel_agent.service.KnowledgeService;
import com.example.travel_agent.service.LlmPlanService;
import com.example.travel_agent.service.PlanTaskService;
import com.example.travel_agent.service.RagService;
import com.example.travel_agent.service.SkillService;
import com.example.travel_agent.service.react.ReActLoop;
import com.example.travel_agent.service.react.ReActLoop.ReActResult;
import com.example.travel_agent.util.TokenUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ReAct Agent 服务实现
 * 标准 ReAct 架构：Thought → Action → Observation 多轮推理循环
 * LLM 自主决定是否需要调用工具、调用哪个工具、传入什么参数
 */
@Service("reActAgentService")
public class ReActAgentServiceImpl implements AgentService {

    private final PlanTaskService planTaskService;
    private final ConversationService conversationService;
    private final SkillService skillService;
    private final KnowledgeService knowledgeService;
    private final PlanTaskRepository planTaskRepository;
    private final ContextManager contextManager;
    private final RagService ragService;
    private final ReActLoop reActLoop;
    private final TokenUtil tokenUtil;
    private final ObjectMapper objectMapper;

    @Autowired
    public ReActAgentServiceImpl(PlanTaskService planTaskService,
                                 ConversationService conversationService,
                                 SkillService skillService,
                                 KnowledgeService knowledgeService,
                                 PlanTaskRepository planTaskRepository,
                                 ContextManager contextManager,
                                 RagService ragService,
                                 ReActLoop reActLoop,
                                 TokenUtil tokenUtil,
                                 ObjectMapper objectMapper) {
        this.planTaskService = planTaskService;
        this.conversationService = conversationService;
        this.skillService = skillService;
        this.knowledgeService = knowledgeService;
        this.planTaskRepository = planTaskRepository;
        this.contextManager = contextManager;
        this.ragService = ragService;
        this.reActLoop = reActLoop;
        this.tokenUtil = tokenUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    public Map<String, Object> createPlan(User user, AgentPlanRequest request) {
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        if (request == null || request.getQuery() == null || request.getQuery().trim().isEmpty()) {
            throw new RuntimeException("旅行需求不能为空");
        }
        // 自动创建/更新会话记录
        String conversationName = request.getQuery().trim();
        if (conversationName.length() > 30) {
            conversationName = conversationName.substring(0, 30) + "...";
        }
        conversationService.getOrCreateConversation(user.getId(), request.getSessionId(), conversationName);
        PlanTask task = planTaskService.createTask(user.getId(), request.getSessionId(), request.getQuery());

        // RAG 开关
        boolean ragEnabled = request.getRagEnabled() == null || request.getRagEnabled();
        task.setRagEnabled(ragEnabled);
        planTaskRepository.save(task);

        // 附加技能
        List<Long> effectiveSkillIds = request.getSkillIds();
        if (effectiveSkillIds == null) {
            effectiveSkillIds = skillService.getSessionSkillIds(task.getSessionId(), user.getId());
        } else {
            skillService.saveSessionSkillIds(task.getSessionId(), effectiveSkillIds, user.getId());
        }
        if (effectiveSkillIds != null) {
            for (Long skillId : effectiveSkillIds) {
                try {
                    skillService.attachSkill(task.getTaskId(), skillId, user.getId());
                } catch (RuntimeException ignored) {
                }
            }
        }

        // 附加知识
        List<Long> effectiveKnowledgeIds = request.getKnowledgeIds();
        if (effectiveKnowledgeIds == null) {
            effectiveKnowledgeIds = knowledgeService.getSessionKnowledgeIds(task.getSessionId(), user.getId());
        } else {
            knowledgeService.saveSessionKnowledgeIds(task.getSessionId(), effectiveKnowledgeIds, user.getId());
        }
        attachKnowledge(task, effectiveKnowledgeIds, user.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("task_id", task.getTaskId());
        result.put("status", task.getStatus());
        result.put("agent_mode", "react");
        return result;
    }

    @Override
    public SseEmitter subscribePlanStream(String taskId, String token) {
        SseEmitter emitter = new SseEmitter(8 * 60 * 1000L);
        if (token == null || !tokenUtil.verifyToken(token)) {
            sendAndComplete(emitter, "error", data("error", "无效的token"));
            return emitter;
        }

        User user = tokenUtil.getUser(token);
        PlanTask task;
        try {
            task = planTaskService.getTask(taskId);
        } catch (RuntimeException e) {
            sendAndComplete(emitter, "error", data("error", "任务不存在或无权限"));
            return emitter;
        }

        if (user == null || !task.getUserId().equals(user.getId())) {
            sendAndComplete(emitter, "error", data("error", "任务不存在或无权限"));
            return emitter;
        }

        if ("completed".equals(task.getStatus())) {
            Map<String, Object> finalData = data("finalPlan", task.getFinalPlan());
            finalData.put("totalSteps", task.getTotalSteps());
            finalData.put("totalTokens", task.getTotalTokens());
            sendAndComplete(emitter, "final", finalData);
            return emitter;
        }
        if ("failed".equals(task.getStatus()) || "interrupted".equals(task.getStatus())) {
            sendAndComplete(emitter, "error", data("error", task.getErrorMessage()));
            return emitter;
        }
        if ("running".equals(task.getStatus())) {
            sendAndComplete(emitter, "error", data("error", "任务正在执行中，请稍后查看规划详情"));
            return emitter;
        }

        CompletableFuture.runAsync(() -> runReActLoop(task, emitter, user.getId(), null));
        return emitter;
    }

    @Override
    public Map<String, Object> runPlanSynchronously(User user, String sessionId, String inputQuery, String agentVersion) {
        long t0 = System.currentTimeMillis();
        Map<String, Object> out = new LinkedHashMap<>();
        if (user == null || inputQuery == null || inputQuery.trim().isEmpty()) {
            out.put("success", false);
            out.put("error", "用户或查询为空");
            out.put("finalPlan", "");
            out.put("totalSteps", 0);
            out.put("totalTokens", 0);
            out.put("responseTime", 0f);
            out.put("agent_mode", "react");
            return out;
        }
        // 创建会话记录
        conversationService.getOrCreateConversation(user.getId(), sessionId, inputQuery);
        PlanTask task = planTaskService.createTask(user.getId(), sessionId, inputQuery);

        ReActRunResult result = runReActLoop(task, null, user.getId(), agentVersion);
        float sec = (System.currentTimeMillis() - t0) / 1000.0f;
        out.put("success", result.isSuccess());
        out.put("error", result.getErrorMessage());
        out.put("finalPlan", result.getFinalAnswer() != null ? result.getFinalAnswer() : "");
        out.put("totalSteps", result.getTotalSteps());
        out.put("totalTokens", result.getTotalTokens());
        out.put("responseTime", sec);
        out.put("agent_mode", "react");
        return out;
    }

    /**
     * 内部运行结果
     */
    private static class ReActRunResult {
        private final boolean success;
        private final String finalAnswer;
        private final int totalSteps;
        private final int totalTokens;
        private final String errorMessage;

        public ReActRunResult(boolean success, String finalAnswer, int totalSteps, int totalTokens, String errorMessage) {
            this.success = success;
            this.finalAnswer = finalAnswer;
            this.totalSteps = totalSteps;
            this.totalTokens = totalTokens;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getFinalAnswer() {
            return finalAnswer;
        }

        public int getTotalSteps() {
            return totalSteps;
        }

        public int getTotalTokens() {
            return totalTokens;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }

    /**
     * 运行 ReAct 循环
     */
    private ReActRunResult runReActLoop(PlanTask task, SseEmitter emitter, Integer userId, String agentVersion) {
        String agentModel = resolveModelForAgent(agentVersion);

        try {
            // 更新状态为运行中
            com.example.travel_agent.dto.PlanStatusRequest running = new com.example.travel_agent.dto.PlanStatusRequest();
            running.setTaskId(task.getTaskId());
            running.setStatus("running");
            planTaskService.updateStatus(running);

            // 发送开始事件
            Map<String, Object> startMeta = new LinkedHashMap<>();
            startMeta.put("task_id", task.getTaskId());
            startMeta.put("message", "启动 ReAct 多轮推理循环");
            startMeta.put("agent_mode", "react");
            if (agentVersion != null) {
                startMeta.put("agent", agentVersion);
            }
            if (agentModel != null) {
                startMeta.put("model", agentModel);
            }
            send(emitter, "start", startMeta);
            pause();

            // 处理非旅行查询
            String nonTravelReply = tryHandleNonTravelQuery(task);
            if (nonTravelReply != null) {
                completeWithFinal(task, emitter, nonTravelReply, 1, 0);
                return new ReActRunResult(true, nonTravelReply, 1, estimateTokens(task.getInputQuery(), nonTravelReply), null);
            }

            // 构建完整提示词
            String fullPrompt = buildFullPrompt(task, userId);

            // 发送开始思考事件
            send(emitter, "thought", data("step", 0, "content", "开始构建上下文并进行多轮推理..."));
            pause();

            // 运行 ReAct 循环
            ReActResult result = reActLoop.run(fullPrompt, agentModel, userId, emitter);

            if (!result.isSuccess()) {
                // 失败
                com.example.travel_agent.dto.PlanStatusRequest failed = new com.example.travel_agent.dto.PlanStatusRequest();
                failed.setTaskId(task.getTaskId());
                failed.setStatus("failed");
                planTaskService.updateStatus(failed);
                task.setErrorMessage(result.getErrorMessage());
                planTaskRepository.save(task);
                send(emitter, "error", data("error", result.getErrorMessage()));
                completeEmitter(emitter);
                return new ReActRunResult(false, null, result.getTotalSteps(), result.getTotalTokens(), result.getErrorMessage());
            }

            // 清理最终答案中的四字节字符
            String finalPlan = removeFourByteChars(result.getFinalAnswer());
            int totalSteps = result.getTotalSteps();
            int totalTokens = result.getTotalTokens();

            // 完成任务
            completeWithFinal(task, emitter, finalPlan, totalSteps, totalTokens);
            return new ReActRunResult(true, finalPlan, totalSteps, totalTokens, null);

        } catch (Exception e) {
            com.example.travel_agent.dto.PlanStatusRequest failed = new com.example.travel_agent.dto.PlanStatusRequest();
            failed.setTaskId(task.getTaskId());
            failed.setStatus("failed");
            planTaskService.updateStatus(failed);
            task.setErrorMessage("ReAct推理失败: " + e.getMessage());
            planTaskRepository.save(task);
            send(emitter, "error", data("error", "ReAct推理失败: " + e.getMessage()));
            completeEmitter(emitter);
            return new ReActRunResult(false, null, 0, 0, e.getMessage());
        }
    }

    /**
     * 构建完整提示词
     * 包含：系统提示 + 对话历史 + RAG知识 + 技能提示 + 工具描述 + 用户查询 + 格式说明
     */
    private String buildFullPrompt(PlanTask task, Integer userId) {
        StringBuilder sb = new StringBuilder();

        // 系统提示
        sb.append(getSystemPrompt());
        sb.append("\n\n");

        // 对话历史（上下文工程）
        String sessionHistory = buildSessionHistory(task);
        if (sessionHistory != null && !sessionHistory.trim().isEmpty()) {
            sb.append("## 历史对话\n");
            sb.append(sessionHistory);
            sb.append("\n\n");
        }

        // RAG 自动检索知识
        String ragPrompt = buildRagPrompt(task, userId);
        if (ragPrompt != null && !ragPrompt.trim().isEmpty()) {
            sb.append(ragPrompt);
            sb.append("\n\n");
        }

        // 技能提示
        String skillPrompt = skillService.buildSkillPrompt(task.getTaskId());
        if (skillPrompt != null && !skillPrompt.trim().isEmpty()) {
            sb.append(skillPrompt);
            sb.append("\n\n");
        }

        // 跨会话共享知识
        String sharedKnowledge = buildReusableKnowledgePrompt(task, userId);
        if (sharedKnowledge != null && !sharedKnowledge.trim().isEmpty()) {
            sb.append(sharedKnowledge);
            sb.append("\n\n");
        }

        // 可用工具描述
        sb.append("## 可用工具\n");
        sb.append("你可以根据需要自主选择调用以下工具来获取信息：\n\n");
        sb.append(reActLoop.getToolsMarkdownDescription());
        sb.append("\n");

        // 用户当前查询
        sb.append("## 当前用户请求\n");
        sb.append(task.getInputQuery());
        sb.append("\n\n");

        // 输出格式说明
        sb.append(getFormatInstructions());

        return sb.toString();
    }

    /**
     * 系统提示词
     */
    private String getSystemPrompt() {
        return "你是一个专业的智能旅行规划助手，擅长帮助用户规划个性化的旅行行程。\n" +
                "\n" +
                "遵循 ReAct 推理框架：\n" +
                "1. **Thought**: 分析用户需求，思考你是否需要调用外部工具获取更多信息\n" +
                "2. **Action**: 如果需要信息，选择一个合适的工具并传入正确参数\n" +
                "3. **Observation**: 工具会返回给你查询结果\n" +
                "4. 重复 Thought → Action → Observation 循环，直到你收集到足够信息\n" +
                "5. **Final Answer**: 当你收集到足够信息后，输出最终的旅行规划\n" +
                "\n" +
                "指导原则：\n" +
                "- 如果用户的问题可以直接回答，不需要调用工具，请直接给出最终答案\n" +
                "- 如果需要关于目的地、景点、酒店、天气、美食的具体信息，你应该调用相应工具获取最新数据\n" +
                "- 不要编造工具不会返回的信息，比如具体票价、营业时间、预约政策等，这些必须通过工具查询\n" +
                "- 一次只调用一个工具，不要并行调用多个工具\n" +
                "- 最终行程要结构清晰，使用标题和列表，便于阅读\n" +
                "- 充分利用检索到的用户历史偏好，主动沿用用户喜欢的旅行风格\n" +
"- 如果你在回答中用到了「参考知识」或「共享知识」中的内容，必须在对应位置标注来源编号（如 [1]、[2]），并在回答末尾列出参考来源\n";
    }

    /**
     * 获取格式说明
     */
    private String getFormatInstructions() {
        return "你输出的每一步必须是一个JSON对象，格式如下：\n" +
                "\n" +
                "如果你认为需要调用工具获取信息：\n" +
                "```json\n" +
                "{\n" +
                "  \"thought\": \"在这里写下你的思考过程\",\n" +
                "  \"action\": \"工具名称\",\n" +
                "  \"action_input\": {\n" +
                "    \"参数名\": \"参数值\"\n" +
                "  }\n" +
                "}\n" +
                "```\n" +
                "\n" +
                "如果你已经收集足够信息，输出最终答案：\n" +
                "```json\n" +
                "{\n" +
                "  \"thought\": \"在这里写下你的总结思考\",\n" +
                "  \"final_answer\": \"你的最终旅行规划，使用markdown格式\"\n" +
                "}\n" +
                "```\n" +
                "\n" +
                "重要：请严格遵守JSON格式，所有字符串必须正确转义引号。不要在JSON之外添加额外文字。";
    }

    /**
     * 处理非旅行查询
     */
    private String tryHandleNonTravelQuery(PlanTask task) {
        if (task == null || task.getInputQuery() == null) {
            return null;
        }
        String query = task.getInputQuery();
        String text = query.trim();
        String compact = text.replaceAll("\\s+", "");
        if (compact.isEmpty() || hasTravelIntent(compact)) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        if (compact.contains("星期几") || compact.contains("周几")) {
            return "今天是" + chineseWeekday(now) + "。如果你接下来要安排出行，可以告诉我目的地、天数和偏好。";
        }
        if (compact.contains("几号") || compact.contains("日期") || compact.contains("今天是几月几日")) {
            return "今天是" + now.format(DateTimeFormatter.ofPattern("yyyy年M月d日")) + "，" + chineseWeekday(now)
                    + "。如果你要做旅行规划，可以继续告诉我想去哪里。";
        }
        if (compact.contains("几点") || compact.contains("时间")) {
            return "现在是" + now.format(DateTimeFormatter.ofPattern("HH:mm"))
                    + "。如果你要规划行程，可以告诉我目的地、天数和出发偏好。";
        }
        if (compact.contains("你好") || compact.contains("您好") || compact.equals("hi") || compact.equalsIgnoreCase("hello")) {
            return "你好，我是基于ReAct架构的智能旅行规划助手。我会通过多轮推理自主调用工具收集信息，然后为你生成个性化旅行规划。请告诉我你的目的地、天数和具体需求。";
        }
        return null;
    }

    private boolean hasTravelIntent(String compact) {
        String[] keywords = {
                "旅行", "旅游", "行程", "攻略", "景点", "酒店", "住宿", "天气", "美食", "餐厅",
                "路线", "预算", "出发", "返程", "目的地", "安排", "规划", "游玩", "自驾", "高铁", "机票"
        };
        for (String keyword : keywords) {
            if (compact.contains(keyword)) {
                return true;
            }
        }
        return Pattern.compile("(?:想去|我要去|我想去|准备去|计划去|打算去|前往|去|到)[\\u4e00-\\u9fa5]{2,12}(?:玩|游|旅行|旅游|逛|看|\\d+天|[一二三四五六七八九十]+天|$|，|,|。)")
                .matcher(compact)
                .find();
    }

    private String chineseWeekday(LocalDateTime dateTime) {
        switch (dateTime.getDayOfWeek()) {
            case MONDAY: return "星期一";
            case TUESDAY: return "星期二";
            case WEDNESDAY: return "星期三";
            case THURSDAY: return "星期四";
            case FRIDAY: return "星期五";
            case SATURDAY: return "星期六";
            case SUNDAY: default: return "星期日";
        }
    }

    private String buildSessionHistory(PlanTask currentTask) {
        String sessionId = currentTask.getSessionId();
        if (sessionId == null || sessionId.trim().isEmpty()) {
            return null;
        }
        List<PlanTask> allTasks = planTaskRepository.findBySessionIdAndUserIdOrderByCreatedTimeAsc(
                sessionId, currentTask.getUserId());
        if (allTasks == null || allTasks.size() <= 1) {
            return null;
        }
        return contextManager.buildSessionHistory(allTasks, currentTask.getTaskId(), currentTask.getUserId());
    }

    private String buildRagPrompt(PlanTask task, Integer userId) {
        if (task.getRagEnabled() == null || !task.getRagEnabled()) {
            return null;
        }
        try {
            List<KnowledgeItem> retrieved = ragService.retrieveRelatedKnowledge(
                    task.getInputQuery(), userId, 3);
            return ragService.buildRagPrompt(retrieved);
        } catch (Exception e) {
            return null;
        }
    }

    private String buildReusableKnowledgePrompt(PlanTask task, Integer userId) {
        if (task == null || isBlank(task.getSharedKnowledgeIds())) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("## 跨会话共享知识\n");
        sb.append("以下知识来自用户主动选择共享的历史对话。它们代表用户可复用的旅行偏好和经验，应优先用于补全当前规划约束：\n\n");
        String[] ids = task.getSharedKnowledgeIds().split(",");
        for (String idStr : ids) {
            try {
                Long kid = Long.parseLong(idStr.trim());
                KnowledgeItem item = knowledgeService.getKnowledge(kid, userId);
                sb.append("- 标题：").append(item.getTitle()).append("\n");
                sb.append("  内容：").append(item.getContent()).append("\n");
                sb.append("  提示：优先提取喜欢/不喜欢、景点冷热偏好、节奏、同行人、预算、必须体验、避开项；旧目的地事实仅在同目的地时使用。\n\n");
            } catch (Exception ignored) {
            }
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    private void attachKnowledge(PlanTask task, List<Long> knowledgeIds, Integer userId) {
        if (task == null || knowledgeIds == null || knowledgeIds.isEmpty()) {
            return;
        }
        Set<Long> validIds = new LinkedHashSet<>();
        for (Long id : knowledgeIds) {
            if (id == null) continue;
            try {
                knowledgeService.getKnowledge(id, userId);
                validIds.add(id);
            } catch (RuntimeException ignored) {
            }
        }
        if (validIds.isEmpty()) {
            return;
        }
        StringBuilder joined = new StringBuilder();
        for (Long id : validIds) {
            if (joined.length() > 0) joined.append(",");
            joined.append(id);
        }
        task.setSharedKnowledgeIds(joined.toString());
        planTaskRepository.save(task);
    }

    private void completeWithFinal(PlanTask task, SseEmitter emitter, String finalPlan, int totalSteps, int totalTokens) {
        com.example.travel_agent.dto.PlanCompleteRequest completeRequest = new com.example.travel_agent.dto.PlanCompleteRequest();
        completeRequest.setTaskId(task.getTaskId());
        completeRequest.setFinalPlan(finalPlan);
        completeRequest.setTotalSteps(totalSteps);
        completeRequest.setTotalTokens(totalTokens);
        planTaskService.completeTask(completeRequest);

        Map<String, Object> finalData = data("finalPlan", finalPlan);
        finalData.put("totalSteps", totalSteps);
        finalData.put("totalTokens", totalTokens);
        finalData.put("agent_mode", "react");
        sendAndComplete(emitter, "final", finalData);
    }

    private String resolveModelForAgent(String agentVersion) {
        // 可以通过 AgentManagerService 获取对应的模型配置
        return null;
    }

    private int estimateTokens(String query, String finalPlan) {
        int qTokens = contextManager.estimateTokens(query);
        int pTokens = contextManager.estimateTokens(finalPlan);
        return Math.max(300, qTokens + pTokens);
    }

    private String removeFourByteChars(String text) {
        if (text == null) return null;
        return text.replaceAll("[\\x{10000}-\\x{10FFFF}]", "");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private Map<String, Object> data(Object... keyValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            result.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return result;
    }

    private void send(SseEmitter emitter, String type, Map<String, Object> data) {
        if (emitter == null) return;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", type);
        payload.put("data", data);
        try {
            emitter.send(SseEmitter.event().name(type).data(payload));
        } catch (IOException ignored) {
        }
    }

    private void sendAndComplete(SseEmitter emitter, String type, Map<String, Object> data) {
        send(emitter, type, data);
        completeEmitter(emitter);
    }

    private void completeEmitter(SseEmitter emitter) {
        if (emitter != null) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
            }
        }
    }

    private void pause() {
        try {
            Thread.sleep(200L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
