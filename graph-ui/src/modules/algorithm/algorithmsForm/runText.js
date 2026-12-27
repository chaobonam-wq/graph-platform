/** Đọc một lần chạy ghi trong lịch sử: viết thành chữ cho người đọc, và đưa các tham số trở lại khung nhập. */

import _ from 'lodash';
import {OLAP_GROUPS, OLTP_GROUPS} from './algorithms';
import {pathOf} from './request';

const TEXT = 'analysis.algorithm';
const GROUPS = {oltp: OLTP_GROUPS, olap: OLAP_GROUPS};

/** Đỉnh có khóa chính thì ID là "1:Nguyễn Văn An", con số đứng trước chỉ máy chủ mới cần. */
export const readableId = id => String(id).replace(/^\d+:(?=.)/, '');

const isEmpty = value => value === undefined || value === null || typeof value === 'object' && _.isEmpty(value);
const allOf = ({fields = [], item = [], more = []}) => [...fields, ...item, ...more];

/** @return null nếu nội dung không phải là một thuật toán mà giao diện này biết */
export const readRun = content => {
    let run;
    try {
        run = JSON.parse(content);
    }
    catch {
        return null;
    }
    for (const [engine, groups] of Object.entries(GROUPS)) {
        const algorithm = groups.flatMap(({items}) => items).find(({name}) => name === run?.algorithm);
        if (algorithm) return {engine, algorithm, params: run.params ?? {}};
    }
    return null;
};

const write = (field, value, t) => {
    switch (field.kind) {
        case 'vertex':
        case 'vertices':
            return [].concat(value).map(readableId).join(', ');
        case 'choice':
            return t(`${TEXT}.option.${value}`);
        case 'flag':
            return t(`${TEXT}.runs.${value ? 'yes' : 'no'}`);
        case 'group':
            return writeAll(field, value, t);
        case 'list':
            if (field.as === 'map') return Object.entries(value).map(([name, wanted]) => `${name} = ${wanted}`).join(', ');
            if (field.as === 'pairs') return value.map(pair => pair.map(readableId).join(' – ')).join('; ');
            return value.map(row => writeAll(field, row, t)).filter(Boolean).join(' → ');
        default:
            return [].concat(value).join(', ');
    }
};

/** Các ô đã nhập. Ô để nguyên giá trị có sẵn thì không nhắc lại. */
export const describe = (owner, params, t) => allOf(owner).flatMap(field => {
    const value = _.get(params, pathOf(field.name));
    if (isEmpty(value) || _.isEqual(value, field.initial)) return [];
    const text = write(field, value, t);
    return text ? [{label: t(`${TEXT}.field.${field.label}`), text}] : [];
});

const writeAll = (owner, params, t) => describe(owner, params, t).map(({label, text}) => `${label}: ${text}`).join(', ');

const ROWS = {
    map: value => Object.entries(value).map(([property, wanted]) => ({property, value: wanted})),
    pairs: value => value.map(([vertex, other]) => ({vertex, other})),
};

const valueOf = (field, value) => {
    if (field.kind === 'group') return toValues(field, value ?? {});
    if (field.kind !== 'list') return value;
    if (isEmpty(value)) return [];
    return field.as ? ROWS[field.as](value) : value.map(row => toValues(field, row));
};

/** Ngược với toRequest. Ô số bị xóa trống phải ghi rõ là trống, nếu không khung nhập sẽ điền lại giá trị có sẵn. */
export const toValues = (owner, params) => {
    const values = {};
    for (const field of allOf(owner)) {
        const value = valueOf(field, _.get(params, pathOf(field.name)));
        if (value !== undefined) _.set(values, pathOf(field.name), value);
        else if (field.kind === 'number' && field.initial !== undefined) _.set(values, pathOf(field.name), null);
    }
    return values;
};
