import request from '../http/request';
import {API_BASE} from '../http/base';

/** Những màn hình tự hỏi lại đều đặn thì không báo lỗi lên góc màn hình mỗi lần. */
const QUIET = {suppressBusinessErrorToast: true};

const space = name => `/graphspaces/${encodeURIComponent(name)}`;
const graph = (inSpace, name) => `${space(inSpace)}/graphs/${encodeURIComponent(name)}`;

export const getOverview = () => request.get('/operations/overview', QUIET);
export const getGraphs = params => request.get('/operations/graphs', {params});
export const getRunning = () => request.get('/operations/running', QUIET);
export const stopQuery = id => request.delete(`/operations/running/${id}`);
export const getTasks = () => request.get('/operations/tasks', QUIET);
/** Tác vụ hỏng trong một ngày qua. */
export const getFailedTasks = () => request.get('/operations/tasks/failed', QUIET);
/** Những dạng câu chiếm nhiều thời gian của máy chủ nhất trong chừng ấy giờ qua. */
export const getCostlyQueries = hours => request.get('/operations/queries/costly', {params: {hours}, ...QUIET});
export const cancelTask = (inSpace, name, id) => request.post(`${graph(inSpace, name)}/async-tasks/cancel/${id}`);
export const getTask = (inSpace, name, id) => request.get(`${graph(inSpace, name)}/async-tasks/${id}`, QUIET);
export const compact = (inSpace, name) => request.post(`${graph(inSpace, name)}/compact`);

export const getServers = () => request.get('/operations/servers', QUIET);
/** Máy mới phải chép xong dữ liệu mới tính là đã vào, nên có thể lâu. */
export const addServer = address => request.post('/operations/servers', {address}, {timeout: 0});
export const leadServer = id => request.post(`/operations/servers/${encodeURIComponent(id)}/lead`);
export const removeServer = id => request.delete(`/operations/servers/${encodeURIComponent(id)}`);

export const getAudit = params => request.get('/operations/audit', {params});
export const getAuditActions = () => request.get('/operations/audit/actions');

export const getBackups = (inSpace, params) => request.get(`${space(inSpace)}/backups`, {params});
export const createBackup = (inSpace, name) => request.post(`${graph(inSpace, name)}/backups`);
export const restore = (inSpace, id, data) => request.post(`${space(inSpace)}/backups/${id}/restore`, data);
export const deleteBackup = (inSpace, id) => request.delete(`${space(inSpace)}/backups/${id}`);
export const backupFile = (inSpace, id) => `${API_BASE}${space(inSpace)}/backups/${id}/file`;
/** Nội dung yêu cầu chính là file, có thể rất lớn nên không đặt thời gian chờ. */
export const uploadBackup = (inSpace, file) => request.post(`${space(inSpace)}/backups`, file, {
    timeout: 0, headers: {'Content-Type': 'application/octet-stream'},
});
export const getPlan = (inSpace, name) => request.get(`${graph(inSpace, name)}/backup-plan`);
export const savePlan = (inSpace, name, data) => request.put(`${graph(inSpace, name)}/backup-plan`, data);
export const deletePlan = (inSpace, name) => request.delete(`${graph(inSpace, name)}/backup-plan`);
