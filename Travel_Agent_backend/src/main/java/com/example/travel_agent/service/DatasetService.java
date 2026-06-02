package com.example.travel_agent.service;

import com.example.travel_agent.po.EvaluationDataset;
import com.example.travel_agent.po.EvaluationCase;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface DatasetService {
    void createDataset(EvaluationDataset dataset);
    void updateDataset(EvaluationDataset dataset);
    EvaluationDataset getDatasetById(Integer datasetId);
    List<EvaluationDataset> getAllDatasets();
    List<EvaluationDataset> getDatasetsByUserId(Long userId);
    void deleteDataset(Integer datasetId);

    void addCase(EvaluationCase evalCase);
    void addBatchCases(List<EvaluationCase> cases);
    List<EvaluationCase> getCasesByDatasetId(Integer datasetId);
    void deleteCase(Integer caseId);

    /**
     * 从上传的 .json / .csv 解析用例并创建数据集
     */
    EvaluationDataset importDatasetFromFile(MultipartFile file, String name, Long createdBy) throws IOException;
}