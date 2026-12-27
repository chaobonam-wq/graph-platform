/** Xem dữ liệu mà không cần viết câu truy vấn. */

import request from '../http/request';

const QUIET = {suppressBusinessErrorToast: true};
const graph = (space, name) => `/graphspaces/${encodeURIComponent(space)}/graphs/${encodeURIComponent(name)}`;

/** @param params {text, label, after, size}: chưa có `text` thì lật từng trang, `after` là `next` của trang trước */
export const search = (space, name, params) => request.get(`${graph(space, name)}/search`, {params, ...QUIET});
/**
 * Một đỉnh, vài cạnh của từng loại quan hệ cùng đỉnh ở đầu kia, và số cạnh thật của mỗi loại.
 *
 * @param more {edge_label, size}: xem kỹ hơn một loại quan hệ
 */
export const around = (space, name, {id, label}, more) => request.get(`${graph(space, name)}/surroundings`, {params: {id, label, ...more}, ...QUIET});
/**
 * Những đỉnh giống một đỉnh. Phải chạy thuật toán `fastrp` một lần trước đã, câu trả lời nói rõ đã chạy chưa.
 *
 * @param params {vertex, by}: `by` là các mặt cần so, cách nhau bằng dấu phẩy
 */
export const similar = (space, name, params) => request.get(`${graph(space, name)}/algorithms/similar`, {params, ...QUIET});
