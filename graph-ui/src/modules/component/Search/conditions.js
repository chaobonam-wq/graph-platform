/** Đổi các điều kiện của biểu mẫu thành điều kiện máy chủ hiểu. */

const PROPERTY_RULES = {
    TEXT: ['contains', 'eq', 'neq'],
    BOOLEAN: ['eq'],
    BLOB: [],
};
const ORDERED = ['eq', 'neq', 'gt', 'gte', 'lt', 'lte', 'ltelte'];
/** Có chứa: mọi từ đều có mặt, không cần đúng dấu hay chữ hoa. */
const OPERATORS = {contains: 'search'};

export const rulesOf = type => PROPERTY_RULES[type ?? 'TEXT'] ?? ORDERED;

/** Những loại cạnh mà đỉnh loại này có thể có, theo chiều đang chọn. */
export const touching = (edges = [], vertexLabel, direction = 'BOTH') => edges.filter(({source_label: source, target_label: target}) =>
    direction !== 'IN' && source === vertexLabel || direction !== 'OUT' && target === vertexLabel);

/** Thuộc tính so được của các loại cạnh này, mỗi tên một lần. */
export const propertiesOf = edges => [...new Map(edges.flatMap(({properties}) => properties ?? [])
    .filter(({data_type: type}) => type !== 'BLOB').map(one => [one.name, one])).values()];

export const readConditions = (conditions = []) => conditions.flatMap(({key, rule, value}) => (rule === 'ltelte'
    ? [{key, operator: 'gte', value: value[0]}, {key, operator: 'lte', value: value[1]}]
    : [{key, operator: OPERATORS[rule] ?? rule, value}]));
