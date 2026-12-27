import JSONbig from 'json-bigint';
import {plainNumbers} from './plainNumbers';

test('turns long decimals into numbers and keeps every digit of long integers', () => {
    const parsed = JSONbig.parse('{"score": 0.21542702112568381, "id": 9007199254740993, "list": [1, 0.17848353558463032], "text": "An", "none": null}');
    expect(typeof parsed.score).toBe('object');
    expect(plainNumbers({...parsed})).toEqual({
        score: Number('0.21542702112568381'),
        id: '9007199254740993',
        list: [1, Number('0.17848353558463032')],
        text: 'An',
        none: null,
    });
});

test('keeps long identifiers in decimal notation in nested results', () => {
    const parsed = JSONbig.parse('[{"id":123456789012345678901234567890},{"id":-9876543210987654321098765}]');
    expect(plainNumbers(parsed)).toEqual([
        {id: '123456789012345678901234567890'},
        {id: '-9876543210987654321098765'},
    ]);
});

test('does not confuse a property named _isBigNumber with a numeric instance', () => {
    const value = {_isBigNumber: true, title: 'An'};
    expect(plainNumbers(value)).toEqual(value);
});
