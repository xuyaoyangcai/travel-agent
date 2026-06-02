const API_BASE = '/api';

function getToken() {
  return localStorage.getItem('token') || '';
}

export async function request(url, options = {}) {
  const { method = 'GET', body, auth = false } = options;

  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {})
  };

  if (auth) {
    headers.token = getToken();
  }

  const response = await fetch(`${API_BASE}${url}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined
  });

  const rawText = await response.text();
  let payload = null;

  if (!rawText.trim()) {
    const hint =
      [502, 503, 504].includes(response.status) || response.status === 0
        ? '代理无法从后端拿到有效响应，请确认 Spring Boot 已在 http://localhost:8080 启动。'
        : `服务器返回了空内容（HTTP ${response.status}）。`;
    payload = { code: String(response.status || '0'), msg: hint, data: null };
  } else {
    try {
      payload = JSON.parse(rawText);
    } catch {
      const snippet = rawText.slice(0, 80).replace(/\s+/g, ' ');
      const looksHtml = /^\s*</.test(rawText.trim());
      payload = {
        code: String(response.status),
        msg: looksHtml
          ? `收到非 JSON 响应（常为后端未启动或接口 404）。HTTP ${response.status}。请启动后端后再试。`
          : `响应不是合法 JSON（HTTP ${response.status}）：${snippet}${rawText.length > 80 ? '…' : ''}`,
        data: null
      };
    }
  }

  if (response.status === 401) {
    payload.code = '401';
  }

  return payload;
}

/**
 * multipart/form-data 上传：不要设置 Content-Type，由浏览器自动带 boundary
 */
export async function requestMultipart(url, formData, options = {}) {
  const { method = 'POST', auth = false } = options;
  const headers = { ...(options.headers || {}) };
  if (auth) {
    headers.token = getToken();
  }
  const response = await fetch(`${API_BASE}${url}`, {
    method,
    headers,
    body: formData
  });
  const rawText = await response.text();
  let payload = null;
  if (!rawText.trim()) {
    const hint =
      [502, 503, 504].includes(response.status) || response.status === 0
        ? '代理无法从后端拿到有效响应，请确认 Spring Boot 已在 http://localhost:8080 启动。'
        : `服务器返回了空内容（HTTP ${response.status}）。`;
    payload = { code: String(response.status || '0'), msg: hint, data: null };
  } else {
    try {
      payload = JSON.parse(rawText);
    } catch {
      const snippet = rawText.slice(0, 80).replace(/\s+/g, ' ');
      payload = {
        code: String(response.status),
        msg: `响应不是合法 JSON（HTTP ${response.status}）：${snippet}${rawText.length > 80 ? '…' : ''}`,
        data: null
      };
    }
  }
  if (response.status === 401) {
    payload.code = '401';
  }
  return payload;
}
