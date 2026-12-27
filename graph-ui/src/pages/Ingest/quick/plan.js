/**
 * Nhập nhanh từ file: phương án biến mỗi cột thành thông tin hay quan hệ, để người dùng xem và sửa. Không dính tới giao diện.
 *
 * Máy không tự biến cột nào thành quan hệ. Nó chỉ nêu điều thấy trong dữ liệu, xem hint, và nhớ những gì người dùng đã chọn ở lần nhập trước.
 */

import {inCalendar, mostly, reads} from './facts';
import {cleanName, isDisplayName, sameName, words} from './names';

/**
 * Cột phân biệt các dòng, chỉ dựa vào dữ liệu chứ không dựa vào tên cột: cột đầu tiên nếu nó là mã không trùng, rồi tới cột mã không trùng bất
 * kỳ. Không cột nào như vậy thì để trống cho người dùng chọn, còn hơn lấy nhầm cột lương chỉ vì chưa ai trùng lương.
 */
const keyColumn = ({columns, rows}) => {
    const usable = column => ['TEXT', 'LONG'].includes(column.type) && column.filled === rows;
    const unique = column => usable(column) && column.distinct === rows;
    const nearlyUnique = column => usable(column) && rows > 100 && (rows - column.distinct) * 50 <= rows;
    const [first] = columns;
    if (first.uniform && (unique(first) || nearlyUnique(first))) return first.name;
    const code = columns.find(column => unique(column) && column.type === 'TEXT' && column.uniform);
    return (code ?? (unique(first) ? first : undefined))?.name;
};

/** Kiểu của một thuộc tính đã có, nói theo năm kiểu mà màn này cho chọn. */
const SIMPLE = {TEXT: 'TEXT', INT: 'LONG', LONG: 'LONG', FLOAT: 'DOUBLE', DOUBLE: 'DOUBLE', DATE: 'DATE', BOOLEAN: 'BOOLEAN'};

/**
 * Kiểu của cột khi nhập thêm vào loại đã có. Lần trước "tuổi" là số thì lần này vẫn là số, dù có một ô ghi "hai mươi lăm": ô ấy là dòng phải
 * sửa, chứ không phải lý do để thêm một thuộc tính "tuổi" thứ hai bằng chữ.
 */
const keptType = ({name, type, values}, facts, main) => {
    const old = SIMPLE[main?.properties?.find(one => one.name === cleanName(name) && one.cardinality !== 'LIST' && one.cardinality !== 'SET')?.data_type];
    return old && mostly(values, value => reads(value, old, facts)) ? old : type;
};

/** Một đỉnh của loại đã có được tìm bằng gì: một thuộc tính khóa, hay ID do người dùng đặt. Loại không tìm được bằng một giá trị thì trả về null. */
export const keyOf = label => {
    if (label.id_strategy?.startsWith('CUSTOMIZE')) return {id: true};
    return label.id_strategy === 'PRIMARY_KEY' && label.primary_keys.length === 1 ? {property: label.primary_keys[0]} : null;
};

/** Ánh xạ của lần gần nhất đã nhập chính file này, không có thì của lần gần nhất đã nhập vào loại này. Việc mới nhất đứng đầu danh sách. */
const lastMapping = (fileName, kind, jobs) => {
    const sameFile = jobs.find(({name}) => name.startsWith(`${fileName} – `));
    return (sameFile ?? jobs.find(({mapping}) => mapping?.vertices[0]?.label === kind))?.mapping;
};

/**
 * Những gì người dùng đã chọn ở lần nhập trước, để lần này không phải chọn lại.
 *
 * @return {kind, key, links} với links là cột → quan hệ của nó; null nếu chưa nhập bao giờ, hoặc file không còn cột phân biệt các dòng
 */
const remember = (mapping, facts, labels) => {
    const main = mapping?.vertices[0];
    const label = labels.vertices.find(({name}) => name === main?.label);
    const found = label && keyOf(label);
    if (!found) return null;
    const key = found.id ? main.id : main.fields[found.property];
    if (!facts.columns.some(({name}) => name === key)) return null;
    const links = new Map();
    for (const {label: relation, source, target} of mapping.edges) {
        const edge = labels.edges.find(({name}) => name === relation);
        if (!edge || source.length !== 1 || target.length !== 1) continue;
        const inward = target[0] === key;
        links.set(inward ? source[0] : target[0], {relation, inward, to: inward ? edge.source_label : edge.target_label});
    }
    return {kind: label.name, key, links};
};

/** Tên loại lấy theo tên file; đồ thị đã có loại ấy thì viết đúng như nó. */
const kindOf = (fileName, labels) => {
    const name = String(fileName ?? '').replace(/\.(csv|txt|tsv|json|jsonl|ndjson|xlsx|xlsm)?(\.gz)?$/i, '').replace(/[-.]+/g, ' ');
    const kind = cleanName(name).toLowerCase();
    return labels.vertices.find(label => sameName(label.name, kind))?.name ?? kind;
};

