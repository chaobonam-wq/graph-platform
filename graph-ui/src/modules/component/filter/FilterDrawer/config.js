/** Những phép so sánh dùng được với từng kiểu dữ liệu, và cách đổi biểu mẫu thành điều kiện lọc. */

const ORDER = ['eq', 'neq', 'gt', 'gte', 'lt', 'lte', 'ltelte'];
const PROPERTY = 'property:';

export const rulesOf = type => {
    if (type === 'BOOLEAN' || type === 'LABEL') return ['eq', 'neq'];
    return type === 'TEXT' || type === undefined ? ['eq', 'contains', 'neq', 'notcontains'] : ORDER;
};

const labelsOf = (type, labels) => (type === 'edge' ? labels?.edges : labels?.vertices) ?? [];

/** Những thứ có thể lọc của đỉnh hoặc cạnh: loại, ID, rồi tới các thuộc tính đang được dùng. */
export const fieldsOf = (type, labels) => {
    const names = new Map(labelsOf(type, labels).flatMap(({properties}) => properties ?? []).map(one => [one.name, one.data_type]));
    return [{value: 'label', type: 'LABEL'}, {value: 'id', type: 'TEXT'},
        ...[...names].filter(([, dataType]) => dataType !== 'BLOB').map(([name, dataType]) => ({value: PROPERTY + name, name, type: dataType}))];
};

export const typeOf = (type, field, labels) => fieldsOf(type, labels).find(({value}) => value === field)?.type;

export const labelNames = (type, labels) => labelsOf(type, labels).map(({name}) => name);

export const readRules = ({logic = 'and', conditions}, labels) => {
    const read = wanted => conditions.filter(({type}) => type === wanted).map(({type, field, rule, value}) => ({
        type, rule, value,
        op_type: field.startsWith(PROPERTY) ? 'property' : field,
        property: field.startsWith(PROPERTY) ? field.slice(PROPERTY.length) : undefined,
        data_type: typeOf(type, field, labels),
    }));
    return {logic, rules: {vertex: read('vertex'), edge: read('edge')}};
};
