/** Tên dùng trong địa chỉ web và câu lệnh, đặt từ tên người dùng gõ: "Khách hàng 2026" thành "khach_hang_2026". */
const technicalName = text => {
    const plain = String(text ?? '').normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase()
        .replace(/[^a-z0-9]+/g, '_').replace(/^_+|_+$/g, '');
    return (/^[a-z]/.test(plain) || !plain ? plain : `g_${plain}`).slice(0, 48).replace(/_+$/, '');
};

export default technicalName;
