/** Đổi những gì đã nhập thành tham số gửi cho máy chủ. */

import _ from 'lodash';

export const pathOf = name => [].concat(name);

const isBlank = value => value === undefined || value === null || typeof value === 'object' && _.isEmpty(value)
    || typeof value === 'string' && value.trim() === '';

const ROWS = {
    map: rows => Object.fromEntries(rows.map(({property, value}) => [property, value])),
    pairs: rows => rows.map(({vertex, other}) => [vertex, other]),
};

const valueOf = (field, value) => {
    if (field.kind === 'group') return toRequest(field.item, value);
    if (field.kind === 'list') {
        const rows = (value || []).map(row => toRequest([...field.item, ...(field.more || [])], row)).filter(row => !isBlank(row));
        return field.as ? ROWS[field.as](rows) : rows;
    }
    return typeof value === 'string' ? value.trim() : value;
};

/** Ô để trống thì không gửi, máy chủ sẽ dùng giá trị mặc định. */
export const toRequest = (fields, values) => {
    const request = {};
    for (const field of fields) {
        const value = valueOf(field, _.get(values, pathOf(field.name)));
        if (!isBlank(value)) _.set(request, pathOf(field.name), value);
    }
    return request;
};

const labels = fields => Object.assign({}, ...fields.map(({name, label, item = [], more = []}) => (
    {...labels([...item, ...more]), [_.last(pathOf(name))]: label})));

/** Lời báo lỗi của máy chủ gọi tham số bằng tên kỹ thuật, còn người dùng chỉ thấy tên ô. */
export const explain = (message, {fields = [], more = []} = {}, t) => {
    const known = labels([...fields, ...more]);
    return message?.replace(/'([\w.]+)'/g, (all, name) => Object.hasOwn(known, name) ? `"${t(`analysis.algorithm.field.${known[name]}`)}"` : all);
};

/** Giá trị có sẵn trong các ô khi mới mở. */
export const startValues = fields => {
    const values = {};
    for (const {kind, name, initial, item, more = [], least} of fields) {
        const value = kind === 'group' ? startValues(item)
            : kind === 'list' ? _.times(least || 0, () => startValues([...item, ...more])) : initial;
        if (value !== undefined) _.set(values, pathOf(name), value);
    }
    return values;
};
