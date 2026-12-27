/** Viết đỉnh và cạnh thành chữ cho người không cần biết ID hay tên kỹ thuật. */

import i18n from 'i18next';
import {isMoment, writeDate} from '../format/moment';

/** Tên trong schema hay viết liền bằng gạch dưới: "làm_ở" đọc là "làm ở". */
export const readable = name => String(name ?? '').replaceAll('_', ' ');

/** Viết hoa chữ đầu, để làm nhãn hoặc tên mục: "làm việc tại" thành "Làm việc tại". */
export const titled = name => {
    const text = readable(name);
    return text.charAt(0).toLocaleUpperCase('vi') + text.slice(1);
};

/** JSON không viết được BigInt, gặp là báo lỗi. */
const writeBig = (_, value) => typeof value === 'bigint' ? String(value) : value;

export const writeValue = value => {
    if (Array.isArray(value)) return value.map(writeValue).join(', ');
    if (isMoment(value)) return writeDate(value);
    // Số rất lớn được giữ trong một đối tượng riêng, có toFixed như số thường.
    if (value !== null && typeof value === 'object') return typeof value.toFixed === 'function' ? value.toFixed() : JSON.stringify(value, writeBig);
    return String(value ?? '');
};

/** Số nhỏ hơn thế này, như năm sinh hay tuổi, viết liền vẫn đọc được. */
const LONG_NUMBER = 10_000;
/** Những con số dùng để gọi tên chứ không để đếm, chấm phân cách vào thì sai. */
const CODE = /(^|[ _])(mã|id|code|phone|cccd|cmnd|điện thoại|điện_thoại|tài khoản|tài_khoản)([ _]|$)/i;

/** Giá trị của một thuộc tính, viết để đọc chứ không để sửa: Có/Không thay cho true/false, 12.500.000 thay cho 12500000. */
export const writeField = (key, value) => {
    if (Array.isArray(value)) return value.map(one => writeField(key, one)).join(', ');
    if (typeof value === 'boolean') return i18n.t(value ? 'common.yes' : 'common.no');
    if (typeof value !== 'number' || CODE.test(key)) return writeValue(value);
    return value.toLocaleString(i18n.language, {maximumFractionDigits: 6, useGrouping: Math.abs(value) >= LONG_NUMBER});
};

const MILLION = 1_000_000;
const BILLION = 1_000_000_000;

/** Số tiền lớn đọc theo cách nói thường ngày: 108.500.000 là "108,5 triệu". Số nhỏ, mã và ngôn ngữ khác thì trả về chuỗi rỗng. */
export const spokenAmount = (key, value) => {
    if (typeof value !== 'number' || CODE.test(key) || Math.abs(value) < MILLION || !i18n.language?.startsWith('vi')) return '';
    const [unit, name] = Math.abs(value) >= BILLION ? [BILLION, 'tỷ'] : [MILLION, 'triệu'];
    return `${(value / unit).toLocaleString('vi-VN', {maximumFractionDigits: 2})} ${name}`;
};

const nameFields = label => {
    const chosen = (label?.style?.display_fields ?? []).filter(field => !field.startsWith('~'));
    return chosen.length > 0 ? chosen : label?.primary_keys ?? [];
};

/** @param label loại đỉnh, như máy chủ trả về */
export const nameOf = (vertex, label) => {
    const values = vertex.properties ?? {};
    const name = nameFields(label).map(field => writeValue(values[field])).filter(Boolean).join(' - ');
    return name || Object.values(values).find(value => typeof value === 'string' && value) || String(vertex.id);
};

/** "CD00231", "0100105215" là mã chứ không phải tên: phải nói thêm nó là gì, không thì chẳng ai hiểu. */
export const isCode = name => /\d/.test(name) && !/\s/.test(name);

/** Kết quả thuật toán được ghi lên đỉnh dưới tên bắt đầu bằng dấu ngã, ví dụ ~pagerank. Đó không phải dữ liệu người dùng nhập. */
export const isComputed = key => key.startsWith('~');

/** Vài thông tin đầu tiên, viết trên một dòng. */
export const briefOf = (vertex, label, count) =>
    detailsOf(vertex, label).slice(0, count).map(([key, value]) => `${readable(key)}: ${writeField(key, value)}`).join(' · ');

/** Các thuộc tính còn lại, sau khi bỏ những cái đã nằm trong tên và các kết quả thuật toán. */
export const detailsOf = (vertex, label) => {
    const used = nameFields(label);
    return Object.entries(vertex.properties ?? {}).filter(([key]) => !used.includes(key) && !isComputed(key));
};
