/** Tìm theo tên. Gõ không dấu thì tìm bất kể dấu, gõ có dấu thì tìm đúng dấu đó. Máy chủ cũng tìm theo cách này. */

const tidy = text => String(text ?? '').normalize('NFC').toLowerCase();

const plain = text => text.normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd');

export const matches = (text, query) => {
    const wanted = tidy(query).trim();
    const whole = tidy(text);
    return (plain(wanted) === wanted ? plain(whole) : whole).includes(wanted);
};

/** Đưa vào showSearch của ô chọn: tìm theo chữ người dùng nhìn thấy, không theo mã bên trong. */
export const byLabel = {filterOption: (typed, option) => matches(option?.label ?? option?.value, typed)};

/** Như trên, cho ô chọn nhiều cấp: khớp ở cấp nào cũng được. */
export const byPath = {filter: (typed, path) => path.some(option => matches(option.label, typed))};
