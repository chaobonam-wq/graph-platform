import i18n from '../../i18n';
import {isMoment, writeDate, writeDay, writeExactTime, writeTime} from './moment';

afterEach(() => i18n.changeLanguage('en-US'));

test('viết ngày theo thói quen của người Việt', async () => {
    await i18n.changeLanguage('vi-VN');
    expect(writeDay('2026-12-24 10:05:30')).toBe('24/12/2026');
    expect(writeTime('2026-12-24 10:05:30')).toBe('24/12/2026 10:05');
    expect(writeExactTime('2026-12-24 10:05:30.123')).toBe('24/12/2026 10:05:30');
    expect(writeDate('2012-03-05 00:00:00')).toBe('05/03/2012');
    expect(writeDate('2012-03-05 07:30:00')).toBe('05/03/2012 07:30');
});

test('tiếng Anh giữ thứ tự năm, tháng, ngày', async () => {
    await i18n.changeLanguage('en-US');
    expect(writeTime('2026-12-24 10:05:30')).toBe('2026-12-24 10:05');
});

test('không phải ngày thì giữ nguyên', () => {
    expect(writeTime(undefined)).toBeUndefined();
    expect(writeDay('hôm qua')).toBe('hôm qua');
    expect(isMoment('2026-12-24')).toBe(false);
    expect(isMoment('2026-12-24 10:05:30')).toBe(true);
});
