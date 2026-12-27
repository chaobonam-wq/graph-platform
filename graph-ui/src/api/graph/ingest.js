import request from '../http/request';
import {API_BASE} from '../http/base';

const QUIET = {suppressBusinessErrorToast: true};
const space = name => `/graphspaces/${encodeURIComponent(name)}`;
const graph = (inSpace, name) => `${space(inSpace)}/graphs/${encodeURIComponent(name)}`;
const imports = (inSpace, name) => `${graph(inSpace, name)}/imports`;

export const getDatasources = (inSpace, params) => request.get(`${space(inSpace)}/datasources`, {params});
export const saveDatasource = (inSpace, id, data) => (id
    ? request.put(`${space(inSpace)}/datasources/${id}`, data)
    : request.post(`${space(inSpace)}/datasources`, data));
/** quiet: nơi gọi tự báo lỗi, dùng khi xóa hoặc chạy nhiều dòng một lượt. */
export const deleteDatasource = (inSpace, id, quiet) => request.delete(`${space(inSpace)}/datasources/${id}`, undefined, quiet && QUIET);
export const preview = (inSpace, id) => request.get(`${space(inSpace)}/datasources/${id}/preview`);
/** Thử cấu hình chưa lưu. id là nguồn đang sửa, để máy chủ dùng lại mật khẩu đã lưu. */
export const tryDatasource = (inSpace, id, data, rows) => request.post(`${space(inSpace)}/datasources/preview`, data, {params: {id, rows}});
export const getTables = (inSpace, id, data) => request.post(`${space(inSpace)}/datasources/tables`, data, {...QUIET, params: {id}});
/** Nội dung yêu cầu chính là file, có thể rất lớn nên không đặt thời gian chờ. */
export const uploadFile = (inSpace, file, onProgress) => request.post(`${space(inSpace)}/datasources/files`, file, {
    timeout: 0, params: {name: file.name}, headers: {'Content-Type': 'application/octet-stream'},
    onUploadProgress: event => onProgress(Math.round((event.progress ?? 0) * 100)),
});

/** Như trên, nhưng mỗi trang tính của file Excel thành một bảng riêng. */
export const uploadTables = (inSpace, file, onProgress) => request.post(`${space(inSpace)}/datasources/files/tables`, file, {
    timeout: 0, params: {name: file.name}, headers: {'Content-Type': 'application/octet-stream'},
    onUploadProgress: event => onProgress(Math.round((event.progress ?? 0) * 100)), ...QUIET,
});

/** Đọc các bảng của một cơ sở dữ liệu rồi đề xuất cấu trúc đồ thị. Đọc cả trăm bảng thì lâu hơn thời gian chờ thường. */
export const proposeDatabase = (inSpace, name, data) => request.post(`${imports(inSpace, name)}/database/plan`, data, {...QUIET, timeout: 0});
export const buildDatabase = (inSpace, name, data) => request.post(`${imports(inSpace, name)}/database`, data, {...QUIET, timeout: 0});
/** Như trên, nhưng đọc các file đã tải lên. */
export const proposeFiles = (inSpace, name, data) => request.post(`${imports(inSpace, name)}/files/plan`, data, {...QUIET, timeout: 0});
export const buildFiles = (inSpace, name, data) => request.post(`${imports(inSpace, name)}/files`, data, {...QUIET, timeout: 0});

export const getImports = (inSpace, name, params) => request.get(imports(inSpace, name), {params});
/** Dùng khi màn hình tự hỏi lại đều đặn, nên không báo lỗi lên góc màn hình mỗi lần. */
export const watchImports = (inSpace, name, params) => request.get(imports(inSpace, name), {params, ...QUIET});
export const getImport = (inSpace, name, id) => request.get(`${imports(inSpace, name)}/${id}`);
export const saveImport = (inSpace, name, id, data) => (id
    ? request.put(`${imports(inSpace, name)}/${id}`, data)
    : request.post(imports(inSpace, name), data));
export const getChanges = (inSpace, name) => request.get(`${graph(inSpace, name)}/changes`, QUIET);
export const saveChanges = (inSpace, name, changes) => request.put(`${graph(inSpace, name)}/changes`, {changes});
export const deleteImport = (inSpace, name, id, quiet) => request.delete(`${imports(inSpace, name)}/${id}`, undefined, quiet && QUIET);
export const runImport = (inSpace, name, id, resume, quiet) => request.post(`${imports(inSpace, name)}/${id}/run`, {resume}, quiet && QUIET);
export const stopImport = (inSpace, name, id) => request.post(`${imports(inSpace, name)}/${id}/stop`);
export const getRuns = (inSpace, name, id, params) => request.get(`${imports(inSpace, name)}/${id}/runs`, {params, ...QUIET});
export const getErrors = (inSpace, name, id, run) => request.get(`${imports(inSpace, name)}/${id}/runs/${run}/errors`);
export const errorFile = (inSpace, name, id, run) => `${API_BASE}${imports(inSpace, name)}/${id}/runs/${run}/errors/file`;

export const exportFile = (inSpace, name, edges, label) =>
    `${API_BASE}${graph(inSpace, name)}/export?${new URLSearchParams({edges, label})}`;
