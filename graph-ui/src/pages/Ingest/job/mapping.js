/** Những phép tính của các màn hình nhập dữ liệu, không dính tới giao diện. */

import {readPlan, writePlan} from '../../Operations/backup/plan';

/** Bỏ dấu, bỏ khoảng trắng và các dấu nối để so hai tên với nhau. */
const plain = text => String(text).normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase().replace(/[^a-z0-9]/g, '');

/** Cột có tên trùng với một trong các tên này, tên đứng trước được ưu tiên. */
export const guess = (columns, ...names) => {
    for (const name of names) {
        const found = columns.find(column => column === name) ?? columns.find(column => plain(column) === plain(name));
        if (found) return found;
    }
    return undefined;
};

const BEGIN = ['~from', 'from', 'source', 'src', 'tu', 'nguon'];
const END = ['~to', 'to', 'target', 'dst', 'toi', 'den', 'dich'];

/** Các khóa phải biết để tìm ra một đỉnh; đỉnh tự đặt ID thì chỉ cần chính ID đó. */
export const keysOf = label => (label?.primary_keys?.length ? label.primary_keys : ['']);

export const customId = label => Boolean(label?.id_strategy?.startsWith('CUSTOMIZE'));

const match = (label, columns) => Object.fromEntries(label.properties.map(({name}) => [name, guess(columns, name)]));

const ends = (label, columns, words) => {
    const keys = keysOf(label);
    return keys.map(key => guess(columns, ...(key ? words.map(word => word + key) : []), ...(keys.length === 1 ? words : [])) ?? null);
};

/** Quy tắc cho một loại đỉnh, chọn sẵn những cột đoán được theo tên. */
export const vertexRule = (label, columns) => ({
    label: label.name,
    id: customId(label) ? guess(columns, '~id', 'id') : undefined,
    fields: match(label, columns),
    exists: 'MERGE',
    merges: {},
});

export const edgeRule = (label, columns, vertices) => ({
    label: label.name,
    source: ends(vertices.find(one => one.name === label.source_label), columns, BEGIN),
    target: ends(vertices.find(one => one.name === label.target_label), columns, END),
    fields: match(label, columns),
    exists: 'MERGE',
    merges: {},
});

const NUMBERS = ['BYTE', 'INT', 'LONG', 'FLOAT', 'DOUBLE'];

/** Những cách gộp dùng được với thuộc tính này. */
export const mergesFor = ({data_type: type, cardinality}) => {
    if (cardinality !== 'SINGLE') return ['OVERRIDE', 'UNION', 'APPEND', 'INTERSECTION', 'ELIMINATE'];
    if (NUMBERS.includes(type)) return ['OVERRIDE', 'SUM', 'BIGGER', 'SMALLER'];
    return type === 'BLOB' ? ['OVERRIDE'] : ['OVERRIDE', 'BIGGER', 'SMALLER'];
};

const chosen = object => Object.fromEntries(Object.entries(object ?? {}).filter(([, value]) => value));

const cleanRule = ({label, id, source, target, fields, exists, merges}) => {
    const used = chosen(fields);
    const ways = exists === 'MERGE' ? Object.entries(chosen(merges)).filter(([name, way]) => used[name] && way !== 'OVERRIDE') : [];
    return {label, id, source, target, fields: used, exists, merges: Object.fromEntries(ways)};
};

/** Bảng chữ cần thay: máy chủ giữ theo cột, còn màn hình sửa theo từng dòng. */
export const readValues = values => Object.entries(values ?? {})
    .flatMap(([column, words]) => Object.entries(words).map(([from, to]) => ({column, from, to})));

const writeValues = rows => {
    const values = {};
    (rows ?? []).filter(row => row?.column && row.from).forEach(({column, from, to}) => {
        values[column] = {...values[column], [from]: to ?? ''};
    });
    return values;
};

/** Lịch chạy của một việc, thành những gì chọn được trên màn hình. */
export const readSchedule = job => {
    const plan = readPlan(job?.schedule === 'CRON' ? job.cron : undefined);
    const kind = {MANUAL: 'none', LIVE: 'live'}[job?.schedule ?? 'MANUAL'] ?? plan.kind;
    return {...plan, kind, enabled: job?.schedule === 'CRON' ? job.enabled : true, only_new: job?.only_new ?? false};
};

/** Nội dung gửi lên máy chủ, từ các quy tắc và những gì điền trong biểu mẫu. */
export const writeJob = ({vertices, edges}, form) => {
    const cron = !['none', 'live'].includes(form.kind);
    return {
        name: form.name,
        datasource_id: form.datasource_id,
        mapping: {
            vertices: vertices.map(cleanRule),
            edges: edges.map(cleanRule),
            null_values: form.null_values ?? [],
            date_format: form.date_format || null,
            decimal_comma: Boolean(form.decimal_comma),
            list_separator: form.list_separator || ',',
            values: writeValues(form.values),
            max_errors: form.max_errors,
        },
        only_new: Boolean(form.only_new),
        schedule: cron ? 'CRON' : {none: 'MANUAL', live: 'LIVE'}[form.kind],
        cron: cron ? writePlan(form) : null,
        enabled: cron && form.enabled !== false,
    };
};

export const running = run => ['WAITING', 'RUNNING'].includes(run?.status);

export const resumable = run => ['FAILED', 'STOPPED'].includes(run?.status);
