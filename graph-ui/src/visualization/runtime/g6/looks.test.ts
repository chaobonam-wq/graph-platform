import {crowdedEdge, Degrees, Spotlight, twoLines} from './looks';

test('breaks long names between words, never inside one', () => {
    expect(twoLines('Hà Nội')).toBe('Hà Nội');
    expect(twoLines('Trường Cao đẳng Nghề Thăng Long')).toBe('Trường Cao đẳng\nNghề Thăng Long');
    expect(twoLines('Câu lạc bộ những người yêu thích nấu ăn tại nhà')).toBe('Câu lạc bộ những\nngười yêu thích nấu ă…');
    expect(twoLines('Nguyễnthịthuthủyhươnggiang')).toBe('Nguyễnthịthuthủyhươnggiang');
    expect(twoLines('đã có sẵn hai dòng rồi\nnên để nguyên')).toBe('đã có sẵn hai dòng rồi\nnên để nguyên');
    expect(twoLines(undefined)).toBeUndefined();
});

test('draws edges stronger when the whole picture is small', () => {
    expect(crowdedEdge({lineWidth: 2, strokeOpacity: 0.5})).toEqual({lineWidth: 3.6, strokeOpacity: 0.675});
    expect(crowdedEdge({strokeOpacity: 0.9}).strokeOpacity).toBe(1);
    expect(crowdedEdge().lineWidth).toBeCloseTo(2.52);
});

describe('vertices with many relations', () => {
    const star = (count: number) => Array.from({length: count}, (_, i) => ({source: 'hub', target: `leaf${i}`}));

    test('grow, up to a limit', () => {
        const degrees = new Degrees();
        expect(degrees.count(star(4))).toBe(false);
        expect(degrees.grown({id: 'hub', style: {size: 36}})).toEqual({});
        expect(degrees.count(star(16))).toBe(true);
        expect(degrees.grown({id: 'hub', style: {size: 36, iconWidth: 18}})).toEqual({size: 47, iconWidth: 23});
        expect(degrees.grown({id: 'hub', style: {size: [40, 20]}})).toEqual({size: [52, 26]});
        expect(degrees.grown({id: 'leaf1', style: {size: 36}})).toEqual({});
        expect(degrees.grown({id: 'hub'})).toEqual({});
        degrees.count(star(5000));
        expect(degrees.grown({id: 'hub', style: {size: 100}})).toEqual({size: 160});
    });

    test('report a change only when a size really changes', () => {
        const degrees = new Degrees();
        degrees.count(star(10));
        expect(degrees.count(star(10))).toBe(false);
        expect(degrees.count([])).toBe(true);
        // Cạnh nối một đỉnh với chính nó chỉ tính một lần.
        expect(degrees.count(Array.from({length: 4}, () => ({source: 'a', target: 'a'})))).toBe(false);
    });
});

describe('spotlight', () => {
    const all = () => ['a', 'b', 'ab', 'far'];

    test('dims what is not connected and lights it up again', () => {
        const light = new Spotlight();
        expect(light.shine({a: ['active'], ab: ['active'], b: ['active']}, all))
            .toEqual({a: ['active'], ab: ['active'], b: ['active'], far: ['dimmed']});
        expect(light.shine({a: [], ab: [], b: []}, all)).toEqual({a: [], ab: [], b: [], far: []});
        // Không còn gì để làm thì khỏi hỏi danh sách.
        const never = jest.fn(all);
        expect(light.shine({a: []}, never)).toEqual({a: []});
        expect(never).not.toHaveBeenCalled();
    });

    test('keeps the selection when the light goes out', () => {
        const light = new Spotlight();
        light.shine({far: ['selected']}, all);
        expect(light.shine({a: ['active']}, all)).toEqual({a: ['active'], b: ['dimmed'], ab: ['dimmed']});
        expect(light.shine({a: []}, all)).toEqual({a: [], b: [], ab: []});
    });

    test('forgets a hovered vertex that was deleted', () => {
        const light = new Spotlight();
        light.shine({a: ['active']}, all);
        expect(light.shine({}, () => ['b', 'far'])).toEqual({b: [], far: []});
        light.shine({b: ['active']}, all);
        light.forget();
        expect(light.shine({}, all)).toEqual({});
    });

    test('leaves large pictures alone', () => {
        const many = Array.from({length: 401}, (_, i) => String(i));
        expect(new Spotlight().shine({1: ['active']}, () => many)).toEqual({1: ['active']});
    });
});
