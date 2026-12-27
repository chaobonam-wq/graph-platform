import {readFileSync} from 'node:fs';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Flow from './Flow';
import {idOf, partsOf, replay} from './replay';

const mockT = (key, values) => (values ? `${key} ${Object.values(values).join('/')}` : key);
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t: mockT})}));

const script = JSON.parse(readFileSync('public/huong-dan/mo-phong/kho-ban-hang.json', 'utf8'));

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
});

test('dựng lại cảnh: thêm, đọc, xóa, và xếp theo khóa như trong kho', () => {
    const small = {
        tables: {a: {rows: [['1', 'An']]}, b: {sorted: true}},
        steps: [{part: 'Ghi', add: {b: [{key: ['2', 'x']}, {key: ['1', 'y']}]}}, {read: {b: ['1 | y']}}, {part: 'Xóa', remove: {a: ['1']}}],
    };
    const seen = at => Object.fromEntries(Object.entries(replay(small, at)).map(([name, rows]) => [name, rows.map(({id, mark}) => `${id} ${mark}`)]));
    expect(seen(0)).toEqual({a: ['1 undefined'], b: []});
    expect(seen(1)).toEqual({a: ['1 undefined'], b: ['1 | y new', '2 | x new']});
    expect(seen(2).b).toEqual(['1 | y read', '2 | x undefined']);
    expect(seen(3).a).toEqual([]);
    expect(partsOf(small.steps)).toEqual([{part: 'Ghi', at: 1}, {part: 'Xóa', at: 3}]);
});

test('kịch bản kho bán hàng: chỉ đọc và xóa những dòng đang có, bảng nào cũng có chỗ đứng', () => {
    const wrong = script.steps.flatMap(({read = {}, remove = {}}, at) => {
        const before = replay(script, at);
        const after = replay(script, at + 1);
        const missing = (scene, asked) => Object.entries(asked).flatMap(([name, ids]) => ids.filter(id => !scene[name].some(row => row.id === id)));
        return [...missing(after, read), ...missing(before, remove)].map(id => `bước ${at + 1}: ${id}`);
    });
    expect(wrong).toEqual([]);
    expect(script.places.flatMap(({tables}) => tables).toSorted()).toEqual(Object.keys(script.tables).toSorted());
    expect(idOf(script.tables[Object.keys(script.tables)[0]].rows[0])).toBeTruthy();
});

test('bấm tới, bấm lùi, nhảy tới một phần', async () => {
    global.fetch = jest.fn().mockResolvedValue({ok: true, json: () => Promise.resolve(script)});
    render(<Flow file='mo-phong/kho-ban-hang.json' />);
    const place = at => screen.findByText(`help.replay.place ${at}/${script.steps.length}`);
    await place(0);
    expect(fetch).toHaveBeenCalledWith('/huong-dan/mo-phong/kho-ban-hang.json');
    await userEvent.click(screen.getByRole('button', {name: /forward/}));
    await place(1);
    expect(within(screen.getByRole('region')).getByText(script.steps[0].title)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', {name: /back/}));
    await place(0);
    const last = partsOf(script.steps).at(-1);
    await userEvent.click(screen.getByText(last.part));
    await place(last.at);
    await userEvent.click(screen.getByRole('button', {name: /restart/}));
    await place(0);
});
