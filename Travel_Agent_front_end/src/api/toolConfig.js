import { request } from '../utils/request';

export function getToolConfigs() {
  return request('/tools/config', {
    method: 'GET',
    auth: true
  });
}

export function toggleTool(id) {
  return request(`/tools/config/${id}/toggle`, {
    method: 'PUT',
    auth: true
  });
}
