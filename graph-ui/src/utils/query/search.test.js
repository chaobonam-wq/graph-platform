import {byLabel, byPath, matches} from './search';

test.each([
    ['Đồ thị mới', 'do thi', true],
    ['Đồ thị mới', 'moi', true],
    ['Đồ thị mới', 'Mới', true],
    ['Môi trường', 'mới', false],
    ['Môi trường'.normalize('NFD'), 'môi', true],
    ['nguoi_lam', 'người', false],
    [undefined, 'a', false],
])('tìm trong %s bằng %s ra %s', (text, query, found) => {
    expect(matches(text, query)).toBe(found);
});

test('ô chọn tìm theo chữ đang hiện, không có chữ thì theo giá trị', () => {
    expect(byLabel.filterOption('mau', {value: 'sao_mai', label: 'Tập đoàn mẫu'})).toBe(true);
    expect(byLabel.filterOption('sao', {value: 'sao_mai', label: 'Tập đoàn mẫu'})).toBe(false);
    expect(byLabel.filterOption('sao', {value: 'sao_mai'})).toBe(true);
    expect(byPath.filter('tuoi', [{label: 'người'}, {label: 'tuổi'}])).toBe(true);
});
