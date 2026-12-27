import technicalName from './technicalName';

test.each([
    ['Khách hàng 2026', 'khach_hang_2026'], ['  Đơn đặt – hàng ', 'don_dat_hang'], ['2026 doanh thu', 'g_2026_doanh_thu'], ['', ''], ['数据', ''], [`${'a'.repeat(47)} b`, 'a'.repeat(47)],
])('%s thành %s', (text, name) => expect(technicalName(text)).toBe(name));
