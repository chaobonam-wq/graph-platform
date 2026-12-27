/** Đổi phương án người dùng đã chọn thành cấu trúc đồ thị và quy tắc nhập. */

import {cleanName} from './names';
import {ends, keyOf} from './plan';

const NUMBERS = ['BYTE', 'INT', 'LONG', 'FLOAT', 'DOUBLE'];
const fits = (property, type) => property.cardinality === 'SINGLE' && (property.data_type === type || property.data_type === 'TEXT'
    || (type === 'LONG' && NUMBERS.includes(property.data_type) && property.data_type !== 'BYTE') || (type === 'DOUBLE' && property.data_type === 'FLOAT'));

/**
 * Đổi phương án thành những việc phải làm.
 *
 * @param properties các thuộc tính đồ thị đang có
 * @return {properties, vertices, changes, edges, mapping}: khai báo thêm thuộc tính, loại đỉnh, thuộc tính cho loại đã có, loại cạnh; cuối
 *     cùng là quy tắc nhập
 */
export const write = (plan, facts, labels, properties) => {
    const known = new Map(properties.map(property => [property.name, property]));
    const made = {properties: [], vertices: [], changes: [], edges: [], mapping: null};
    const kind = cleanName(plan.kind);

    /** Thuộc tính hợp với kiểu của cột. Tên đã dùng cho kiểu khác thì thêm tên loại vào sau. */
    const property = (wanted, type, owner, taken = new Set()) => {
        for (let turn = 0; ; turn++) {
            const name = [wanted, `${wanted}_${owner}`][turn] ?? `${wanted}_${owner}_${turn}`;
            if (taken.has(name)) continue;
            const old = known.get(name);
            if (old && !fits(old, type)) continue;
            if (!old) {
                const form = {name, data_type: type, cardinality: 'SINGLE'};
                known.set(name, form);
                made.properties.push(form);
            }
            taken.add(name);
            return name;
        }
    };
    const rule = (label, key, column, fields = {}) => ({
        label, ...(key.id ? {id: column} : {}), fields: {...(key.id ? {} : {[key.property]: column}), ...fields}, exists: 'MERGE', merges: {},
    });

    const main = labels.vertices.find(({name}) => name === kind);
    const taken = new Set();
    // Khóa luôn là chữ: mã như 00123 giữ được số 0 ở đầu.
    const mainKey = main ? keyOf(main) : {property: property(cleanName(plan.key) || 'mã', 'TEXT', kind, taken)};
    if (mainKey.property) taken.add(mainKey.property);
    const fields = {};
    const links = [];
    for (const {name: column} of facts.columns) {
        const {use, type, to, relation: by, inward} = plan.columns[column];
        if (column === plan.key || use === 'skip') continue;
        if (use === 'link') links.push({column, to: cleanName(to), by: cleanName(by), inward});
        else fields[property(cleanName(column) || 'cột', type, kind, taken)] = column;
    }
    const names = Object.keys(fields);
    if (main) {
        const missing = names.filter(name => !main.properties.some(one => one.name === name));
        if (missing.length > 0) made.changes.push({name: kind, form: {append_properties: missing.map(name => ({name, nullable: true}))}});
    }
    else {
        const display = names.find(name => fields[name] === plan.display) ?? mainKey.property;
        made.vertices.push({
            name: kind, id_strategy: 'PRIMARY_KEY', primary_keys: [mainKey.property], open_label_index: true, style: {display_fields: [display]},
            properties: [{name: mainKey.property, nullable: false}, ...names.map(name => ({name, nullable: true}))],
        });
    }

    const keys = new Map([[kind, mainKey]]);
    const vertices = [rule(kind, mainKey, plan.key, fields)];
    const edges = [];
    for (const {column, to, by, inward} of links) {
        if (!keys.has(to)) {
            const old = labels.vertices.find(({name}) => name === to);
            const key = old ? keyOf(old) : {property: property(to, 'TEXT', to)};
            keys.set(to, key);
            if (!old) {
                made.vertices.push({
                    name: to, id_strategy: 'PRIMARY_KEY', primary_keys: [key.property], open_label_index: true, style: {display_fields: [key.property]},
                    properties: [{name: key.property, nullable: false}],
                });
            }
        }
        if (!labels.edges.some(({name}) => name === by) && !made.edges.some(({name}) => name === by)) {
            const [from, target] = ends(inward, kind, to);
            made.edges.push({name: by, source_label: from, target_label: target, link_multi_times: false, open_label_index: true, properties: []});
        }
        vertices.push(rule(to, keys.get(to), column));
        const [source, target] = ends(inward, [plan.key], [column]);
        edges.push({label: by, source, target, fields: {}, exists: 'MERGE', merges: {}});
    }
    made.mapping = {
        vertices, edges, null_values: [], date_format: facts.dateFormat, decimal_comma: facts.comma, list_separator: ',', values: {}, max_errors: 500,
    };
    return made;
};
