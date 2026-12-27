import _ from 'lodash';

// Tên thuộc tính trong dữ liệu người dùng có thể trùng với cờ nội bộ của thư viện.
export const isBigNumber = value => value?._isBigNumber === true && typeof value.isInteger === 'function';

/**
 * Số dài được đọc thành BigNumber để không mất chữ số. Để vẽ và so sánh thì số thập phân đổi về số thường là đủ, còn số
 * nguyên (có thể là ID) thì giữ nguyên từng chữ số.
 */
export const plainNumbers = value => {
    if (isBigNumber(value)) return value.isInteger() ? value.toFixed() : value.toNumber();
    if (Array.isArray(value)) return value.map(plainNumbers);
    return _.isPlainObject(value) ? _.mapValues(value, plainNumbers) : value;
};
