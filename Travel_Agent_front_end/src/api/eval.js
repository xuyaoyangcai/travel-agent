import { request } from '../utils/request';

export const getEvalTasks = () =>
  request('/eval/list', {
    method: 'GET',
    auth: true
  });

/** page 从 1 开始；status 传 all 表示不限 */
export const getEvalTasksPage = ({ page = 1, size = 20, keyword = '', status = 'all' } = {}) => {
  const params = new URLSearchParams();
  params.set('page', String(page));
  params.set('size', String(size));
  if (keyword != null && String(keyword).trim() !== '') {
    params.set('keyword', String(keyword).trim());
  }
  if (status != null && String(status).trim() !== '') {
    params.set('status', String(status).trim());
  }
  return request(`/eval/page?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
};

export const getEvalLogs = (evalTaskId) => {
  const params = new URLSearchParams({ evalTaskId: String(evalTaskId) });
  return request(`/eval/logs?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
};

export const createEvalTask = (body) =>
  request('/eval/create', {
    method: 'POST',
    auth: true,
    body
  });

/** API 3.2.5：开始评测，状态变为 running，后端将异步跑数据集并 add-result / finish */
export const startEvalTask = (evalTaskId) => {
  const params = new URLSearchParams({ evalTaskId: String(evalTaskId) });
  return request(`/eval/start?${params.toString()}`, {
    method: 'POST',
    auth: true
  });
};

export const getEvalResults = (evalTaskId) => {
  const params = new URLSearchParams({ evalTaskId: String(evalTaskId) });
  return request(`/eval/results?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
};

export const deleteEvalTask = (evalTaskId) => {
  const params = new URLSearchParams({ evalTaskId: String(evalTaskId) });
  return request(`/eval/delete?${params.toString()}`, {
    method: 'DELETE',
    auth: true
  });
};

/** 获取可用 Agent 列表，返回 [{id, name, model}] */
export const getEvalAgents = () =>
  request('/eval/agents', {
    method: 'GET',
    auth: true
  });
