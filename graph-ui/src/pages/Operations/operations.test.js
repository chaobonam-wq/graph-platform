import {describePlan, readPlan, writePlan} from './backup/plan';
import {safety} from './cluster/safety';
import {number, percent, size, span} from '../../utils/format/units';

test.each([
    ['0 30 2 * * *', {kind: 'daily', time: '02:30'}],
    ['0 5 23 * * FRI', {kind: 'weekly', time: '23:05', day: 'FRI'}],
    ['0 0 */6 * * *', {kind: 'custom'}],
])('đọc rồi viết lại lịch %s thì không đổi', (cron, expected) => {
    expect(readPlan(cron)).toMatchObject(expected);
    expect(writePlan(readPlan(cron))).toBe(cron);
});

test('chưa có lịch thì gợi ý hai giờ sáng', () => {
    expect(readPlan(undefined)).toMatchObject({kind: 'none', time: '02:00'});
});

test('lịch viết thành một câu', () => {
    const t = (key, values = {}) => `${key.split('.').pop()} ${Object.values(values).join(' ')}`.trim();
    expect(describePlan({cron: ''}, t)).toBe('none');
    expect(describePlan({cron: '0 30 2 * * *', keep: 7, next_at: '2026-12-25 02:30:00'}, t)).toContain('daily 02:30');
    expect(describePlan({cron: '0 0 3 * * FRI', keep: 7, next_at: '2026-12-25 03:00:00'}, t)).toContain('FRI');
    expect(describePlan(undefined, t)).toBe('');
});

test('viết số theo cách của tiếng Việt', () => {
    expect(size(1536, 'vi')).toBe('1,5 KB');
    expect(size(0, 'vi')).toBe('0 B');
    expect(size('48318382080', 'vi')).toBe('45 GB');
    expect(percent(0.256, 'vi')).toBe('26%');
    expect(number(12345.67, 'vi')).toBe('12.345,7');
});

test.each([
    [[true, true, true], {alive: 3, spare: 1}],
    [[true, true, false], {alive: 2, spare: 0}],
    [[true, true, true, true], {alive: 4, spare: 1}],
    [[true, true, true, true, true], {alive: 5, spare: 2}],
    [[true], {alive: 1, spare: 0}],
])('các máy %j thì còn dư ra %j', (states, expected) => {
    expect(safety(states.map(alive => ({alive})))).toEqual(expected);
});

test('khoảng thời gian chỉ giữ hai phần lớn nhất', () => {
    const t = (key, {count}) => `${count} ${key.split('.').pop()}`;
    expect(span(90_061_000, t)).toBe('1 day 1 hour');
    expect(span(400, t)).toBe('0 second');
});
