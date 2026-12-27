const UNITS = ['B', 'KB', 'MB', 'GB', 'TB', 'PB'];

/** Dung lượng viết gọn, ví dụ 1536 thành "1,5 KB". */
export const size = (bytes, language) => {
    let value = Number(bytes) || 0;
    let unit = 0;
    while (value >= 1024 && unit < UNITS.length - 1) {
        value /= 1024;
        unit++;
    }
    return `${value.toLocaleString(language, {maximumFractionDigits: value < 10 && unit > 0 ? 1 : 0})} ${UNITS[unit]}`;
};

export const percent = (part, language) => (Number(part) || 0).toLocaleString(language, {style: 'percent', maximumFractionDigits: 0});

export const number = (value, language) => (Number(value) || 0).toLocaleString(language, {maximumFractionDigits: 1});

/** Khoảng thời gian ngắn, viết bằng một đơn vị cho dễ so: "35 ms", "1,2 giây", "3,5 phút". */
export const took = (milliseconds, t, language) => {
    const value = Math.max(0, Number(milliseconds) || 0);
    const [unit, length] = value < 1000 ? ['milliseconds', 1] : value < 60_000 ? ['seconds', 1000] : ['minutes', 60_000];
    return t(`admin.time.${unit}`, {value: (value / length).toLocaleString(language, {maximumFractionDigits: 1})});
};

/** Khoảng thời gian tính bằng mili giây, tách thành ngày, giờ, phút, giây và chỉ giữ hai phần lớn nhất. */
export const span = (milliseconds, t) => {
    const seconds = Math.max(0, Math.round((Number(milliseconds) || 0) / 1000));
    const parts = [['day', 86400], ['hour', 3600], ['minute', 60], ['second', 1]];
    const words = [];
    let left = seconds;
    for (const [name, length] of parts) {
        const count = Math.floor(left / length);
        left %= length;
        if (count > 0) words.push(t(`admin.time.${name}`, {count}));
    }
    return words.slice(0, 2).join(' ') || t('admin.time.second', {count: 0});
};
