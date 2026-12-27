/** Tên thay cho mọi đồ thị của không gian, kể cả đồ thị tạo sau này. */
export const EVERY = '*';

/** Dòng quyền mới, chỉ cho xem và chạy truy vấn. null ở danh sách loại nghĩa là mọi loại. */
export const newGrant = graph => ({
    graph, write: false, delete: false, execute: true, vertex_labels: null, edge_labels: null, hidden_properties: null,
});

/** Quyền cho mọi đồ thị có tên bắt đầu như nhau, dạng "abc*". Chỉ có ở những vai trò tạo từ bản cũ. */
export const prefixOf = graph => (graph !== EVERY && graph.endsWith(EVERY) ? graph.slice(0, -1) : null);

let last = 0;

/** Một đồ thị có thể có nhiều dòng quyền, nên màn hình phân biệt các dòng bằng số thứ tự riêng, không bằng tên đồ thị. */
export const toRow = grant => ({...grant, key: ++last});

export const toGrant = row => {
    const grant = {...row, hidden_properties: row.hidden_properties?.length ? row.hidden_properties : null};
    delete grant.key;
    return grant;
};

/** Đồ thị cho dòng quyền mới: ưu tiên đồ thị chưa có dòng nào. */
export const nextGraph = (names, grants) => {
    const used = new Set(grants.map(grant => grant.graph));
    return names.find(name => !used.has(name)) ?? names[0] ?? EVERY;
};

/** Dòng "mọi đồ thị" không chọn loại được, vì mỗi đồ thị có những loại riêng. Thuộc tính cần giấu thì giữ lại, vì để lộ mới là hỏng. */
export const changeGraph = (grant, graph) => ({
    ...grant, graph,
    ...(graph === grant.graph ? {} : {vertex_labels: null, edge_labels: null}),
});
