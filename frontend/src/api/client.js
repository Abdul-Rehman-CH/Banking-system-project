const TOKEN_KEY = 'nexusbank_jwt_token';

export function getStoredToken() {
    return sessionStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token) {
    if (token) {
        sessionStorage.setItem(TOKEN_KEY, token);
    } else {
        sessionStorage.removeItem(TOKEN_KEY);
    }
}

async function request(path, options = {}) {
    const token = getStoredToken();
    const headers = {
        'Content-Type': 'application/json',
        ...(options.headers || {})
    };
    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }

    const res = await fetch(`/api${path}`, {
        ...options,
        headers
    });

    const text = await res.text();
    let data = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = { message: text };
    }

    if (!res.ok) {
        if (res.status === 401 && path !== '/auth/login' && path !== '/auth/register') {
            setStoredToken(null);
        }
        const err = new Error(data?.message || `Request failed (${res.status})`);
        err.status = res.status;
        err.fieldErrors = data?.fieldErrors || null;
        throw err;
    }

    return data;
}

export const api = {
    login: (body) => request('/auth/login', { method: 'POST', body: JSON.stringify(body) }),
    register: (body) => request('/auth/register', { method: 'POST', body: JSON.stringify(body) }),
    me: () => request('/auth/me'),
    changePassword: (body) => request('/auth/change-password', { method: 'POST', body: JSON.stringify(body) }),
    toggleTwoFactor: (enabled) => request('/auth/two-factor', { method: 'PATCH', body: JSON.stringify({ enabled }) }),

    dashboardSummary: () => request('/dashboard/summary'),
    listAccounts: () => request('/accounts'),
    listRecipients: () => request('/accounts/recipients'),
    deposit: (accountId, body) => request(`/accounts/${accountId}/deposit`, { method: 'POST', body: JSON.stringify(body) }),
    withdraw: (accountId, body) => request(`/accounts/${accountId}/withdraw`, { method: 'POST', body: JSON.stringify(body) }),

    listTransactions: () => request('/transfers'),
    submitTransfer: (body) => request('/transfers', { method: 'POST', body: JSON.stringify(body) }),

    listReviewQueue: () => request('/reviews/queue'),
    submitReviewDecision: (txId, body) => request(`/reviews/${txId}`, { method: 'POST', body: JSON.stringify(body) }),

    inspectTrace: (identifier) => request(`/traces/${encodeURIComponent(identifier)}`),

    listLedgerEntries: () => request('/ledger/entries'),
    verifyLedger: () => request('/ledger/verify'),

    listRiskRules: () => request('/admin/risk-rules'),
    updateRiskRule: (ruleId, body) => request(`/admin/risk-rules/${ruleId}`, { method: 'PUT', body: JSON.stringify(body) }),
    listUsers: () => request('/admin/users'),
    updateUser: (userId, body) => request(`/admin/users/${userId}`, { method: 'PATCH', body: JSON.stringify(body) }),

    getKameti: () => request('/kameti'),
    getKametiGroup: (circleId) => request(`/kameti/${circleId}`),
    createKameti: (body) => request('/kameti', { method: 'POST', body: JSON.stringify(body) }),
    joinKameti: (circleId) => request(`/kameti/${circleId}/join`, { method: 'POST' }),
    contributeKameti: (circleId, body) => request(`/kameti/${circleId}/contribute`, { method: 'POST', body: JSON.stringify(body) })
};