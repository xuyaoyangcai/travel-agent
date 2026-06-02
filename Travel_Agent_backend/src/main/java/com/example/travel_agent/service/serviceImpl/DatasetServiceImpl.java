package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.EvaluationDataset;
import com.example.travel_agent.po.EvaluationCase;
import com.example.travel_agent.repository.DatasetRepository;
import com.example.travel_agent.repository.CaseRepository;
import com.example.travel_agent.service.DatasetService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

@Service
public class DatasetServiceImpl implements DatasetService {

    @Autowired
    private DatasetRepository datasetRepository;

    @Autowired
    private CaseRepository caseRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public void createDataset(EvaluationDataset dataset) {
        dataset.setCreatedTime(new Date());
        datasetRepository.save(dataset);
    }

    @Override
    public void updateDataset(EvaluationDataset dataset) {
        EvaluationDataset existing = datasetRepository.findById(dataset.getDatasetId()).orElseThrow(() -> new RuntimeException("数据集不存在"));
        if (dataset.getName() != null) existing.setName(dataset.getName());
        if (dataset.getDescription() != null) existing.setDescription(dataset.getDescription());
        existing.setUpdatedTime(new Date());
        datasetRepository.save(existing);
    }

    @Override
    public EvaluationDataset getDatasetById(Integer datasetId) {
        return datasetRepository.findById(datasetId).orElse(null);
    }

    @Override
    public List<EvaluationDataset> getAllDatasets() {
        return datasetRepository.findAll();
    }

    @Override
    public List<EvaluationDataset> getDatasetsByUserId(Long userId) {
        return datasetRepository.findByCreatedBy(userId);
    }

    @Override
    public void deleteDataset(Integer datasetId) {
        datasetRepository.deleteById(datasetId);
    }

    @Override
    public void addCase(EvaluationCase evalCase) {
        evalCase.setCreatedTime(new Date());
        caseRepository.save(evalCase);
    }

    @Override
    public void addBatchCases(List<EvaluationCase> cases) {
        cases.forEach(c -> c.setCreatedTime(new Date()));
        caseRepository.saveAll(cases);
    }

    @Override
    public List<EvaluationCase> getCasesByDatasetId(Integer datasetId) {
        return caseRepository.findByDatasetId(datasetId);
    }

    @Override
    public void deleteCase(Integer caseId) {
        caseRepository.deleteById(caseId);
    }

