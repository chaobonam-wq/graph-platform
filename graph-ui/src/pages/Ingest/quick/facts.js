/** Xem các dòng đầu của file để biết mỗi cột chứa gì: kiểu dữ liệu, có lặp không, có trống không. Không dính tới giao diện. */

const WHOLE = /^-?(0|[1-9]\d{0,17})$/;
const POINT = /^-?(0|[1-9]\d*)(\.\d+)?$/;
/** Kiểu viết số của Việt Nam: 1.234.567,8. */
const COMMA = /^-?(\d{1,3}(\.\d{3})+|0|[1-9]\d*)(,\d+)?$/;
const DATES = [
    {format: null, test: text => /^\d{4}-\d{2}-\d{2}([ T]\d{2}:\d{2}(:\d{2})?)?$/.test(text)},
    {format: 'd/M/yyyy', test: text => dayMonth(text, '/')},
    {format: 'd-M-yyyy', test: text => dayMonth(text, '-')},
];

function dayMonth(text, mark) {
    const [day, month, year, ...more] = text.split(mark);
    return more.length === 0 && /^\d{1,2}$/.test(day) && /^\d{1,2}$/.test(month ?? '') && /^\d{4}$/.test(year ?? '') && day <= 31 && month <= 12;
}

/** Ngày này có thật trong lịch không: 31/02 viết đúng kiểu nhưng máy chủ sẽ không nhận. */
export const inCalendar = (value, format) => {
    const parts = value.split(/[-/ T]/).slice(0, 3).map(Number);
    const [year, month, day] = format ? parts.reverse() : parts;
    return new Date(Date.UTC(year, month - 1, day)).getUTCDate() === day;
};

/** Giá trị này có viết theo kiểu ấy không. */
export const reads = (value, type, {comma, dateFormat}) => {
    if (type === 'LONG') return WHOLE.test(value) || (comma && COMMA.test(value) && !value.includes(','));
    if (type === 'DOUBLE') return (comma ? COMMA : POINT).test(value);
    if (type === 'BOOLEAN') return /^(true|false)$/i.test(value);
    if (type === 'DATE') return DATES.find(({format}) => format === dateFormat).test(value);
    return true;
};

/** Ít nhất nửa số giá trị như thế. Cột trống thì sao cũng được. */
export const mostly = (values, test) => values.filter(test).length * 2 >= values.length;

const typeOf = (values, comma) => {
    const all = test => values.length > 0 && values.every(test);
    if (all(text => WHOLE.test(text))) return {type: 'LONG'};
    if (comma && all(text => COMMA.test(text))) return {type: values.some(text => text.includes(',')) ? 'DOUBLE' : 'LONG'};
    if (!comma && all(text => POINT.test(text))) return {type: 'DOUBLE'};
    if (all(text => /^(true|false)$/i.test(text))) return {type: 'BOOLEAN'};
    const date = DATES.find(({test}) => all(test));
    return date ? {type: 'DATE', dateFormat: date.format} : {type: 'TEXT'};
};

/** Các giá trị viết theo cùng vài dáng, như NG01, NG02 hay 1, 2, 3. Mã thì như vậy, còn họ tên thì mỗi người một dáng. */
const isUniform = values => {
    const shapes = new Set(values.map(value => value.replace(/\d+/g, '9'))).size;
    return shapes === 1 || (shapes < 20 && shapes * 2 <= values.length);
};

export const text = value => (value !== null && typeof value === 'object' ? JSON.stringify(value) : String(value ?? '').trim());

/**
 * Xem các dòng đầu để biết mỗi cột chứa gì.
 *
 * @param seen {columns, rows} như máy chủ trả về khi xem thử
 * @param delimiter dấu ngăn cột; Excel tiếng Việt ghi file bằng dấu chấm phẩy và viết số lẻ bằng dấu phẩy
 */
export const describe = (seen, delimiter) => {
    const rows = seen.rows.filter(row => !row.problem);
    const filled = seen.columns.map(name => ({name, values: rows.map(row => text(row.cells?.[name])).filter(Boolean)}));
    const any = test => filled.some(({values}) => values.length > 0 && values.every(value => COMMA.test(value) || POINT.test(value)) && values.some(test));
    const comma = any(value => COMMA.test(value) && !POINT.test(value)) || (delimiter === ';' && !any(value => POINT.test(value) && !COMMA.test(value)));
    const columns = filled.map(({name, values}) => ({
        name, ...typeOf(values, comma), values, filled: values.length, distinct: new Set(values).size, sample: [...new Set(values)].slice(0, 3),
        longest: Math.max(0, ...values.map(value => value.length)), uniform: isUniform(values),
    }));
    // Một việc nhập chỉ có một kiểu viết ngày, nên cột viết ngày theo kiểu khác đành để là chữ.
    const dateFormat = (columns.find(({type}) => type === 'DATE')
        ?? DATES.map(({format, test}) => ({dateFormat: format, found: columns.some(({values}) => values.length > 0 && mostly(values, test))})).find(({found}) => found))
        ?.dateFormat ?? null;
    return {
        comma, dateFormat, rows: rows.length,
        columns: columns.map(column => (column.type === 'DATE' && column.dateFormat !== dateFormat ? {...column, type: 'TEXT'} : column)),
    };
};
