import request from '../http/request';

const QUIET = {suppressBusinessErrorToast: true};
/** Mô hình có thể nghĩ rất lâu, máy chủ tự dừng khi quá lâu nên ở đây chỉ cần chờ lâu hơn máy chủ. */
const SLOW = {timeout: 11 * 60_000};
const graph = (space, name) => `/graphspaces/${encodeURIComponent(space)}/graphs/${encodeURIComponent(name)}`;
const documents = (space, name) => `${graph(space, name)}/documents`;
const proposals = (space, name) => `${graph(space, name)}/proposals`;

export const getStatus = (space, name) => request.get(`${graph(space, name)}/ai-status`, QUIET);
export const answersPath = (space, name) => `${graph(space, name)}/answers/stream`;

export const getDocuments = (space, name, params) => request.get(documents(space, name), {params});
/** Nội dung yêu cầu chính là file. Trùng tên thì máy chủ trả về mã 409, trang tự hỏi có thay không. */
export const uploadDocument = (space, name, file, replace) => request.post(documents(space, name), file, {
    ...QUIET, timeout: 0, params: {name: file.name, replace}, headers: {'Content-Type': 'application/octet-stream'},
});
export const deleteDocument = (space, name, id) => request.delete(`${documents(space, name)}/${id}`);
export const getChunks = (space, name, id, params) => request.get(`${documents(space, name)}/${id}/chunks`, {params});
export const searchDocuments = (space, name, query) => request.get(`${documents(space, name)}/search`, {params: {query}});
export const makeVectors = (space, name) => request.post(`${documents(space, name)}/vectors`);

/** Dùng cả lúc màn hình tự hỏi lại đều đặn, nên không báo lỗi lên góc màn hình. */
export const getProposals = (space, name, params) => request.get(proposals(space, name), {params, ...QUIET});
export const getProposal = (space, name, id) => request.get(`${proposals(space, name)}/${id}`, QUIET);
export const createProposal = (space, name, data) => request.post(proposals(space, name), data);
export const resumeProposal = (space, name, id) => request.post(`${proposals(space, name)}/${id}/resume`);
export const deleteProposal = (space, name, id) => request.delete(`${proposals(space, name)}/${id}`);
/** @param items null là mọi mục đang chờ */
export const decide = (space, name, id, decision, items) => request.post(`${proposals(space, name)}/${id}/decisions`, {decision, items}, SLOW);
export const saveItem = (space, name, id, item, data) => request.put(`${proposals(space, name)}/${id}/items/${item}`, data);
export const suggestSchema = (space, name, data) => request.post(`${proposals(space, name)}/schema`, data, SLOW);

export const getSettings = () => request.get('/settings/ai');
export const saveModel = (purpose, data) => request.put(`/settings/ai/models/${purpose}`, data);
export const deleteModel = purpose => request.delete(`/settings/ai/models/${purpose}`);
export const testModel = (purpose, data) => request.post(`/settings/ai/models/${purpose}/test`, data, {...QUIET, ...SLOW});
/** @param content null là dùng lại lời dặn có sẵn */
export const savePrompt = (name, content) => request.put(`/settings/ai/prompts/${name}`, {content});
export const openMcp = open => request.put('/settings/ai/mcp', {open});
