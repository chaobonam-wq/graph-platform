/** Dựng lại cảnh sau một bước của bản mô phỏng. Kịch bản là dữ liệu, xem `huong-dan/mo-phong/`. */

/** Dòng của kho khóa–giá trị thì nhận ra bằng khóa, dòng của bảng thường thì bằng ô đầu tiên. */
export const idOf = row => (Array.isArray(row) ? String(row[0]) : row.key.join(' | '));

/** So từng ký tự một, giống cách kho xếp khóa, chứ không theo thứ tự chữ cái tiếng Việt. */
const byKey = ([a], [b]) => (a < b ? -1 : Number(a > b));

/**
 * @param at số bước đã đi, 0 là lúc chưa làm gì
 * @returns tên bảng → các dòng, mỗi dòng kèm `mark` là `new`, `read` hoặc không có
 */
export const replay = ({tables, steps}, at) => {
    const now = Object.fromEntries(Object.entries(tables).map(([name, {rows = []}]) => [name, new Map(rows.map(row => [idOf(row), row]))]));
    steps.slice(0, at).forEach(({add = {}, remove = {}}) => {
        Object.entries(remove).forEach(([name, ids]) => ids.forEach(id => now[name].delete(id)));
        Object.entries(add).forEach(([name, rows]) => rows.forEach(row => now[name].set(idOf(row), row)));
    });
    const {add = {}, read = {}} = steps[at - 1] ?? {};
    return Object.fromEntries(Object.entries(now).map(([name, rows]) => {
        const fresh = new Set((add[name] ?? []).map(idOf));
        const mark = id => (fresh.has(id) ? 'new' : (read[name] ?? []).includes(id) ? 'read' : undefined);
        const shown = tables[name].sorted ? [...rows].sort(byKey) : [...rows];
        return [name, shown.map(([id, row]) => ({id, row, mark: mark(id)}))];
    }));
};

/** Mỗi phần của kịch bản bắt đầu ở bước nào, để nhảy thẳng tới đó. */
export const partsOf = steps => steps.flatMap(({part}, i) => (part ? [{part, at: i + 1}] : []));
