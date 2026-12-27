import {addRecent, readRecent} from './recent';

const seen = (id, graph = 'g') => ({space: 'S', graph, id, label: 'người', name: `Tên ${id}`});

beforeEach(() => sessionStorage.clear());

test('keeps the newest first, once each, and only a few', () => {
    ['1', '2', '1'].forEach(id => addRecent(seen(id)));
    expect(readRecent('S', 'g').map(({id}) => id)).toEqual(['1', '2']);
    for (let i = 10; i < 30; i++) addRecent(seen(String(i)));
    expect(readRecent('S', 'g')).toHaveLength(8);
    expect(readRecent('S', 'g')[0].id).toBe('29');
});

test('shows only what belongs to the graph', () => {
    addRecent(seen('1'));
    addRecent(seen('2', 'other'));
    expect(readRecent('S', 'g').map(({id}) => id)).toEqual(['1']);
    expect(readRecent()).toHaveLength(2);
});

test('never leaves names on the computer after the tab is closed', () => {
    addRecent(seen('1'));
    expect(JSON.stringify({...localStorage})).not.toContain('Tên 1');
});

test('survives a damaged or missing store', () => {
    addRecent(seen('1'));
    sessionStorage.setItem(Object.keys(sessionStorage)[0], '{oops');
    expect(readRecent('S', 'g')).toEqual([]);
    const full = jest.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('full'); });
    expect(() => addRecent(seen('2'))).not.toThrow();
    full.mockRestore();
});
