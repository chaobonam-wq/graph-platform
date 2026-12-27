import i18n from 'i18next';
import {briefOf, detailsOf, isCode, nameOf, spokenAmount, titled, writeField} from './vertexText';

const person = {primary_keys: ['mã'], style: {display_fields: ['họ_tên']}};
const vertex = {id: '1:NV01', properties: {mã: 'NV01', họ_tên: 'Người mẫu 1', tuổi: 30, '~pagerank': 0.12}};

test('tên lấy từ thuộc tính được chọn để hiện', () => {
    expect(nameOf(vertex, person)).toBe('Người mẫu 1');
});

test('phần còn lại không kể tên và kết quả thuật toán', () => {
    expect(detailsOf(vertex, person)).toEqual([['mã', 'NV01'], ['tuổi', 30]]);
});

test('giá trị viết để đọc: có không, số dài có dấu phân cách, mã thì giữ nguyên', async () => {
    await i18n.init({lng: 'vi-VN', resources: {'vi-VN': {translation: {common: {yes: 'Có', no: 'Không'}}}}});
    expect(writeField('hút_thuốc', false)).toBe('Không');
    expect(writeField('lương', 12500000)).toBe('12.500.000');
    expect(writeField('cân_nặng', 43.7)).toBe('43,7');
    expect(writeField('năm_sinh', 1994)).toBe('1994');
    expect(writeField('mã_số_thuế', 101234567)).toBe('101234567');
    expect(writeField('điểm', [10000, 9])).toBe('10.000, 9');
    expect(writeField('ngày', '2026-12-24 00:00:00')).toBe('24/12/2026');
});

test('đỉnh chỉ có mã thì được kể thêm vài thông tin', () => {
    const trip = {primary_keys: ['mã'], style: {display_fields: ['mã']}};
    expect(['CD1', '0100105215', '00F-17352', 'Sao Mai', 'Bình', 'Lớp 12A'].map(isCode)).toEqual([true, true, true, false, false, false]);
    expect(briefOf({id: 1, properties: {mã: 'CD1', số_ngày: 3, đi_bằng: 'Ô tô', lý_do: 'Du lịch'}}, trip, 2)).toBe('số ngày: 3 · đi bằng: Ô tô');
});

test('số tiền lớn đọc theo cách nói thường ngày, mã số và số nhỏ thì không', async () => {
    await i18n.changeLanguage('vi-VN');
    expect(spokenAmount('số_tiền', 108_500_000)).toBe('108,5 triệu');
    expect(spokenAmount('giá', 2_000_000_000)).toBe('2 tỷ');
    expect(spokenAmount('lương', 900_000)).toBe('');
    expect(spokenAmount('số_tài_khoản', 9_000_004_795)).toBe('');
    expect(spokenAmount('số_tiền', '108500000')).toBe('');
});

test('nhãn viết hoa chữ đầu và bỏ gạch dưới', () => {
    expect(titled('làm_việc_tại')).toBe('Làm việc tại');
    expect(titled('địa_chỉ')).toBe('Địa chỉ');
    expect(titled(undefined)).toBe('');
});