    @Override
    @Transactional
    public EvaluationDataset importDatasetFromFile(MultipartFile file, String name, Long createdBy) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("文件不能为空");
        }
        if (createdBy == null) {
            throw new IllegalArgumentException("createdBy 不能为空");
        }
        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        List<EvaluationCase> cases;
        if (lower.endsWith(".json")) {
            cases = parseJsonCases(file);
        } else if (lower.endsWith(".csv")) {
            cases = parseCsvCases(file);
        } else {
            throw new IllegalArgumentException("仅支持 .json 或 .csv 文件");
        }
        if (cases.isEmpty()) {
            throw new IllegalArgumentException("未从文件中解析到任何有效用例（需包含 input_query / query 等字段）");
        }

        EvaluationDataset dataset = new EvaluationDataset();
        dataset.setName((name != null && !name.trim().isEmpty()) ? name.trim() : ("上传数据集-" + System.currentTimeMillis()));
        dataset.setDescription("文件导入: " + (original != null ? original : "unknown"));
        dataset.setCreatedBy(createdBy);
        dataset.setCaseCount(0);
        dataset.setCreatedTime(new Date());
        datasetRepository.save(dataset);

        Integer datasetId = dataset.getDatasetId();
        Date now = new Date();
        for (EvaluationCase c : cases) {
            c.setDatasetId(datasetId);
            c.setCreatedTime(now);
        }
        caseRepository.saveAll(cases);

        dataset.setCaseCount(cases.size());
        dataset.setUpdatedTime(new Date());
        datasetRepository.save(dataset);
        return dataset;
    }

    /**
     * 从 JSON 节点解析为 EvaluationCase（含 expected_destination / expected_days）
     */
    private EvaluationCase parseJsonCase(JsonNode n) {
        String q = extractInputQueryFromNode(n);
        if (q == null || q.trim().isEmpty()) return null;
        EvaluationCase c = new EvaluationCase();
        c.setInputQuery(q.trim());
        c.setExpectedDestination(extractStringField(n, "expected_destination", "expectedDestination", "destination"));
        c.setExpectedDays(extractIntField(n, "expected_days", "expectedDays", "days"));
        c.setDifficulty(extractStringField(n, "difficulty"));
        return c;
    }

    private String extractStringField(JsonNode n, String... keys) {
        for (String key : keys) {
            if (n.has(key) && !n.get(key).isNull()) {
                return n.get(key).asText(null);
            }
        }
        return null;
    }

    private Integer extractIntField(JsonNode n, String... keys) {
        for (String key : keys) {
            if (n.has(key) && !n.get(key).isNull()) {
                JsonNode val = n.get(key);
                if (val.isInt()) return val.asInt();
                if (val.isTextual()) {
                    try { return Integer.parseInt(val.asText()); } catch (NumberFormatException ignored) {}
                }
            }
        }
        return null;
    }

    private List<EvaluationCase> parseJsonCases(MultipartFile file) throws IOException {
        JsonNode root = objectMapper.readTree(file.getInputStream());
        List<EvaluationCase> out = new ArrayList<>();
        if (root.isArray()) {
            collectCasesFromJsonArray(root, out);
        } else if (root.isObject()) {
            if (root.has("cases") && root.get("cases").isArray()) {
                collectCasesFromJsonArray(root.get("cases"), out);
            }
        }
        return out;
    }

    private void collectCasesFromJsonArray(JsonNode arr, List<EvaluationCase> out) {
        for (JsonNode n : arr) {
            EvaluationCase c = parseJsonCase(n);
            if (c != null) out.add(c);
        }
    }

    private List<EvaluationCase> parseCsvCases(MultipartFile file) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.trim().isEmpty()) lines.add(line);
            }
        }
        if (lines.isEmpty()) return Collections.emptyList();

        String[] headers = splitCsvLine(lines.get(0));
        int qIdx = -1, destIdx = -1, daysIdx = -1, diffIdx = -1;
        for (int i = 0; i < headers.length; i++) {
            String h = headers[i].trim().toLowerCase();
            if (qIdx < 0 && ("input_query".equals(h) || "inputquery".equals(h) || "query".equals(h) || "question".equals(h))) qIdx = i;
            if (destIdx < 0 && ("expected_destination".equals(h) || "expecteddestination".equals(h) || "destination".equals(h))) destIdx = i;
            if (daysIdx < 0 && ("expected_days".equals(h) || "expecteddays".equals(h) || "days".equals(h))) daysIdx = i;
            if (diffIdx < 0 && "difficulty".equals(h)) diffIdx = i;
        }
        if (qIdx < 0) qIdx = 0; // fallback: first column

        List<EvaluationCase> out = new ArrayList<>();
        for (int j = 1; j < lines.size(); j++) {
            String[] cols = splitCsvLine(lines.get(j));
            if (qIdx >= cols.length) continue;
            String q = cols[qIdx].trim();
            if (q.isEmpty()) continue;
            EvaluationCase c = new EvaluationCase();
            c.setInputQuery(q);
            if (destIdx >= 0 && destIdx < cols.length) {
                String d = cols[destIdx].trim();
                if (!d.isEmpty()) c.setExpectedDestination(d);
            }
            if (daysIdx >= 0 && daysIdx < cols.length) {
                try { c.setExpectedDays(Integer.parseInt(cols[daysIdx].trim())); } catch (NumberFormatException ignored) {}
            }
            if (diffIdx >= 0 && diffIdx < cols.length) {
                String d = cols[diffIdx].trim();
                if (!d.isEmpty()) c.setDifficulty(d);
            }
            out.add(c);
        }
        return out;
    }

    private String extractInputQueryFromNode(JsonNode n) {
        if (n == null || !n.isObject()) {
            return null;
        }
        String[] keys = new String[]{"input_query", "inputQuery", "query", "question", "input"};
        for (String key : keys) {
            if (n.has(key) && !n.get(key).isNull()) {
                return n.get(key).asText("");
            }
        }
        return null;
    }

    /** 极简 CSV 拆分：不支持字段内换行；含逗号的字段可用双引号包裹 */
    private String[] splitCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                cells.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        cells.add(cur.toString());
        return cells.toArray(new String[0]);
    }
}
