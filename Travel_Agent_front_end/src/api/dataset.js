import { request, requestMultipart } from '../utils/request';

export const getDatasets = () =>
    request('/dataset/list', {
        method: 'GET',
        auth: true
    });

/** 与任务说明中的 getAllDatasets 一致：拉取全部数据集列表 */
export const getAllDatasets = getDatasets;

/** 获取用户创建的数据集列表 */
export const getUserDatasets = (createdBy) => {
    const params = new URLSearchParams({ createdBy: String(createdBy) });
    return request(`/dataset/user-list?${params.toString()}`, {
        method: 'GET',
        auth: true
    });
};

/** 创建数据集 */
export const createDataset = (body) =>
    request('/dataset/create', {
        method: 'POST',
        auth: true,
        body
    });

/** 更新数据集 */
export const updateDataset = (body) =>
    request('/dataset/update', {
        method: 'PUT',
        auth: true,
        body
    });

/** 获取数据集详情 */
export const getDatasetDetail = (datasetId) => {
    const params = new URLSearchParams({ datasetId: String(datasetId) });
    return request(`/dataset/get?${params.toString()}`, {
        method: 'GET',
        auth: true
    });
};

/** 删除数据集 */
export const deleteDataset = (datasetId) => {
    const params = new URLSearchParams({ datasetId: String(datasetId) });
    return request(`/dataset/delete?${params.toString()}`, {
        method: 'DELETE',
        auth: true
    });
};

/** 添加单个测试用例 */
export const addDatasetCase = (body) =>
    request('/dataset/add-case', {
        method: 'POST',
        auth: true,
        body
    });

/** 批量添加测试用例 */
export const addDatasetBatchCases = (datasetId, cases) =>
    request('/dataset/add-batch-cases', {
        method: 'POST',
        auth: true,
        body: { datasetId, cases }
    });

/** 删除测试用例 */
export const deleteDatasetCase = (caseId) => {
    const params = new URLSearchParams({ caseId: String(caseId) });
    return request(`/dataset/delete-case?${params.toString()}`, {
        method: 'DELETE',
        auth: true
    });
};

/**
 * 上传 .json / .csv 创建数据集（multipart）
 */
export const uploadDatasetImport = (file, name, createdBy) => {
    const fd = new FormData();
    fd.append('file', file);
    fd.append('createdBy', String(createdBy));
    if (name != null && String(name).trim() !== '') {
        fd.append('name', String(name).trim());
    }
    return requestMultipart('/dataset/upload-import', fd, { method: 'POST', auth: true });
};

export const getDatasetCases = (datasetId) => {
    const params = new URLSearchParams({ datasetId: String(datasetId) });
    return request(`/dataset/cases?${params.toString()}`, {
        method: 'GET',
        auth: true
    });
};
