/** Đọc một file CSV nhỏ thành các dòng, mỗi dòng là danh sách ô. Hiểu ô có ngoặc kép, dấu phẩy và dấu chấm phẩy. */
export const parseCsv = text => {
    const source = text.replace(/^\uFEFF/, '');
    const first = source.slice(0, (source.indexOf('\n') + 1 || source.length + 1) - 1);
    const separator = first.split(';').length > first.split(',').length ? ';' : ',';
    const rows = [];
    let row = [];
    let cell = '';
    let quoted = false;
    const endCell = () => {
        row.push(cell.trim());
        cell = '';
    };
    const endRow = () => {
        endCell();
        if (row.some(Boolean)) rows.push(row);
        row = [];
    };
    for (let i = 0; i < source.length; i++) {
        const char = source[i];
        if (quoted) {
            if (char !== '"') cell += char;
            else if (source[i + 1] === '"') cell += source[++i];
            else quoted = false;
        }
        else if (char === '"') quoted = true;
        else if (char === separator) endCell();
        else if (char === '\n') endRow();
        else if (char !== '\r') cell += char;
    }
    endRow();
    return rows;
};

const COLUMNS = ['username', 'password', 'nickname', 'description'];

/** Dòng đầu là tên cột nếu ô đầu tiên là "username", nếu không thì các cột theo đúng thứ tự trong COLUMNS. */
export const readAccounts = text => {
    const rows = parseCsv(text);
    const titled = rows[0]?.[0].toLowerCase() === 'username';
    const names = titled ? rows[0].map(name => name.toLowerCase()) : COLUMNS;
    return rows.slice(titled ? 1 : 0).map(row => Object.fromEntries(
        COLUMNS.map(name => [name, row[names.indexOf(name)] ?? ''])
    ));
};
