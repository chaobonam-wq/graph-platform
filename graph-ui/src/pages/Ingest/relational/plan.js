/** Phương án dựng đồ thị từ cơ sở dữ liệu hoặc từ bộ file, đúng dạng máy chủ đề xuất và nhận lại. Không dính tới giao diện. */

import {cleanName} from '../quick/names';

export const nameOf = ({schema, table}) => (schema ? `${schema}.${table}` : table);

const same = (one, other) => one.schema === other.schema && one.table === other.table;

/** Bảng ở đầu kia của một mối nối, nếu nó cũng được nhập làm đối tượng. */
const target = (plan, link) => plan.tables.find(table => same(table, link) && table.use === 'VERTEX');

/** Những mối nối sẽ thành quan hệ: được chọn, và bảng ở đầu kia cũng được nhập. */
export const linksOf = (plan, table) => table.links.filter(link => link.use && target(plan, link));

export const targetLabel = (plan, link) => target(plan, link)?.label;

/** Các cột khóa của bảng, đúng thứ tự máy chủ đã xếp. */
export const keysOf = table => table.fields.filter(({key}) => key).map(({column}) => column);

/** Những mối nối máy thấy trong dữ liệu mà người dùng chưa chọn dùng. */
export const suggestionsOf = table => table.links.filter(({evidence, use}) => evidence && !use);

/** Những cột chưa nằm trong mối nối nào, nên còn dùng được để tự nối thêm. */
export const freeColumns = table => {
    const linked = new Set(table.links.flatMap(({columns}) => columns));
    return table.fields.map(({column}) => column).filter(column => !linked.has(column));
};

/** Mối nối do người dùng tự khai báo. Tên ban đầu là tên cột, như mọi mối nối khác. */
export const newLink = ({schema, table}, columns) => ({columns, schema, table, label: cleanName(columns.join('_')), inward: false, use: true});

/** Mối nối dùng đúng cột khóa của bảng, nên mỗi dòng ứng với một dòng của bảng kia. Bảng chỉ thêm thông tin thì thêm vào bảng ấy. */
export const identityOf = table => {
    const keys = keysOf(table);
    return table.links.find(({columns}) => columns.length === keys.length && keys.every(key => columns.includes(key)));
};

/** Những quan hệ người dùng đặt tên được. */
export const relationsOf = table => (table.use === 'EXTEND' ? table.links.filter(link => link !== identityOf(table)) : table.links);

/** Đỉnh mà mỗi dòng của bảng này nói tới gọi là gì. */
export const subjectOf = (plan, table) => (table.use === 'EXTEND' ? targetLabel(plan, identityOf(table)) : table.label);

/** Bảng này có thể thành những gì. */
export const usesOf = table => [
    ...(table.fields.some(({key}) => key) ? ['VERTEX'] : []),
    ...(table.links.length >= 2 ? ['EDGE'] : []),
    ...(identityOf(table) ? ['EXTEND'] : []),
    'SKIP',
];

/** Những cột nằm lại làm thông tin. Cột đã thành quan hệ thì không cần nữa, cột chứa file thì không nhập được. */
export const infoOf = (plan, table) => {
    const linked = new Set(linksOf(plan, table).flatMap(({columns}) => columns));
    return table.fields.filter(({column, type}) => type !== 'BLOB' && !linked.has(column));
};

/**
 * Đổi một bảng. Thành quan hệ thì chỉ giữ hai mối nối đầu tiên, vì một quan hệ có đúng hai đầu. Thôi không thêm thông tin cho bảng khác
 * nữa thì phải có tên riêng.
 */
export const changeTable = (plan, name, more) => ({
    tables: plan.tables.map(table => {
        if (nameOf(table) !== name) return table;
        const next = {...table, ...more};
        if (more.use && table.use === 'EXTEND' && more.use !== 'EXTEND') next.label = table.table;
        if (more.use === 'EXTEND') {
            const identity = identityOf(table);
            return {...next, links: table.links.map(link => (link === identity ? {...link, use: true} : link))};
        }
        if (more.use !== 'EDGE') return next;
        const ends = [...table.links.filter(link => link.use), ...table.links.filter(link => !link.use)].slice(0, 2);
        return {...next, links: table.links.map(link => ({...link, use: ends.includes(link)}))};
    }),
});

/** Những chỗ phải sửa trước khi dựng, mỗi chỗ gồm mã câu báo và các tên để điền vào câu. */
export const problems = plan => {
    const found = [];
    const vertices = new Set();
    const relations = new Set();
    const relation = (label, table) => {
        const name = cleanName(label);
        if (!name) found.push({code: 'relation_missing', table});
        else if (relations.has(name)) found.push({code: 'relation_twice', table, name});
        relations.add(name);
    };
    for (const table of plan.tables.filter(({use}) => use !== 'SKIP')) {
        const name = nameOf(table);
        const links = linksOf(plan, table);
        if (table.use === 'EDGE') {
            if (links.length !== 2) found.push({code: 'ends', table: name});
            relation(table.label, name);
            continue;
        }
        if (table.use === 'EXTEND') {
            const identity = identityOf(table);
            if (!links.includes(identity)) found.push({code: 'extend', table: name, other: identity.table});
            links.filter(link => link !== identity).forEach(link => relation(link.label, name));
            continue;
        }
        const label = cleanName(table.label);
        if (!label) found.push({code: 'label_missing', table: name});
        else if (vertices.has(label)) found.push({code: 'label_twice', table: name, name: label});
        vertices.add(label);
        links.forEach(link => relation(link.label, name));
    }
    if (vertices.size === 0) found.push({code: 'none'});
    return found;
};

/** Cấu trúc sắp dựng, vẽ thành hình: mỗi loại một đỉnh, mỗi quan hệ một cạnh. */
export const picture = plan => {
    const chosen = plan.tables.filter(({use}) => use === 'VERTEX');
    const edge = (label, from, to) => ({id: `${from} ${label} ${to}`, label: cleanName(label) || '?', source: from, target: to, properties: {}});
    const edges = plan.tables.flatMap(table => {
        const links = linksOf(plan, table);
        if (table.use === 'EDGE') return links.length === 2 ? [edge(table.label, nameOf(links[0]), nameOf(links[1]))] : [];
        const identity = table.use === 'EXTEND' ? identityOf(table) : null;
        if (table.use === 'SKIP' || identity && !links.includes(identity)) return [];
        const mine = nameOf(identity ?? table);
        return links.filter(link => link !== identity).map(link => (link.inward ? edge(link.label, nameOf(link), mine) : edge(link.label, mine, nameOf(link))));
    });
    return {vertices: chosen.map(table => ({id: nameOf(table), label: nameOf(table), properties: {tên: cleanName(table.label).replaceAll('_', ' ') || '?'}})), edges};
};
