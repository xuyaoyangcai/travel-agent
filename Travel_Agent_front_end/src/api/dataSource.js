import { request } from '../utils/request';

export function getDataSourceList() {
  return request('/knowledge/sources', {
    method: 'GET',
    auth: true
  });
}

export function createDataSource(config) {
  return request('/knowledge/sources', {
    method: 'POST',
    auth: true,
    body: config
  });
}

export function updateDataSource(id, config) {
  return request(`/knowledge/sources/${id}`, {
    method: 'PUT',
    auth: true,
    body: config
  });
}

export function deleteDataSource(id) {
  return request(`/knowledge/sources/${id}`, {
    method: 'DELETE',
    auth: true
  });
}

export function triggerCrawl(id) {
  return request(`/knowledge/sources/${id}/crawl`, {
    method: 'POST',
    auth: true
  });
}
