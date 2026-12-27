import cite from './cite';

const sources = [{number: 1}, {number: 2}];

test('tách số nguồn khỏi chữ, số liền nhau vẫn là hai nguồn', () => {
    expect(cite('An làm ở Sao Mai [1][2].', sources)).toEqual([{at: 0, text: 'An làm ở Sao Mai '}, {at: 17, number: 1}, {at: 20, number: 2}, {at: 23, text: '.'}]);
});

test('số không có trong danh sách và các dấu ngoặc khác vẫn là chữ', () => {
    expect(cite('Xem [7] và [1, 2] và a[0].', sources).every(part => part.text)).toBe(true);
    expect(cite('', sources)).toEqual([]);
});
