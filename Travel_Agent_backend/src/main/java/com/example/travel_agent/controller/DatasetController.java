package com.example.travel_agent.controller;

import com.example.travel_agent.po.EvaluationDataset;
import com.example.travel_agent.po.EvaluationCase;
import com.example.travel_agent.service.DatasetService;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/dataset")
public class DatasetController {

    @Autowired
    private DatasetService datasetService;

    // 3.1.1 创建数据集
    @PostMapping("/create")
    public Response<Void> createDataset(@RequestBody EvaluationDataset dataset) {
        datasetService.createDataset(dataset);
        return Response.buildSuccess(null);
    }

    // 3.1.2 更新数据集
    @PutMapping("/update")
    public Response<Void> updateDataset(@RequestBody EvaluationDataset dataset) {
        datasetService.updateDataset(dataset);
        return Response.buildSuccess(null);
    }

    // 3.1.3 获取数据集详情
    @GetMapping("/get")
    public Response<EvaluationDataset> getDataset(@RequestParam("datasetId") Integer datasetId) {
        EvaluationDataset dataset = datasetService.getDatasetById(datasetId);
        return Response.buildSuccess(dataset);
    }

    // 3.1.4 获取所有数据集列表
    @GetMapping("/list")
    public Response<List<EvaluationDataset>> listDatasets() {
        List<EvaluationDataset> list = datasetService.getAllDatasets();
        return Response.buildSuccess(list);
    }

    /**
     * 上传 .json / .csv 批量导入评测数据集（multipart）
     */
    @PostMapping(value = "/upload-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Response<EvaluationDataset> uploadImportDataset(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam("createdBy") Long createdBy
    ) {
        try {
            EvaluationDataset ds = datasetService.importDatasetFromFile(file, name, createdBy);
            return Response.buildSuccess(ds);
        } catch (IllegalArgumentException e) {
            return Response.buildFailure(e.getMessage(), "400");
        } catch (Exception e) {
            return Response.buildFailure("导入失败: " + e.getMessage(), "500");
        }
    }

    // 3.1.5 获取用户创建的数据集
    @GetMapping("/user-list")
    public Response<List<EvaluationDataset>> getUserDatasets(@RequestParam("createdBy") Long createdBy) {
        List<EvaluationDataset> list = datasetService.getDatasetsByUserId(createdBy);
        return Response.buildSuccess(list);
    }

    // 3.1.6 删除数据集
    @DeleteMapping("/delete")
    public Response<Void> deleteDataset(@RequestParam("datasetId") Integer datasetId) {
        datasetService.deleteDataset(datasetId);
        return Response.buildSuccess(null);
    }

    // 3.1.7 添加单个测试用例
    @PostMapping("/add-case")
    public Response<Void> addCase(@RequestBody EvaluationCase evalCase) {
        datasetService.addCase(evalCase);
        return Response.buildSuccess(null);
    }

    // 3.1.8 批量添加测试用例
    @PostMapping("/add-batch-cases")
    public Response<Void> addBatchCases(@RequestBody List<EvaluationCase> cases) {
        datasetService.addBatchCases(cases);
        return Response.buildSuccess(null);
    }

    // 3.1.9 获取数据集所有测试用例
    @GetMapping("/cases")
    public Response<List<EvaluationCase>> getCasesByDataset(@RequestParam("datasetId") Integer datasetId) {
        List<EvaluationCase> cases = datasetService.getCasesByDatasetId(datasetId);
        return Response.buildSuccess(cases);
    }

    // 3.1.10 删除测试用例
    @DeleteMapping("/delete-case")
    public Response<Void> deleteCase(@RequestParam("caseId") Integer caseId) {
        datasetService.deleteCase(caseId);
        return Response.buildSuccess(null);
    }
}