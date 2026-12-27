import {act, renderHook} from '@testing-library/react';
import * as api from '../../api';
import useSearch from './useSearch';

jest.mock('../../api', () => ({explore: {search: jest.fn()}}));

beforeEach(() => { jest.useFakeTimers(); });
afterEach(() => {
    jest.useRealTimers();
    api.explore.search.mockReset();
});

const page = (id, next = null) => ({status: 200, data: {vertices: [{id}], next, complete: true}});
const tick = ms => act(async () => { await jest.advanceTimersByTimeAsync(ms); });

test('changing the query immediately discards the previous page and cursor', async () => {
    api.explore.search.mockResolvedValueOnce(page(1, 'old')).mockResolvedValueOnce(page(2));
    const {result, rerender} = renderHook(text => useSearch('s', 'g', text, ''), {initialProps: ''});
    await tick(0);
    expect(result.current.next).toBe('old');
    rerender('mới');
    expect(result.current.loading).toBe(true);
    expect(result.current.vertices).toEqual([]);
    expect(result.current.next).toBeNull();
    act(() => { result.current.more(); });
    expect(api.explore.search).toHaveBeenCalledTimes(1);
    await tick(300);
    expect(result.current.vertices).toEqual([{id: 2}]);
    expect(api.explore.search).toHaveBeenLastCalledWith('s', 'g', {text: 'mới', label: undefined, after: undefined});
});

test('a response from a previous graph cannot populate the next graph or keep a closed search busy', async () => {
    let finish;
    api.explore.search.mockReturnValueOnce(new Promise(resolve => { finish = resolve; }))
        .mockResolvedValueOnce(page(2));
    const {result, rerender} = renderHook(graph => useSearch('s', graph, '', ''), {initialProps: 'g1'});
    await tick(0);
    rerender('');
    expect(result.current.loading).toBe(false);
    rerender('g2');
    await tick(0);
    await act(async () => finish(page(1)));
    expect(result.current.vertices).toEqual([{id: 2}]);
});
