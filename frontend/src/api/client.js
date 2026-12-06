const API_BASE = import.meta.env.VITE_API_BASE_URL || '';

function getToken() {
  return localStorage.getItem('safevoice_token');
}

export function setToken(token) {
  if (token) {
    localStorage.setItem('safevoice_token', token);
  } else {
    localStorage.removeItem('safevoice_token');
  }
}

async function request(path, options = {}) {
  const token = getToken();
  const headers = {
    'Content-Type': 'application/json',
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers || {})
  };

  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  const text = await res.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { message: text };
    }
  }

  if (!res.ok) {
    if (res.status === 401 && !path.startsWith('/api/v1/auth/login')) {
      setToken(null);
    }
    const detail = data?.validationErrors
      ? Object.entries(data.validationErrors).map(([k, v]) => `${k}: ${v}`).join(', ')
      : data?.message || `Request failed (${res.status})`;
    throw new Error(detail);
  }
  return data;
}

export const api = {
  login: (body) => request('/api/v1/auth/login', { method: 'POST', body: JSON.stringify(body) }),
  register: (body) => request('/api/v1/auth/register', { method: 'POST', body: JSON.stringify(body) }),
  me: () => request('/api/v1/auth/me'),

  getDashboardSummary: () => request('/api/v1/dashboard/summary'),
  getAuditLogs: (limit = 50) => request(`/api/v1/audit-logs?limit=${limit}`),

  listAgents: () => request('/api/v1/agents'),
  createAgent: (body) => request('/api/v1/agents', { method: 'POST', body: JSON.stringify(body) }),
  updateAgentStatus: (id, status) =>
    request(`/api/v1/agents/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status }) }),

  listConversations: (params = {}) => {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') qs.set(k, v);
    });
    return request(`/api/v1/conversations?${qs.toString()}`);
  },
  getConversation: (id) => request(`/api/v1/conversations/${id}`),
  ingestConversation: (body) => request('/api/v1/conversations', { method: 'POST', body: JSON.stringify(body) }),
  reanalyzeConversation: (id) => request(`/api/v1/conversations/${id}/reanalyze`, { method: 'POST' }),

  listViolations: (params = {}) => {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') qs.set(k, v);
    });
    return request(`/api/v1/violations?${qs.toString()}`);
  },
  reviewViolation: (id, body) =>
    request(`/api/v1/violations/${id}/review`, { method: 'PATCH', body: JSON.stringify(body) }),

  listAlerts: (limit = 30) => request(`/api/v1/alerts?limit=${limit}`),
  acknowledgeAlert: (id) => request(`/api/v1/alerts/${id}/acknowledge`, { method: 'PATCH' }),

  listRules: () => request('/api/v1/rules'),
  createRule: (body) => request('/api/v1/rules', { method: 'POST', body: JSON.stringify(body) }),
  toggleRule: (id, enabled) =>
    request(`/api/v1/rules/${id}/toggle`, { method: 'PATCH', body: JSON.stringify({ enabled }) }),

  runSimulation: () => request('/api/v1/simulations/run', { method: 'POST' })
};
