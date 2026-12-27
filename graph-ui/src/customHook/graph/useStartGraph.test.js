import {renderHook, waitFor} from '@testing-library/react';
import {loadGraphOptions, loadGraphspaceOptions} from '../../utils/graph/graphOptions';
import {readWorkbenchGraphContext, writeWorkbenchGraphContext} from '../../utils/navigation/workbenchGraphContext';
import useStartGraph from './useStartGraph';

jest.mock('../../utils/graph/graphOptions', () => ({loadGraphOptions: jest.fn(), loadGraphspaceOptions: jest.fn()}));
jest.mock('../../utils/config/config', () => ({isPdEnabled: () => true}));

beforeEach(() => {
    jest.clearAllMocks();
    localStorage.clear();
    loadGraphspaceOptions.mockResolvedValue({records: [{name: 'KHO'}, {name: 'DEFAULT'}]});
    loadGraphOptions.mockResolvedValue({records: [{name: 'a'}, {name: 'b', default: true}]});
});

test('lần đầu vào thì chọn sẵn đồ thị mặc định của không gian mặc định', async () => {
    const {result} = renderHook(() => useStartGraph());
    expect(result.current).toBe(false);
    await waitFor(() => expect(result.current).toBe(true));
    expect(readWorkbenchGraphContext()).toEqual({graphspace: 'DEFAULT', graph: 'b'});
});

test('đã chọn từ trước thì không đổi và không phải chờ', () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'KHO', graph: 'a'});
    expect(renderHook(() => useStartGraph()).result.current).toBe(true);
    expect(loadGraphOptions).not.toHaveBeenCalled();
});

test('không tải được danh sách thì vẫn mở trang', async () => {
    loadGraphspaceOptions.mockRejectedValue(new Error('mất mạng'));
    const {result} = renderHook(() => useStartGraph());
    await waitFor(() => expect(result.current).toBe(true));
    expect(readWorkbenchGraphContext()).toEqual({});
});
