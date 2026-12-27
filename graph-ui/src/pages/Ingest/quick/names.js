/** Đặt tên và so tên, không kể dấu và chữ hoa. */

const plain = text => String(text ?? '').normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase();
export const words = text => plain(text).split(/[^a-z0-9]+/).filter(Boolean);

/** Tên dùng được trong đồ thị: máy chủ không nhận vài dấu, còn khoảng trắng thì viết câu truy vấn rất phiền. */
export const cleanName = text => String(text ?? '').replace(/[/\\%;,\s]+/g, '_').replace(/^[~_]+|_+$/g, '');

export const sameName = (one, other) => words(one).join(' ') === words(other).join(' ');

/** Chỉ dùng để chọn sẵn cột hiện trên hình. Đoán sai thì hình hiện mã thay cho tên, dữ liệu không đổi gì. */
const NAME_WORDS = ['ten', 'name', 'hoten', 'fullname', 'title', 'tieude'];

/** Cột này có vẻ là tên gọi của dòng. */
export const isDisplayName = column => words(column).some(word => NAME_WORDS.includes(word));
