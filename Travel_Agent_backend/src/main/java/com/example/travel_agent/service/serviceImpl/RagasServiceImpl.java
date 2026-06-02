package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.service.RagasService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class RagasServiceImpl implements RagasService {
    private static final Logger log = LoggerFactory.getLogger(RagasServiceImpl.class);
    private static final long TIMEOUT_SECONDS = 30;

    private final ObjectMapper objectMapper;

    @Value("${travel.llm.deepseek-key:}")
    private String deepseekKey;

    @Autowired
    public RagasServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Map<String, Object> evaluate(String inputQuery, String outputPlan,
                                         String expectedDestination, Integer expectedDays) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("faithfulness", null);
        result.put("relevancy", null);
        result.put("feedback", "");

        try {
            String scriptPath = resolveScriptPath();
            if (scriptPath == null) {
                result.put("feedback", "Ragas 脚本未找到，跳过评估");
                return result;
            }

            List<String> cmd = new ArrayList<>();
            cmd.add(findPython());
            cmd.add(scriptPath);
            cmd.add("--input");
            cmd.add(inputQuery != null ? inputQuery : "");
            cmd.add("--output");
            cmd.add(outputPlan != null ? outputPlan : "");
            cmd.add("--expected_destination");
            cmd.add(expectedDestination != null ? expectedDestination : "");
            cmd.add("--expected_days");
            cmd.add(String.valueOf(expectedDays != null ? expectedDays : 0));
            // 传递 DeepSeek API Key 以启用 LLM 评分
            String key = firstNonBlank(deepseekKey, System.getenv("DEEPSEEK_API_KEY"));
            if (key != null && !key.isEmpty()) {
                cmd.add("--api_key");
                cmd.add(key);
            }
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.environment().put("PYTHONIOENCODING", "utf-8");
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line);
                }
            }

            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                result.put("feedback", "Ragas 评估超时 (" + TIMEOUT_SECONDS + "s)");
                log.warn("Ragas evaluation timed out after {}s", TIMEOUT_SECONDS);
                return result;
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                result.put("feedback", "Ragas 脚本异常退出, exitCode=" + exitCode + ": " + output);
                log.warn("Ragas script exited with {}: {}", exitCode, output);
                return result;
            }

            String jsonOutput = output.toString().trim();
            if (jsonOutput.isEmpty()) {
                result.put("feedback", "Ragas 脚本无输出");
                return result;
            }

            JsonNode root = objectMapper.readTree(jsonOutput);
            if (root.has("faithfulness") && !root.get("faithfulness").isNull()) {
                result.put("faithfulness", (float) root.get("faithfulness").asDouble());
            }
            if (root.has("relevancy") && !root.get("relevancy").isNull()) {
                result.put("relevancy", (float) root.get("relevancy").asDouble());
            }
            if (root.has("feedback")) {
                result.put("feedback", root.get("feedback").asText(""));
            }

        } catch (Exception e) {
            log.error("Ragas evaluation failed", e);
            result.put("feedback", "Ragas 评估异常: " + e.getMessage());
        }

        return result;
    }

    private String findPython() {
        // 优先 python3，其次 python
        for (String cmd : new String[]{"python3", "python"}) {
            try {
                Process p = new ProcessBuilder(cmd, "--version").start();
                if (p.waitFor(5, TimeUnit.SECONDS) && p.exitValue() == 0) {
                    return cmd;
                }
            } catch (Exception ignored) {
            }
        }
        return "python";
    }

    private String resolveScriptPath() {
        // 尝试多个位置
        String[] candidates = {
                "ragas/ragas_evaluate.py",
                "../ragas/ragas_evaluate.py",
                "Travel_Agent_backend/ragas/ragas_evaluate.py"
        };
        for (String path : candidates) {
            File f = new File(path);
            if (f.exists()) {
                return f.getAbsolutePath();
            }
        }
        // 从 classpath 估算
        String userDir = System.getProperty("user.dir");
        File fromUserDir = new File(userDir, "ragas/ragas_evaluate.py");
        if (fromUserDir.exists()) {
            return fromUserDir.getAbsolutePath();
        }
        // Travel_Agent_backend 子目录
        File fromParent = new File(userDir, "Travel_Agent_backend/ragas/ragas_evaluate.py");
        if (fromParent.exists()) {
            return fromParent.getAbsolutePath();
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return null;
    }
}