/** Mọi giá trị đều là mã của một dòng khác trong file, như cột "mã quản lý" của danh sách nhân viên. */
const pointsToRows = (column, key) => {
    if (!key || column === key || column.filled === 0) return false;
    // Các số 1, 2, 3 trùng nhau chỉ là tình cờ, trừ khi tên cột cũng nhắc tới tên cột mã.
    const comparable = column.type === 'TEXT' || words(key.name).every(word => words(column.name).includes(word));
    const codes = new Set(key.values);
    return comparable && column.values.every(value => codes.has(value));
};

/**
 * Phương án đầu tiên để người dùng xem và sửa. Cột nào cũng là thông tin, trừ những cột lần trước người dùng đã chọn làm quan hệ. Tên quan hệ và
 * tên loại ở đầu kia lấy đúng tên cột. Cột có inward thì quan hệ đi từ thứ ghi trong cột tới dòng, không thì đi từ dòng ra.
 *
 * @param jobs các việc nhập của đồ thị này, mới nhất đứng đầu
 */
export const propose = (fileName, facts, labels, jobs = []) => {
    const {columns} = facts;
    const wanted = kindOf(fileName, labels);
    const past = remember(lastMapping(fileName, wanted, jobs), facts, labels);
    const kind = past?.kind ?? wanted;
    const key = past?.key ?? keyColumn(facts);
    const keyFacts = columns.find(({name}) => name === key);
    const main = labels.vertices.find(({name}) => name === kind);
    const asLink = column => {
        const same = labels.vertices.find(({name}) => sameName(name, column.name))?.name;
        return {relation: cleanName(column.name), to: pointsToRows(column, keyFacts) ? kind : same ?? cleanName(column.name), inward: false};
    };
    return {
        kind, key,
        display: columns.find(({name}) => name !== key && isDisplayName(name))?.name ?? key,
        columns: Object.fromEntries(columns.map(column => {
            const before = past?.links.get(column.name);
            return [column.name, {use: before ? 'link' : 'info', type: keptType(column, facts, main), ...(before ?? asLink(column))}];
        })),
    };
};

/** Đổi tên loại đang nhập. Cột nào nối về chính loại này thì đổi theo. */
export const renameKind = (plan, kind) => ({
    ...plan, kind,
    columns: Object.fromEntries(Object.entries(plan.columns).map(([name, column]) => [name, column.to === plan.kind ? {...column, to: kind} : column])),
});

/**
 * Điều thấy trong dữ liệu khiến một cột đáng được tách thành quan hệ. Đây chỉ là gợi ý kèm số đếm, người dùng mới là người quyết định.
 *
 * @return null nếu không có gì đáng nói
 */
export const hint = (plan, facts, labels, name) => {
    const column = facts.columns.find(one => one.name === name);
    if (name === plan.key || plan.columns[name].use !== 'info' || column.filled === 0) return null;
    if (pointsToRows(column, facts.columns.find(one => one.name === plan.key))) return {code: 'own', count: column.filled};
    const same = labels.vertices.find(label => sameName(label.name, name));
    if (same) return {code: 'same', kind: same.name};
    const repeats = column.type === 'TEXT' && column.longest <= 60 && column.filled >= 3 && column.distinct <= column.filled * 0.8;
    return repeats ? {code: 'repeated', distinct: column.distinct, count: column.filled} : null;
};

/** Những cột có vài ô không đúng kiểu đang chọn. Các dòng ấy sẽ không nhập được, nên phải nói trước khi bấm nhập. */
export const misfits = (plan, facts) => facts.columns.flatMap(({name, values}) => {
    const {use, type} = plan.columns[name];
    const bad = use === 'info' && name !== plan.key ? values.filter(value => !reads(value, type, facts) || (type === 'DATE' && !inCalendar(value, facts.dateFormat))) : [];
    return bad.length > 0 ? [{column: name, type, rows: bad.length, sample: bad[0]}] : [];
});

/** Hai đầu của quan hệ mà một cột tạo ra. */
export const ends = (inward, row, other) => (inward ? [other, row] : [row, other]);

/** Những chỗ phải sửa trước khi nhập, mỗi chỗ gồm mã câu báo và các tên để điền vào câu. */
export const problems = (plan, facts, labels) => {
    const found = [];
    const add = (code, values = {}) => found.push({code, ...values});
    const kind = cleanName(plan.kind);
    const usable = name => {
        const label = labels.vertices.find(one => one.name === name);
        if (label && !keyOf(label)) add('key_many', {kind: name});
    };
    if (kind) usable(kind);
    else add('kind_missing');
    if (!plan.key) add('key_missing');
    const used = new Map();
    for (const {name: column} of facts.columns) {
        const {use, to, relation: by, inward} = plan.columns[column];
        if (use !== 'link' || column === plan.key) continue;
        const target = cleanName(to);
        const edge = cleanName(by);
        if (!target) add('to_missing', {column});
        if (!edge) add('relation_missing', {column});
        if (!target || !edge) continue;
        if (target !== kind) usable(target);
        const joins = ends(inward, kind, target).join('\n');
        const old = labels.edges.find(one => one.name === edge);
        if ((old && [old.source_label, old.target_label].join('\n') !== joins) || (used.has(edge) && used.get(edge) !== joins)) add('relation_taken', {relation: edge, column});
        used.set(edge, joins);
    }
    return found;
};
