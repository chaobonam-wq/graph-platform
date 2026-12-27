import {act, render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import * as api from '../../../api';
import i18n from '../../../i18n';
import GraphAnalysisContext from '../../Context';
import OlapResult, {namesIn, picture, showValue} from './OlapResult';

jest.mock('../../../api', () => ({analysis: {
    getOlapRuns: jest.fn(), getOlapRun: jest.fn(), getOlapRows: jest.fn(), abortAsyncTask: jest.fn(), olapCsvUrl: () => '/csv',
}}));
jest.mock('../../../visualization/react', () => ({GraphCanvas: ({data}) => <div data-testid='canvas'>{data.nodes.length}</div>}));

const ok = data => ({status: 200, data});
const run = (status, more) => ({id: 7, algorithm: 'pagerank', status, progress: 40, create_time: '2026-12-23T10:00:00', duration: 25, ...more});
const done = run('SUCCESS', {rows: 21, on_vertices: true, summary: {steps: 10, converged: true}});
const vertex = id => ({id, label: 'người', properties: {}});
const show = props => render(
    <MemoryRouter>
        <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'g'}}><OlapResult onSelect={jest.fn()} {...props} /></GraphAnalysisContext.Provider>
    </MemoryRouter>
);

beforeAll(() => {
    window.matchMedia = () => ({matches: false, addListener: jest.fn(), removeListener: jest.fn(), addEventListener: jest.fn(), removeEventListener: jest.fn()});
    return i18n.changeLanguage('vi-VN');
});
beforeEach(() => {
    jest.clearAllMocks();
    api.analysis.getOlapRuns.mockResolvedValue(ok({records: [done]}));
    api.analysis.getOlapRows.mockResolvedValue(ok({graph_view: {vertices: [vertex('An')], edges: []}, page: {records: [{vertex: 'An', value: 0.25}]}}));
});
afterEach(() => jest.useRealTimers());

test('writes values for people', () => {
    expect(showValue(0.123456789)).toBe('0.123457');
    expect(showValue(1234.5, {}, String, 'vi-VN')).toBe('1.234,5');
    expect(picture({vertices: [{id: 1, label: 'v'}, {id: 2, label: 'v'}], edges: []}, [{vertex: 1, value: [2]}, {vertex: 2, value: [1, 9]}],
        {on_vertices: true, algorithm: 'node_similarity'}, String, {like: 'giống'}).edges).toHaveLength(1);
    expect(showValue(['A', 'B'], {on_vertices: false})).toBe('A → B');
    expect(showValue(['nhóm 1', 'nhóm 2'], {on_vertices: true})).toBe('nhóm 1, nhóm 2');
    expect(showValue(['A', 'B'], {summary: {columns: ['a', 'b']}})).toBe('a: A, b: B');
});

test('calls vertices and groups by name', () => {
    const named = namesIn({vertices: [{id: '1:NV05', label: 'nhân viên', properties: {mã: 'NV05', tên: 'Bảo'}}]},
        [{name: 'nhân viên', primary_keys: ['mã'], style: {display_fields: ['tên']}}]);
    expect(showValue(['1:NV05', '1:NV06'], {on_vertices: false}, named)).toBe('Bảo → NV06');
    expect(showValue('1:NV05', {on_vertices: true}, named)).toBe('Bảo');
});

test('draws larger vertices for higher scores and one color per group', () => {
    const view = {vertices: ['A', 'B', 'C'].map(vertex), edges: []};
    const sizes = picture(view, [{vertex: 'A', value: 1}, {vertex: 'B', value: 3}, {vertex: 'C', value: 2}], {on_vertices: true}).nodes.map(node => node.style.size);
    expect(sizes).toEqual([24, 64, 44]);
    const fills = picture(view, [{vertex: 'A', value: 'A'}, {vertex: 'B', value: 'A'}, {vertex: 'C', value: 'C'}], {on_vertices: true}).nodes.map(node => node.style.fill);
    expect(fills[0]).toBe(fills[1]);
    expect(fills[2]).not.toBe(fills[0]);
});

test('vector thì không liệt kê, mà chỉ chỗ dùng', async () => {
    const vectors = run('SUCCESS', {algorithm: 'fastrp', rows: 11, on_vertices: false, summary: {vertices: 10, owned: 'điện_thoại, tài_khoản'}});
    api.analysis.getOlapRuns.mockResolvedValue(ok({records: [vectors]}));
    api.analysis.getOlapRun.mockResolvedValue(ok(vectors));
    show();
    expect(await screen.findByRole('link', {name: 'Mở Xem dữ liệu'})).toHaveAttribute('href', '/explore?space=DEFAULT&graph=g');
    expect(screen.getByText('điện thoại, tài khoản')).toBeInTheDocument();
    expect(screen.queryByRole('link', {name: /CSV/})).not.toBeInTheDocument();
    expect(api.analysis.getOlapRows).not.toHaveBeenCalled();
});

