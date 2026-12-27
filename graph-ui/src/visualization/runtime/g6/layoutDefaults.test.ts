import {adaptiveLayoutDefaults} from './layoutDefaults';

const vertices = (count: number) => Array.from({length: count}, () => ({}));
const pull = (count: number, shape?: number) => {
    const {x, y} = adaptiveLayoutDefaults({type: 'd3-force'}, vertices(count), shape) as {x: {strength: number}, y: {strength: number}};
    return [x.strength, y.strength];
};

test('a wide canvas flattens the picture, a tall one stretches it', () => {
    [undefined, 1.33, 0.8, Number.NaN].forEach(shape => expect(pull(30, shape)).toEqual([0.05, 0.05]));
    const [wideX, wideY] = pull(30, 2);
    expect(wideX).toBeLessThan(wideY);
    const [tallX, tallY] = pull(30, 0.5);
    expect(tallX).toBeGreaterThan(tallY);
});

test('fewer vertices get more room, because their names are all shown', () => {
    const room = [10, 40, 500].map(count => (adaptiveLayoutDefaults({type: 'd3-force'}, vertices(count)) as {link: {distance: number}}).link.distance);
    expect(room).toEqual([...room].sort((one, other) => other - one));
    expect(new Set(room).size).toBe(3);
});
