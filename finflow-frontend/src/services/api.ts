import axios from 'axios';

const API_BASE_URL = process.env.NEXT_PUBLIC_API_URL ? `${process.env.NEXT_PUBLIC_API_URL}/api` : 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let isRedirectingToLogin = false;

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl: string = error?.config?.url ?? '';
    const isAuthEndpoint = requestUrl.includes('/auth/login') || requestUrl.includes('/auth/register');

    if (status === 401 && !isAuthEndpoint && typeof window !== 'undefined') {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      try {
        sessionStorage.removeItem('finflow.wealth.unlockedAt');
      } catch {
        // Ignore storage restrictions
      }
      const pathname = window.location.pathname;
      if (!isRedirectingToLogin && pathname !== '/login' && pathname !== '/register') {
        isRedirectingToLogin = true;
        window.location.replace('/login?expired=1');
      }
    }

    return Promise.reject(error);
  }
);

export const authService = {
  login: (data: any) => api.post('/auth/login', data),
  register: (data: any) => api.post('/auth/register', data),
};

export const userService = {
  getMe: (email: string) => api.get(`/user/me?email=${email}`),
  updateProfile: (data: any) => api.put('/user/me', data),
  changePassword: (data: any) => api.put('/user/password', data),
};

export const familyService = {
  create: (data: any) => api.post('/family/', data),
  addMember: (data: any) => api.post('/family/add', data),
  revokeMember: (data: any) => api.post('/family/revoke', data),
  update: (data: any) => api.put('/family/update', data),
  delete: (id: string, email: string) => api.delete(`/family/delete/${id}?email=${email}`),
};

export const expenseService = {
  create: (data: any, userId: string) => api.post(`/expense/create?userId=${userId}`, data),
  getAll: (familyId: string) => api.get(`/expense/get-all?familyId=${familyId}`),
  getById: (familyId: string, expenseId: string) => api.get(`/expense/get?familyId=${familyId}&expenseId=${expenseId}`),
  update: (familyId: string, expenseId: string, data: any, userId: string) => api.put(`/expense/update?familyId=${familyId}&expenseId=${expenseId}&userId=${userId}`, data),
  delete: (familyId: string, expenseId: string, userId: string) => api.delete(`/expense/${expenseId}?familyId=${familyId}&userId=${userId}`),
  exportExcel: (familyId: string, month: number, year: number) =>
    api.get(`/expense/export-excel?familyId=${familyId}&month=${month}&year=${year}`, {
      responseType: 'blob',
    }),
  getAnalytics: (familyId: string, months = 6) =>
    api.get(`/expense/analytics?familyId=${familyId}&months=${months}`),
};

