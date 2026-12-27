/** Giá trị của một ô viết thành chữ, dùng để xếp thứ tự và cho những ô không cần trình bày. */

import {isJsonBigNumber, projectJsonValue} from '../Home/utils';

export const isElement = value => value !== null && typeof value === 'object' && !isJsonBigNumber(value)
    && 'id' in value && typeof value.label === 'string'
    && value.properties !== null && typeof value.properties === 'object';

const describeElement = ({label, properties}) => {
    const values = Object.entries(properties)
        .map(([name, value]) => `${name}: ${renderTableCell(value)}`).join(', ');
    return values ? `${label} (${values})` : label;
};

export function renderTableCell(value) {
    if (typeof value === 'string') {
        return value;
    }
    if (typeof value === 'bigint') {
        return value.toString();
    }
    if (isJsonBigNumber(value)) {
        return value.toString();
    }
    if (value === undefined) {
        return '';
    }
    if (value === null) {
        return 'null';
    }
    if (isElement(value)) {
        return describeElement(value);
    }
    // A path is a list too: vertex, edge, vertex…
    if (Array.isArray(value) && value.length) {
        const path = value.every(isElement) && value.some(item => 'source' in item);
        return value.map(renderTableCell).join(path ? ' → ' : ', ');
    }
    if (typeof value === 'object') {
        return JSON.stringify(projectJsonValue(value));
    }
    return String(value);
}
