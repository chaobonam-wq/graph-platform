import {timelineOf} from './timeline';

const me = {id: '1', label: 'người', properties: {họ_tên: 'An', ngày_sinh: '1990-05-01 00:00:00'}};
const visit = {id: '2', label: 'lượt_khám', properties: {ngày_khám: '2025-03-02 00:00:00'}};
const friend = {id: '3', label: 'người', properties: {ngày_sinh: '1991-01-01 00:00:00'}};
const firm = {id: '4', label: 'tổ_chức', properties: {ngày_thành_lập: '1980-01-01 00:00:00'}};
const vertices = new Map([visit, friend, firm].map(one => [one.id, one]));

test('collects dates of the vertex, its relations and what they lead to, newest first', () => {
    const events = timelineOf(me, [
        {id: 'a', source: '2', target: '1', properties: {}},
        {id: 'b', source: '1', target: '3', properties: {}},
        {id: 'c', source: '1', target: '4', properties: {từ_ngày: '2015-06-01 00:00:00', năm_vào: 2015, lương: 2020}},
    ], vertices);
    expect(events.map(({year, key, other}) => [year, key, other?.id])).toEqual([
        ['2025', 'ngày_khám', '2'],
        // Biết rõ ngày thì đứng trước việc chỉ biết năm. "lương: 2020" không phải năm.
        ['2015', 'từ_ngày', '4'],
        ['2015', 'năm_vào', '4'],
        ['1990', 'ngày_sinh', undefined],
    ]);
});

test('ignores computed values and vertices it does not know', () => {
    expect(timelineOf({id: '1', label: 'x', properties: {'~ngày': '2020-01-01 00:00:00'}},
        [{id: 'a', source: '1', target: '9', properties: undefined}], vertices)).toEqual([]);
});