export const settlementService = {
  create: (data: any) => api.post('/settlement/create', data),
  getSettlements: (familyId: string) => api.get(`/settlement/family/${familyId}`),
  getMyBills: (userId: string) => api.get(`/settlement/bills/user/${userId}`),
  getBillBreakdown: (billId: string) => api.get(`/settlement/bills/${billId}/breakdown`),
  submitProof: (billId: string, email: string, file: File) => {
    const formData = new FormData();
    formData.append('email', email);
    formData.append('file', file);
    return api.post(`/settlement/bills/${billId}/pay`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  confirmPayment: (billId: string, email: string) => api.post(`/settlement/bills/${billId}/confirm?email=${email}`),
  cancel: (settlementId: string, email: string) => api.delete(`/settlement/${settlementId}/cancel?email=${email}`),
  remind: (billId: string, email: string) => api.post(`/settlement/bills/${billId}/remind?email=${email}`),
};

export const auditService = {
  getLogs: (familyId: string, page = 0, size = 10, search = '') => {
    const params = new URLSearchParams({
      page: String(page),
      size: String(size),
    });
    if (search.trim()) {
      params.set('search', search.trim());
    }
    return api.get(`/audit/family/${familyId}?${params.toString()}`);
  },
};

export const overviewService = {
  getSummary: () => api.get('/overview/summary'),
};

export const wealthService = {
  getOverview: () => api.get('/wealth/overview'),
  listAssets: (params?: { type?: string; includeArchived?: boolean }) =>
    api.get('/wealth/assets', { params }),
  createAsset: (data: any) => api.post('/wealth/assets', data),
  updateAsset: (id: string, data: any) => api.put(`/wealth/assets/${id}`, data),
  deleteAsset: (id: string, permanent = false) =>
    api.delete(`/wealth/assets/${id}`, { params: { permanent } }),
  restoreAsset: (id: string) => api.post(`/wealth/assets/${id}/restore`),
  recordTransaction: (id: string, data: any) => api.post(`/wealth/assets/${id}/transactions`, data),
  getTransactions: (id: string) => api.get(`/wealth/assets/${id}/transactions`),
  pin: {
    getStatus: () => api.get('/wealth/pin/status'),
    setup: (data: { pin: string; autoLockMinutes?: number }) => api.post('/wealth/pin/setup', data),
    verify: (data: { pin: string }) => api.post('/wealth/pin/verify', data),
    change: (data: { oldPin: string; newPin: string }) => api.put('/wealth/pin/change', data),
    reset: (data: { accountPassword: string; newPin?: string | null }) => api.post('/wealth/pin/reset', data),
  },
  riskProfile: {
    get: () => api.get('/wealth/risk-profile'),
    save: (data: any) => api.put('/wealth/risk-profile', data),
    rebalancePlan: (newCash: number) => api.post('/wealth/risk-profile/rebalance-plan', { newCash }),
  },
  projection: {
    calculate: (data: any) => api.post('/wealth/projection', data),
  },
  goals: {
    list: () => api.get('/wealth/goals'),
    create: (data: any) => api.post('/wealth/goals', data),
    update: (id: string, data: any) => api.put(`/wealth/goals/${id}`, data),
    delete: (id: string) => api.delete(`/wealth/goals/${id}`),
  },
  reminders: {
    list: () => api.get('/wealth/reminders'),
    create: (data: any) => api.post('/wealth/reminders', data),
    update: (id: string, data: any) => api.put(`/wealth/reminders/${id}`, data),
    delete: (id: string) => api.delete(`/wealth/reminders/${id}`),
    sendTest: (id: string) => api.post(`/wealth/reminders/${id}/test-email`),
  },
  liabilities: {
    list: () => api.get('/wealth/liabilities'),
    create: (data: any) => api.post('/wealth/liabilities', data),
    update: (id: string, data: any) => api.put(`/wealth/liabilities/${id}`, data),
    pay: (id: string, amount: number) => api.post(`/wealth/liabilities/${id}/pay`, { amount }),
    delete: (id: string) => api.delete(`/wealth/liabilities/${id}`),
  },
  advisor: {
    getOverview: () => api.get('/wealth/advisor'),
    analyze: () => api.post('/wealth/advisor/analyze'),
  },
  market: {
    getQuote: (assetType: 'CRYPTO' | 'STOCK', symbol: string) =>
      api.get('/wealth/market/quote', { params: { assetType, symbol } }),
    syncPrices: () => api.post('/wealth/market/sync-prices'),
  },
  exportExcel: () => api.get('/wealth/export-excel', { responseType: 'blob' }),
};

export const getErrorMessage = (error: any) => {
  if (error.response?.data) {
    const data = error.response.data;
    
    // Handle string error
    if (typeof data === 'string') return data;
    
    // Handle structured error object
    if (data.message) return data.message;
    if (data.error) return data.error;
    
    // Handle Spring Boot Validation errors (MethodArgumentNotValidException)
    if (data.errors && Array.isArray(data.errors) && data.errors.length > 0) {
      return data.errors.map((err: any) => err.defaultMessage || err.message).join(', ');
    }
    
    if (data.details) return data.details;
    
    // Fallback for object
    if (typeof data === 'object') {
      try {
        return JSON.stringify(data);
      } catch (e) {
        return 'Lỗi định dạng dữ liệu từ máy chủ.';
      }
    }
  }
  
  if (error.message) {
    if (error.message === 'Network Error') return 'Không thể kết nối đến máy chủ. Vui lòng kiểm tra mạng.';
    return error.message;
  }
  
  return 'Đã xảy ra lỗi không xác định. Vui lòng thử lại sau.';
};

export default api;
