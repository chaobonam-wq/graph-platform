/**
 * Ngày giờ máy chủ gửi về ("2026-12-24 10:05:30") viết cho người đọc.
 *
 * Tiếng Việt viết 24/12/2026. Tiếng Anh giữ thứ tự năm-tháng-ngày, vì ngày và tháng dễ đọc ngược.
 */

import i18n from 'i18next';

const MOMENT = /^(\d{4})-(\d{2})-(\d{2})(?:[ T](\d{2}:\d{2})(:\d{2})?(?:\.\d+)?)?$/;

const write = (text, take) => {
    const found = MOMENT.exec(text ?? '');
    if (!found) return text;
    const [, year, month, day, time = '00:00', second = ':00'] = found;
    return `${i18n.language?.startsWith('vi') ? `${day}/${month}/${year}` : `${year}-${month}-${day}`}${take(time, second)}`;
};

export const writeDay = text => write(text, () => '');

export const writeTime = text => write(text, time => ` ${time}`);

/** Có cả giây, cho nhật ký và các lượt chạy. */
export const writeExactTime = text => write(text, (time, second) => ` ${time}${second}`);

/** Giá trị kiểu ngày trong đồ thị: giờ chỉ viết khi có. */
export const writeDate = text => write(text, time => (time === '00:00' ? '' : ` ${time}`));

/** Có đúng là ngày kèm giờ, như máy chủ viết không. */
export const isMoment = text => typeof text === 'string' && text.length > 10 && MOMENT.test(text);
