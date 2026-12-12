import request from '@/utils/request';
import { captureAuthSession } from '@/utils/authSession';
import { capabilities } from '@/api/alertWorkflow';
const root = '/alert-workflows/read-model';
const get = (path, params, options = {}) => request({
    url: `${root}/${path}`, method: 'get', params,
    expectedAuth: options.expectedAuth ?? { ...captureAuthSession(), actorId: localStorage.getItem('userId') },
    signal: options.signal, alertWorkflow: true, measurementReadModel: true
});
// 仅探测开关，患者数据权限仍由趋势读取接口独立核验。
export const trendAvailability = options => capabilities(null, options);
export const trend = (params, options) => get('measurement-trend', params, options);
export const items = (params, options) => get('measurement-items', params, options);
export const events = (alertId, params, options) => {
    if (!Number.isSafeInteger(Number(alertId)) || Number(alertId) < 1) throw new TypeError('INVALID_REQUEST');
    return get(`measurement-items/${alertId}/events`, params, options);
};