test('follows a run until it ends, then shows its summary and rows', async () => {
    jest.useFakeTimers();
    api.analysis.getOlapRun.mockResolvedValueOnce(ok(run('NEW'))).mockResolvedValueOnce(ok(run('RUNNING'))).mockResolvedValue(ok(done));
    const onEnd = jest.fn();
    show({taskId: 7, onEnd});
    expect(await screen.findByText('Đang chờ tới lượt')).toBeVisible();
    await act(async () => jest.advanceTimersByTime(1000));
    expect(screen.getByText('Đang tính. Bạn có thể rời trang này')).toBeVisible();
    await act(async () => jest.advanceTimersByTime(1000));
    expect(screen.getByText('Số vòng tính')).toBeInTheDocument();
    expect(await screen.findByText('0,25')).toBeInTheDocument();
    expect(screen.getByTestId('canvas')).toHaveTextContent('1');
    expect(screen.getByRole('link', {name: /Tải CSV/})).toHaveAttribute('href', '/csv');
    await act(async () => jest.advanceTimersByTime(5000));
    expect(api.analysis.getOlapRun).toHaveBeenCalledTimes(3);
    expect(api.analysis.getOlapRows).toHaveBeenCalledWith('DEFAULT', 'g', 7, {page_no: 1, page_size: 20});
    expect(onEnd).toHaveBeenCalledTimes(1);
});

test('says what each vertex is and keeps one kind when asked', async () => {
    api.analysis.getOlapRun.mockResolvedValue(ok(done));
    show({taskId: 7, kinds: [{name: 'người'}, {name: 'công_ty'}]});
    expect(await screen.findByRole('cell', {name: 'người'})).toBeVisible();
    await userEvent.click(screen.getByRole('combobox', {name: 'Loại'}));
    await userEvent.click(await screen.findByTitle('công ty'));
    await waitFor(() => expect(api.analysis.getOlapRows).toHaveBeenLastCalledWith('DEFAULT', 'g', 7, {page_no: 1, page_size: 20, label: 'công_ty'}));
});

test('shows the newest run when none was chosen, and a guide when there is none', async () => {
    api.analysis.getOlapRun.mockResolvedValue(ok(done));
    const {unmount} = show();
    await waitFor(() => expect(api.analysis.getOlapRun).toHaveBeenCalledWith('DEFAULT', 'g', 7));
    unmount();
    api.analysis.getOlapRuns.mockResolvedValue(ok({records: []}));
    show();
    expect(await screen.findByText(/Chọn một thuật toán ở bên trái rồi bấm chạy/)).toBeVisible();
});

test('cancels a running run', async () => {
    api.analysis.getOlapRun.mockResolvedValueOnce(ok(run('RUNNING'))).mockResolvedValue(ok(run('CANCELLED')));
    api.analysis.abortAsyncTask.mockResolvedValue(ok());
    show({taskId: 7});
    await userEvent.click(await screen.findByRole('button', {name: 'Hủy'}));
    expect(api.analysis.abortAsyncTask).toHaveBeenCalledWith('DEFAULT', 'g', 7);
    expect(await screen.findByText('Lần chạy này đã bị hủy')).toBeVisible();
});

test('explains a failed run, and lets the user retry when loading fails', async () => {
    api.analysis.getOlapRun.mockResolvedValue(ok(run('FAILED', {message: "'pagerank.damping' phải nhỏ hơn 1"})));
    const {unmount} = show({taskId: 7});
    expect(await screen.findByText('"Xác suất đi tiếp" phải nhỏ hơn 1')).toBeVisible();
    unmount();
    api.analysis.getOlapRun.mockRejectedValueOnce(new Error('mất mạng')).mockResolvedValue(ok(done));
    show({taskId: 7});
    expect(await screen.findByText('mất mạng')).toBeVisible();
    await userEvent.click(screen.getByRole('button', {name: 'Thử lại'}));
    expect(await screen.findByText('Số vòng tính')).toBeInTheDocument();
});

test('says when the detailed result has been replaced', async () => {
    api.analysis.getOlapRun.mockResolvedValue(ok({...done, rows: null}));
    show({taskId: 7});
    expect(await screen.findByText(/đã nhường chỗ cho các lần chạy mới hơn/)).toBeVisible();
    expect(api.analysis.getOlapRows).not.toHaveBeenCalled();
});
