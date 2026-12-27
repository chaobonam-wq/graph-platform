/** Vài dòng đầu của file viết thành câu và vẽ thành hình, để người dùng thấy kết quả trước khi nhập. */

import {text} from './facts';
import {cleanName} from './names';
import {ends} from './plan';

/** Tên gọi của từng dòng, theo cột phân biệt các dòng. */
export const namesOf = (plan, rows) => new Map(rows.filter(row => !row.problem).map(({cells}) => {
    const key = text(cells?.[plan.key]);
    return [key, text(cells?.[plan.display]) || key];
}));

/** Một quan hệ có thật trong file viết thành câu, để thấy ngay nó đọc xuôi hay ngược. */
export const sentence = (plan, column, rows) => {
    const {relation: by, to, inward} = plan.columns[column];
    const row = rows.find(one => !one.problem && text(one.cells?.[column]) && text(one.cells?.[plan.key]));
    if (!row || !cleanName(by)) return '';
    const names = namesOf(plan, rows);
    const value = text(row.cells[column]);
    const other = cleanName(to) === cleanName(plan.kind) ? names.get(value) ?? value : value;
    const [from, target] = ends(inward, names.get(text(row.cells[plan.key])), other);
    return `${from} ${cleanName(by).replaceAll('_', ' ')} ${target}`;
};

/** Vài dòng đầu vẽ thành đồ thị, để người dùng thấy ngay kết quả trước khi nhập. */
export const picture = (plan, facts, rows, shown = 3) => {
    const kind = cleanName(plan.kind) || '?';
    const names = namesOf(plan, rows);
    const vertices = new Map();
    const edges = [];
    const add = (label, key, name) => {
        const id = `${label} ${key}`;
        if (!vertices.has(id) || name !== key) vertices.set(id, {id, label, properties: {tên: name}});
        return id;
    };
    for (const {cells} of rows.filter(row => !row.problem && text(row.cells?.[plan.key])).slice(0, shown)) {
        const key = text(cells[plan.key]);
        const self = add(kind, key, names.get(key));
        for (const {name: column} of facts.columns) {
            const {use, to, relation: by, inward} = plan.columns[column];
            const value = text(cells[column]);
            if (use !== 'link' || column === plan.key || !value) continue;
            const other = cleanName(to) || '?';
            const [source, target] = ends(inward, self, add(other, value, other === kind ? names.get(value) ?? value : value));
            edges.push({id: `${source} ${by} ${target}`, label: cleanName(by) || '?', source, target, properties: {}});
        }
    }
    const kinds = [...new Set([...vertices.values()].map(({label}) => label))];
    return {graph: {vertices: [...vertices.values()], edges}, kinds, relations: [...new Set(edges.map(({label}) => label))]};
};
