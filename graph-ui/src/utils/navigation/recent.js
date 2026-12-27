/**
 * Những mục vừa xem, để mở lại nhanh ở trang chủ. Chỉ nằm trong phiên của thẻ trình duyệt này và mất khi đóng thẻ, vì trong đó có tên người
 * thật: để lại trên máy dùng chung thì người sau đọc được.
 */

import {scopedStorageKey} from '../auth/user';

const KEY = 'graph_recent';
const KEPT = 8;

const isSame = (one, two) => ['space', 'graph', 'id', 'label'].every(key => one[key] === two[key]);

export const readRecent = (space, graph) => {
    try {
        const all = JSON.parse(sessionStorage.getItem(scopedStorageKey(KEY)) ?? '[]');
        return Array.isArray(all) ? all.filter(one => space === undefined || (one.space === space && one.graph === graph)) : [];
    }
    catch {
        return [];
    }
};

/** @param seen {space, graph, id, label, name} */
export const addRecent = seen => {
    const rest = readRecent().filter(one => !isSame(one, seen));
    try {
        sessionStorage.setItem(scopedStorageKey(KEY), JSON.stringify([seen, ...rest].slice(0, KEPT)));
    }
    catch {
        // Trình duyệt không cho lưu thì thôi, không có danh sách này vẫn dùng được.
    }
};
