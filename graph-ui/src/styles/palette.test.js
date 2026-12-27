import {KIND_COLORS, inkOn} from './palette';

test('no two kinds share a colour', () => {
    expect(new Set(KIND_COLORS).size).toBe(KIND_COLORS.length);
    KIND_COLORS.forEach(color => expect(color).toMatch(/^#[\da-f]{6}$/));
});

test('writes dark on light colours and white on everything else', () => {
    expect(inkOn('#e6bd55')).toBe('#16282b');
    expect(inkOn('#FFFFFF')).toBe('#16282b');
    expect(inkOn('#0a9aa6')).toBe('#ffffff');
    expect(inkOn('#000000')).toBe('#ffffff');
    // Màu viết kiểu khác thì không đoán.
    expect(inkOn('red')).toBe('#ffffff');
    expect(inkOn(undefined)).toBe('#ffffff');
});
