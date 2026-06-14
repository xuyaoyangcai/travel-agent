package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.dto.AgentPlanRequest;
import com.example.travel_agent.dto.PlanCompleteRequest;
import com.example.travel_agent.dto.PlanStatusRequest;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.po.User;
import com.example.travel_agent.po.KnowledgeItem;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.service.AgentManagerService;
import com.example.travel_agent.service.AgentService;
import com.example.travel_agent.service.CityResolveService;
import com.example.travel_agent.service.CityResolveService.Destination;
import com.example.travel_agent.service.ContextManager;
import com.example.travel_agent.service.ConversationService;
import com.example.travel_agent.service.KnowledgeService;
import com.example.travel_agent.service.LlmPlanService;
import com.example.travel_agent.service.PlanTaskService;
import com.example.travel_agent.service.RagService;
import com.example.travel_agent.service.SkillService;
import com.example.travel_agent.service.TravelToolService;
import com.example.travel_agent.util.TokenUtil;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AgentServiceImpl implements AgentService {
    private final PlanTaskService planTaskService;
    private final TravelToolService travelToolService;
    private final CityResolveService cityResolveService;
    private final LlmPlanService llmPlanService;
    private final TokenUtil tokenUtil;
    private final ObjectMapper objectMapper;
    private final SkillService skillService;
    private final KnowledgeService knowledgeService;
    private final ConversationService conversationService;
    private final PlanTaskRepository planTaskRepository;
    private final ContextManager contextManager;
    private final RagService ragService;

    @Autowired
    private AgentManagerService agentManagerService;

    @Autowired
    public AgentServiceImpl(PlanTaskService planTaskService,
                            TravelToolService travelToolService,
                            CityResolveService cityResolveService,
                            LlmPlanService llmPlanService,
                            TokenUtil tokenUtil,
                            ObjectMapper objectMapper,
                            SkillService skillService,
                            KnowledgeService knowledgeService,
                            ConversationService conversationService,
                            PlanTaskRepository planTaskRepository,
                            ContextManager contextManager,
                            RagService ragService) {
        this.planTaskService = planTaskService;
        this.travelToolService = travelToolService;
        this.cityResolveService = cityResolveService;
        this.llmPlanService = llmPlanService;
        this.tokenUtil = tokenUtil;
        this.objectMapper = objectMapper;
        this.skillService = skillService;
        this.knowledgeService = knowledgeService;
        this.conversationService = conversationService;
        this.planTaskRepository = planTaskRepository;
        this.contextManager = contextManager;
        this.ragService = ragService;
    }

    @Override
    public Map<String, Object> createPlan(User user, AgentPlanRequest request) {
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        if (request == null || request.getQuery() == null || request.getQuery().trim().isEmpty()) {
            throw new RuntimeException("旅行需求不能为空");
        }
        // 自动创建/更新会话记录，取用户输入前30字符作为会话名称
        String conversationName = request.getQuery().trim();
        if (conversationName.length() > 30) {
            conversationName = conversationName.substring(0, 30) + "...";
        }
        conversationService.getOrCreateConversation(user.getId(), request.getSessionId(), conversationName);
        PlanTask task = planTaskService.createTask(user.getId(), request.getSessionId(), request.getQuery());

        // 全局记忆开关：默认开启 RAG 自动检索
        boolean ragEnabled = request.getRagEnabled() == null || request.getRagEnabled();
        task.setRagEnabled(ragEnabled);
        planTaskRepository.save(task);

        // 在流水线启动前附加选中的技能；若本次请求未显式传入，则沿用该会话上次保存的技能配置。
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
                    // 技能不存在或无权限时跳过，不影响规划创建
                }
            }
        }
        // 会话级知识配置：本次显式传入则保存为该会话默认知识；未传入则沿用上次保存的知识。
        List<Long> effectiveKnowledgeIds = request.getKnowledgeIds();
        if (effectiveKnowledgeIds == null) {
            effectiveKnowledgeIds = knowledgeService.getSessionKnowledgeIds(task.getSessionId(), user.getId());
        } else {
            knowledgeService.saveSessionKnowledgeIds(task.getSessionId(), effectiveKnowledgeIds, user.getId());
        }
        attachKnowledge(task, effectiveKnowledgeIds, user.getId());

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("task_id", task.getTaskId());
        result.put("status", task.getStatus());
        return result;
    }

    @Override
    public SseEmitter subscribePlanStream(String taskId, String token) {
        SseEmitter emitter = new SseEmitter(5 * 60 * 1000L);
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

        CompletableFuture.runAsync(() -> runMockAgent(task, emitter));
        return emitter;
    }

    @Override
    public Map<String, Object> runPlanSynchronously(User user, String sessionId, String inputQuery, String agentVersion) {
        long t0 = System.currentTimeMillis();
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        if (user == null || inputQuery == null || inputQuery.trim().isEmpty()) {
            out.put("success", false);
            out.put("error", "用户或查询为空");
            out.put("finalPlan", "");
            out.put("totalSteps", 0);
            out.put("totalTokens", 0);
            out.put("responseTime", 0f);
            out.put("events", new ArrayList<Map<String, Object>>());
            return out;
        }
        // 创建/更新会话记录
        conversationService.getOrCreateConversation(user.getId(), sessionId, inputQuery);
        PlanTask task = planTaskService.createTask(user.getId(), sessionId, inputQuery);
        PlanRunResult r = executePlanningPipeline(task, null, agentVersion);
        float sec = (System.currentTimeMillis() - t0) / 1000.0f;
        out.put("success", r.isSuccess());
        out.put("error", r.getErrorMessage());
        out.put("finalPlan", r.getFinalPlan() == null ? "" : r.getFinalPlan());
        out.put("totalSteps", r.getTotalSteps());
        out.put("totalTokens", r.getTotalTokens());
        out.put("responseTime", sec);
        out.put("events", r.getEvents() != null ? r.getEvents() : new ArrayList<Map<String, Object>>());
        return out;
    }

    private void runMockAgent(PlanTask task, SseEmitter emitter) {
        executePlanningPipeline(task, emitter, null);
    }

    /**
     * @param emitter 为 null 时不推送 SSE（评测批跑）
     * @param agentVersion 可选，评测时用于查找 Agent 配置（模型名等）
     */
    private PlanRunResult executePlanningPipeline(PlanTask task, SseEmitter emitter, String agentVersion) {
        // 根据 agentVersion 查找 Agent 配置，获取对应模型名
        String agentModel = resolveModelForAgent(agentVersion);
        List<Map<String, Object>> events = new ArrayList<Map<String, Object>>();
        try {
            PlanStatusRequest running = new PlanStatusRequest();
            running.setTaskId(task.getTaskId());
            running.setStatus("running");
            planTaskService.updateStatus(running);

            Map<String, Object> startMeta = new LinkedHashMap<>();
            startMeta.put("task_id", task.getTaskId());
            startMeta.put("message", "开始生成旅行规划");
            if (agentVersion != null) {
                startMeta.put("agent", agentVersion);
            }
            if (agentModel != null) {
                startMeta.put("model", agentModel);
            }
            recordAndSend(emitter, events, "start", startMeta);
            pause();

            String nonTravelReply = tryHandleNonTravelQuery(task, agentModel);
            if (nonTravelReply != null) {
                recordAndSend(emitter, events, "thought", data("step", 1, "content", "正在判断用户输入是否属于旅行规划需求"));
                completeWithFinal(task, emitter, events, nonTravelReply, 1);
                return new PlanRunResult(true, null, nonTravelReply, 1, estimateTokens(task.getInputQuery(), nonTravelReply), events);
            }

            String reusableKnowledgePrompt = buildReusableKnowledgePrompt(task);
            recordAndSend(emitter, events, "thought", data("step", 1, "content", "正在调用大模型解析旅行需求，结合跨会话知识提取目的地、天数、偏好和避开项"));
            JsonNode intent = parseIntent(task.getInputQuery(), agentModel, reusableKnowledgePrompt);
            planTaskService.updateIntent(task.getTaskId(), intent);
            recordAndSend(emitter, events, "intent", data("content", intent));
            if (!intent.path("isTravelPlanning").asBoolean(true)) {
                String history = buildExtraSystemPrompt(task);
                String reply = llmPlanService.generateGeneralReply(task.getInputQuery(), agentModel, history);
                completeWithFinal(task, emitter, events, reply, 1);
                return new PlanRunResult(true, null, reply, 1, estimateTokens(task.getInputQuery(), reply), events);
            }
            pause();

            String destinationQuery = text(intent, "destination");
            // 无目的地 + 有会话历史 = 用户在对已有行程追问，不跑地理编码
            if (isBlank(destinationQuery) && hasSessionHistory(task)) {
                String history = buildExtraSystemPrompt(task);
                String reply = llmPlanService.generateGeneralReply(task.getInputQuery(), agentModel, history);
                completeWithFinal(task, emitter, events, reply, 1);
                return new PlanRunResult(true, null, reply, 1, estimateTokens(task.getInputQuery(), reply), events);
            }
            Destination destination = cityResolveService.resolveDestination(isBlank(destinationQuery) ? task.getInputQuery() : "目的地是" + destinationQuery);
            String city = destination.getName();
            int days = intValue(intent, "days", extractDays(task.getInputQuery()));

            recordAndSend(emitter, events, "thought", data("step", 2, "content", "正在校验目的地并根据偏好选择工具关键词"));
            pause();

            String attractionKeyword = firstKeyword(intent.path("attractionKeywords"), defaultAttractionKeyword(intent, reusableKnowledgePrompt));
            String mustVisitKeyword = firstKeyword(intent.path("mustVisit"), null);
            Map<String, Object> attractionResultMap = new LinkedHashMap<String, Object>();
            Map<String, Object> attractionInput = data("city", city, "keyword", attractionKeyword, "adcode", destination.getAdcode());
            recordAndSend(emitter, events, "action", data("tool", "attractions", "input", "city=" + city + ", adcode=" + destination.getAdcode() + ", keyword=" + attractionKeyword));
            attractionResultMap.put("primary", travelToolService.callTool("attractions", attractionInput, task.getUserId()));
            if (!isBlank(mustVisitKeyword) && !mustVisitKeyword.equals(attractionKeyword)) {
                Map<String, Object> mustVisitInput = data("city", city, "keyword", mustVisitKeyword, "adcode", destination.getAdcode());
                recordAndSend(emitter, events, "action", data("tool", "attractions", "input", "city=" + city + ", adcode=" + destination.getAdcode() + ", keyword=" + mustVisitKeyword));
                attractionResultMap.put("mustVisit", travelToolService.callTool("attractions", mustVisitInput, task.getUserId()));
            }
            Object attractionResult = attractionResultMap;
            recordAndSend(emitter, events, "observation", data("tool", "attractions", "result", attractionResult));
            pause();

            recordAndSend(emitter, events, "thought", data("step", 3, "content", "正在补充住宿与天气信息，并将景点按每日动线聚合"));
            String hotelKeyword = firstKeyword(intent.path("hotelKeywords"), "酒店");
            Map<String, Object> hotelInput = data("city", city, "keyword", hotelKeyword, "adcode", destination.getAdcode());
            recordAndSend(emitter, events, "action", data("tool", "hotels", "input", "city=" + city + ", adcode=" + destination.getAdcode() + ", keyword=" + hotelKeyword));
            Object hotelResult = travelToolService.callTool("hotels", hotelInput, task.getUserId());
            recordAndSend(emitter, events, "observation", data("tool", "hotels", "result", hotelResult));
            pause();

            Object weatherResult = null;
            String location = firstLocation(attractionResult);
            if (location != null) {
                Map<String, Object> weatherInput = locationInput(location);
                recordAndSend(emitter, events, "action", data("tool", "weather", "input", "location=" + location));
                weatherResult = travelToolService.callTool("weather", weatherInput, task.getUserId());
                recordAndSend(emitter, events, "observation", data("tool", "weather", "result", weatherResult));
            }
            pause();

            recordAndSend(emitter, events, "thought", data("step", 4, "content", "正在调用大模型生成最终行程，加入偏好约束、时间安排和备选方案"));
            String extraSystemPrompt = buildExtraSystemPrompt(task);
            String finalPlan = removeFourByteChars(generateFinalPlan(task.getInputQuery(), city, days, intent, attractionResult, hotelResult, weatherResult, agentModel, extraSystemPrompt));
            int totalSteps = 5;
            int totalTokens = estimateTokens(task.getInputQuery(), finalPlan);

            PlanCompleteRequest completeRequest = new PlanCompleteRequest();
            completeRequest.setTaskId(task.getTaskId());
            completeRequest.setFinalPlan(finalPlan);
            completeRequest.setTotalSteps(totalSteps);
            completeRequest.setTotalTokens(totalTokens);
            planTaskService.completeTask(completeRequest);

            Map<String, Object> finalData = data("finalPlan", finalPlan);
            finalData.put("totalSteps", totalSteps);
            finalData.put("totalTokens", totalTokens);
            recordAndSend(emitter, events, "final", finalData);
            planTaskService.saveTrace(task.getTaskId(), events);
            if (emitter != null) {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                }
            }
            return new PlanRunResult(true, null, finalPlan, totalSteps, totalTokens, events);
        } catch (Exception e) {
            PlanStatusRequest failed = new PlanStatusRequest();
            failed.setTaskId(task.getTaskId());
            failed.setStatus("failed");
            failed.setErrorMessage("生成行程失败: " + e.getMessage());
            try {
                planTaskService.updateStatus(failed);
                recordAndSend(emitter, events, "error", data("error", "生成行程失败: " + e.getMessage()));
                planTaskService.saveTrace(task.getTaskId(), events);
            } catch (Exception ignored) {
            }
            if (emitter != null) {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                }
            }
            return new PlanRunResult(false, e.getMessage(), null, 0, 0, events);
        }
    }

    private void completeWithFinal(PlanTask task,
                                   SseEmitter emitter,
                                   List<Map<String, Object>> events,
                                   String finalPlan,
                                   int totalSteps) {
        int totalTokens = estimateTokens(task.getInputQuery(), finalPlan);
        PlanCompleteRequest completeRequest = new PlanCompleteRequest();
        completeRequest.setTaskId(task.getTaskId());
        completeRequest.setFinalPlan(finalPlan);
        completeRequest.setTotalSteps(totalSteps);
        completeRequest.setTotalTokens(totalTokens);
        planTaskService.completeTask(completeRequest);

        Map<String, Object> finalData = data("finalPlan", finalPlan);
        finalData.put("totalSteps", totalSteps);
        finalData.put("totalTokens", totalTokens);
        recordAndSend(emitter, events, "final", finalData);
        planTaskService.saveTrace(task.getTaskId(), events);
        if (emitter != null) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
            }
        }
    }

    private static final class PlanRunResult {
        private final boolean success;
        private final String errorMessage;
        private final String finalPlan;
        private final int totalSteps;
        private final int totalTokens;
        private final List<Map<String, Object>> events;

        private PlanRunResult(boolean success, String errorMessage, String finalPlan, int totalSteps, int totalTokens,
                              List<Map<String, Object>> events) {
            this.success = success;
            this.errorMessage = errorMessage;
            this.finalPlan = finalPlan;
            this.totalSteps = totalSteps;
            this.totalTokens = totalTokens;
            this.events = events;
        }

        private boolean isSuccess() {
            return success;
        }

        private String getErrorMessage() {
            return errorMessage;
        }

        private String getFinalPlan() {
            return finalPlan;
        }

        private int getTotalSteps() {
            return totalSteps;
        }

        private int getTotalTokens() {
            return totalTokens;
        }

        private List<Map<String, Object>> getEvents() {
            return events;
        }
    }

    private void recordAndSend(SseEmitter emitter,
                               List<Map<String, Object>> events,
                               String type,
                               Map<String, Object> data) {
        Map<String, Object> event = new LinkedHashMap<String, Object>();
        event.put("type", type);
        event.put("data", data);
        events.add(event);
        send(emitter, type, data);
    }

    private void send(SseEmitter emitter, String type, Map<String, Object> data) {
        if (emitter == null) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("type", type);
        payload.put("data", data);
        try {
            emitter.send(SseEmitter.event().name(type).data(payload));
        } catch (IOException ignored) {
        }
    }

    private void sendAndComplete(SseEmitter emitter, String type, Map<String, Object> data) {
        send(emitter, type, data);
        emitter.complete();
    }

    private Map<String, Object> data(Object... keyValues) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            result.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return result;
    }

    private int extractDays(String query) {
        if (query == null) {
            return 3;
        }
        Matcher matcher = Pattern.compile("(\\d+)\\s*天").matcher(query);
        if (matcher.find()) {
            try {
                return Math.max(1, Integer.parseInt(matcher.group(1)));
            } catch (NumberFormatException ignored) {
            }
        }
        return 3;
    }

    private String buildFinalPlan(String city, int days, String query) {
        StringBuilder builder = new StringBuilder();
        builder.append("### ").append(city).append(days).append("日智能旅行规划\n\n");
        builder.append("需求摘要：").append(query).append("\n\n");
        for (int day = 1; day <= days; day++) {
            builder.append("**Day ").append(day).append(":** ");
            if (day == 1) {
                builder.append("抵达后安排城市核心区与代表性景点，降低首日交通压力。\n");
            } else if (day == days) {
                builder.append("安排轻量游览、伴手礼采购与返程缓冲。\n");
            } else {
                builder.append("串联主题景点、餐饮和休息点，保持步行距离可控。\n");
            }
            builder.append("- 上午：游览").append(city).append("经典景点，优先选择预约制场馆。\n");
            builder.append("- 下午：根据体力安排街区漫步或博物馆备选。\n");
            builder.append("- 晚上：选择靠近住宿地的餐饮，避免夜间长距离换乘。\n\n");
        }
        builder.append("交通建议：优先使用地铁/公共交通，跨区移动集中在上午或下午一个时段。\n");
        builder.append("风险提示：热门景点建议提前预约；遇到降雨时将户外园林替换为博物馆、商圈或室内展馆。");
        return builder.toString();
    }

    private int estimateTokens(String query, String finalPlan) {
        int qTokens = contextManager.estimateTokens(query);
        int pTokens = contextManager.estimateTokens(finalPlan);
        return Math.max(300, qTokens + pTokens);
    }

    private String tryHandleNonTravelQuery(PlanTask task, String agentModel) {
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
            return "你好，我可以帮你规划旅行行程。请告诉我目的地、天数、预算或想看的内容。";
        }
        try {
            String history = buildExtraSystemPrompt(task);
            return llmPlanService.generateGeneralReply(query, agentModel, history);
        } catch (RuntimeException ignored) {
            return "我是智能旅行规划助手，可以帮你规划行程；也可以回答一些简单问题。";
        }
    }

    private boolean hasTravelIntent(String compact) {
        String[] keywords = {
                "旅行", "旅游", "行程", "攻略", "景点", "酒店", "住宿", "天气", "路线", "预算",
                "出发", "返程", "目的地", "安排", "规划", "游玩", "自驾", "高铁", "机票"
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
            case MONDAY:
                return "星期一";
            case TUESDAY:
                return "星期二";
            case WEDNESDAY:
                return "星期三";
            case THURSDAY:
                return "星期四";
            case FRIDAY:
                return "星期五";
            case SATURDAY:
                return "星期六";
            case SUNDAY:
            default:
                return "星期日";
        }
    }

    private JsonNode parseIntent(String query, String agentModel) {
        return parseIntent(query, agentModel, null);
    }

    private JsonNode parseIntent(String query, String agentModel, String extraSystemPrompt) {
        try {
            return objectMapper.readTree(extractJsonObject(llmPlanService.parseTravelIntent(query, agentModel, extraSystemPrompt)));
        } catch (Exception ignored) {
            return fallbackIntent(query);
        }
    }

    private JsonNode fallbackIntent(String query) {
        Map<String, Object> intent = new LinkedHashMap<String, Object>();
        intent.put("isTravelPlanning", true);
        intent.put("destination", "");
        intent.put("days", extractDays(query));
        intent.put("companions", new ArrayList<String>());
        intent.put("interests", new ArrayList<String>());
        intent.put("mustVisit", new ArrayList<String>());
        intent.put("avoid", new ArrayList<String>());
        intent.put("budget", "");
        intent.put("pace", "");
        intent.put("timeRequirements", new ArrayList<String>());
        intent.put("attractionKeywords", new ArrayList<String>());
        intent.put("hotelKeywords", new ArrayList<String>());
        intent.put("notes", new ArrayList<String>());
        return objectMapper.valueToTree(intent);
    }

    private String extractJsonObject(String content) {
        if (content == null) {
            throw new RuntimeException("意图解析结果为空");
        }
        String text = content.trim();
        if (text.startsWith("```")) {
            text = text.replaceFirst("^```(?:json)?", "").replaceFirst("```$", "").trim();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new RuntimeException("意图解析未返回JSON对象");
        }
        return text.substring(start, end + 1);
    }

    private String text(JsonNode node, String field) {
        if (node == null) {
            return "";
        }
        JsonNode value = node.path(field);
        if (value == null || value.isMissingNode() || value.isNull() || value.isArray() || value.isObject()) {
            return "";
        }
        return value.asText("");
    }

    private int intValue(JsonNode node, String field, int defaultValue) {
        if (node == null) {
            return defaultValue;
        }
        int value = node.path(field).asInt(defaultValue);
        return Math.max(1, value);
    }

    private String firstKeyword(JsonNode node, String defaultValue) {
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                String value = item.asText("");
                if (!isBlank(value)) {
                    return value.trim();
                }
            }
        }
        return defaultValue;
    }

    private String defaultAttractionKeyword(JsonNode intent, String reusableKnowledgePrompt) {
        String joined = String.valueOf(intent) + "\n" + String.valueOf(reusableKnowledgePrompt);
        if (containsAny(joined, "小众", "冷门", "安静", "清静", "避开人群", "避开网红", "不喜欢人挤人")) {
            return "小众景点";
        }
        if (containsAny(joined, "博物馆", "展馆", "室内")) {
            return "博物馆";
        }
        if (containsAny(joined, "园林", "庭园")) {
            return "园林";
        }
        return "景点";
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null || keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword != null && text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String generateFinalPlan(String query, String city, int days, Object intent, Object attractionResult, Object hotelResult, Object weatherResult, String agentModel, String extraSystemPrompt) {
        try {
            return llmPlanService.generateTravelPlan(query, city, days, intent, attractionResult, hotelResult, weatherResult, agentModel, extraSystemPrompt);
        } catch (RuntimeException ignored) {
            return buildFinalPlan(city, days, query);
        }
    }

    private String buildExtraSystemPrompt(PlanTask task) {
        StringBuilder sb = new StringBuilder();

        // 短期记忆：滑动窗口对话历史（token感知 + 摘要压缩）
        String sessionHistory = buildSessionHistory(task);
        if (sessionHistory != null) {
            sb.append(sessionHistory);
        }

        // 技能 prompt
        String skillPrompt = skillService.buildSkillPrompt(task.getTaskId());
        if (skillPrompt != null && !skillPrompt.trim().isEmpty()) {
            sb.append(skillPrompt);
        }

        // 长期记忆：RAG 语义检索自动召回相关知识（受全局记忆开关控制）
        if (task.getRagEnabled() == null || task.getRagEnabled()) {
            String ragPrompt = buildRagAutoRetrievalPrompt(task);
            if (ragPrompt != null && !ragPrompt.trim().isEmpty()) {
                sb.append(ragPrompt);
            }
        }

        // 用户手动选择的跨会话共享知识
        String reusableKnowledge = buildReusableKnowledgePrompt(task);
        if (reusableKnowledge != null && !reusableKnowledge.trim().isEmpty()) {
            sb.append(reusableKnowledge);
            sb.append("\n");
            sb.append("使用规则：如果本次目的地和历史知识中的目的地不同，只继承用户偏好、避开项、节奏和旅行风格；不要照搬旧目的地的具体景点、酒店或天气。\n");
            sb.append("如果当前用户没有重新声明偏好，必须主动沿用这些可复用偏好，并在规划开头说明「已参考你的历史偏好」。\n\n");
        }

        if ((task.getRagEnabled() == null || task.getRagEnabled()) || !isBlank(task.getSharedKnowledgeIds())) {
            sb.append("\n## 引用规则\n");
            sb.append("- 回答中使用到参考知识或共享知识时，必须在对应位置标注来源编号，如 [1]、[2]\n");
            sb.append("- 回答末尾列出实际引用的来源：\n");
            sb.append("  **参考来源：**\n");
            sb.append("  - [1] 标题 - 来源\n");
            sb.append("- 如果回答没有用到任何参考知识，不需要强行引用\n\n");
        }

        return sb.length() > 0 ? sb.toString() : null;
    }

    private String buildRagAutoRetrievalPrompt(PlanTask task) {
        try {
            List<KnowledgeItem> retrieved = ragService.retrieveRelatedKnowledge(
                    task.getInputQuery(), task.getUserId(), 3);
            return ragService.buildRagPrompt(retrieved);
        } catch (Exception e) {
            return null;
        }
    }

    private String buildReusableKnowledgePrompt(PlanTask task) {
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
                KnowledgeItem item = knowledgeService.getKnowledge(kid, task.getUserId());
                sb.append("- 标题：").append(item.getTitle()).append("\n");
                sb.append("  内容：").append(item.getContent()).append("\n");
                sb.append("  可复用偏好提示：优先提取喜欢/不喜欢、景点冷热偏好、节奏、同行人、预算、必须体验、避开项；旧目的地事实仅在同目的地时使用。\n\n");
            } catch (Exception ignored) {
            }
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    private void attachKnowledge(PlanTask task, List<Long> knowledgeIds, Integer userId) {
        if (task == null || knowledgeIds == null || knowledgeIds.isEmpty()) {
            return;
        }
        Set<Long> validIds = new LinkedHashSet<Long>();
        for (Long id : knowledgeIds) {
            if (id == null) {
                continue;
            }
            try {
                knowledgeService.getKnowledge(id, userId);
                validIds.add(id);
            } catch (RuntimeException ignored) {
                // 忽略无权访问或已删除的知识，避免一次选择错误导致整个规划无法创建。
            }
        }
        if (validIds.isEmpty()) {
            return;
        }
        StringBuilder joined = new StringBuilder();
        for (Long id : validIds) {
            if (joined.length() > 0) {
                joined.append(",");
            }
            joined.append(id);
        }
        task.setSharedKnowledgeIds(joined.toString());
        planTaskRepository.save(task);
    }

    private boolean hasSessionHistory(PlanTask currentTask) {
        String sessionId = currentTask.getSessionId();
        if (sessionId == null || sessionId.trim().isEmpty()) {
            return false;
        }
        List<PlanTask> allTasks = planTaskRepository.findBySessionIdAndUserIdOrderByCreatedTimeAsc(
                sessionId, currentTask.getUserId());
        return allTasks != null && allTasks.size() > 1;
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

    private String firstLocation(Object attractionResult) {
        if (attractionResult == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("\\\"location\\\"\\s*:\\s*\\\"([0-9.]+,[0-9.]+)\\\"").matcher(String.valueOf(attractionResult));
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private Map<String, Object> locationInput(String location) {
        String[] parts = location.split(",");
        Map<String, Object> input = new LinkedHashMap<String, Object>();
        input.put("lng", Double.parseDouble(parts[0]));
        input.put("lat", Double.parseDouble(parts[1]));
        return input;
    }

    private String removeFourByteChars(String text) {
        if (text == null) {
            return null;
        }
        return text.replaceAll("[\\x{10000}-\\x{10FFFF}]", "");
    }

    /**
     * 根据 agentVersion 查找对应的模型名。未匹配到时返回 null，由下游使用默认模型。
     */
    private String resolveModelForAgent(String agentVersion) {
        if (agentVersion == null || agentVersion.isEmpty()) {
            return null;
        }
        try {
            List<Map<String, String>> agents = agentManagerService.getAvailableAgents();
            for (Map<String, String> a : agents) {
                if (agentVersion.equals(a.get("id"))) {
                    return a.get("model");
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void pause() {
        try {
            Thread.sleep(300L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
