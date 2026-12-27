import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import * as api from '../../api';
import i18n from '../../i18n';
import Similar from './Similar';

jest.mock('../../api', () => ({explore: {similar: jest.fn()}, analysis: {runOlap: jest.fn()}}));

const ok = data => ({status: 200, data});
const labels = {vertices: [], edges: [
    {name: 'chuyển_tiền_cho', source_label: 'tài_khoản', target_label: 'tài_khoản'}, {name: 'có_nơi_ở', source_label: 'người', target_label: 'tỉnh'}]};
const nothing = {preparing: null, failure: null, computed_at: null, known: false, similar: []};
const phat = {
    vertex: {id: '1:Phát', label: 'người', name: 'Phát'}, score: 0.534, scores: {RELATIONS: 0.471, ACTIVITY: 0.597},
    direct: [{relation: 'chuyển_tiền_cho', outgoing: true}, {relation: 'chuyển_tiền_cho', outgoing: false}],
    shared: [{id: '2:HCM', label: 'tỉnh', name: 'TP Hồ Chí Minh'}], shared_count: 4,
    alike: [
        {way: {relation: 'chuyển_tiền_cho', outgoing: true}, count: 15, other: 16, amounts: [{property: 'số_tiền', mean: 39550000, other: 38427500.67}]},
        {way: {relation: 'có_nơi_ở', outgoing: true}, count: 2, other: 2, amounts: []},
    ],
};
const ready = {...nothing, computed_at: '2026-12-25 09:22:46', known: true, similar: [phat]};
const show = props => render(<Similar space='DEFAULT' graph='g' vertex={{id: '1:Uyên', label: 'người'}} name='Uyên' labels={labels} onPick={jest.fn()} onClose={jest.fn()} {...props} />);

beforeEach(() => {
    window.matchMedia = () => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
    jest.clearAllMocks();
    return i18n.changeLanguage('vi-VN');
});
afterEach(() => jest.useRealTimers());

test('nói rõ giống bao nhiêu, giống về mặt nào và vì sao, bấm vào tên thì mở người đó', async () => {
    api.explore.similar.mockResolvedValue(ok(ready));
    const onPick = jest.fn();
    show({onPick});
    const link = await screen.findByRole('button', {name: 'Phát'});
    const list = screen.getByRole('list');
    expect(list).toHaveTextContent('53%');
    expect(list).toHaveTextContent('Quan hệ 47% · Hoạt động 60%');
    expect(list).toHaveTextContent('Nối thẳng với nhau: chuyển tiền cho');
    expect(list).toHaveTextContent('Cùng liên quan tới: TP Hồ Chí Minh và 3 mục khác');
    expect(screen.getByRole('row', {name: /chuyển tiền cho/})).toHaveTextContent('chuyển tiền cho (chiều đi)15 · số tiền trung bình 39.550.00016 · số tiền trung bình 38.427.501');
    expect(screen.getByRole('row', {name: /có nơi ở/})).toHaveTextContent('có nơi ở22');
    expect(screen.getByText(/Theo dữ liệu lúc 09:22 25\/12\/2026/)).toBeInTheDocument();
    fireEvent.click(link);
    expect(onPick).toHaveBeenCalledWith(phat.vertex);
});

test('hiện năm người trước, bấm mới hiện hết', async () => {
    api.explore.similar.mockResolvedValue(ok({...ready, similar: Array.from({length: 8}, (_, at) => ({...phat, alike: [], vertex: {...phat.vertex, id: at, name: `Người ${at}`}}))}));
    show();
    expect(await screen.findAllByRole('listitem')).toHaveLength(5);
    fireEvent.click(screen.getByRole('button', {name: 'Xem hết 8'}));
    expect(screen.getAllByRole('listitem')).toHaveLength(8);
});

test('đổi mặt cần so thì tìm lại, và luôn còn ít nhất một mặt', async () => {
    api.explore.similar.mockResolvedValue(ok(ready));
    show();
    const box = await screen.findByRole('checkbox', {name: /Đặc điểm/});
    expect(api.explore.similar).toHaveBeenLastCalledWith('DEFAULT', 'g', {vertex: '1:Uyên', by: 'RELATIONS,ACTIVITY'});
    fireEvent.click(box);
    await waitFor(() => expect(api.explore.similar).toHaveBeenLastCalledWith('DEFAULT', 'g', {vertex: '1:Uyên', by: 'RELATIONS,ACTIVITY,TRAITS'}));
    fireEvent.click(screen.getByRole('checkbox', {name: /Quan hệ/}));
    fireEvent.click(screen.getByRole('checkbox', {name: /Hoạt động/}));
    await waitFor(() => expect(api.explore.similar).toHaveBeenLastCalledWith('DEFAULT', 'g', {vertex: '1:Uyên', by: 'TRAITS'}));
    expect(screen.getByRole('checkbox', {name: /Đặc điểm/})).toBeDisabled();
});

test('lần đầu thì bấm Bắt đầu, máy tính ở nền rồi kết quả tự hiện', async () => {
    jest.useFakeTimers();
    api.explore.similar.mockResolvedValueOnce(ok(nothing)).mockResolvedValueOnce(ok({...nothing, preparing: {id: 9, progress: 40}})).mockResolvedValue(ok(ready));
    api.analysis.runOlap.mockResolvedValue(ok({task_id: 9}));
    show();
    fireEvent.click(await screen.findByRole('button', {name: 'Bắt đầu'}));
    expect(api.analysis.runOlap).toHaveBeenCalledWith('DEFAULT', 'g', 'fastrp', {});
    expect(await screen.findByText(/Đang đọc cả đồ thị/)).toBeInTheDocument();
    expect(screen.getByText('40%')).toBeInTheDocument();
    await act(() => jest.advanceTimersByTimeAsync(1600));
    expect(await screen.findByRole('button', {name: 'Phát'})).toBeInTheDocument();
});

test('thiếu quyền thì nói lý do, không mời thử lại', async () => {
    api.explore.similar.mockRejectedValue({response: {status: 403, data: {message: 'Phải được xem cả đồ thị'}}});
    show();
    expect(await screen.findByText('Phải được xem cả đồ thị')).toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Thử lại'})).not.toBeInTheDocument();
});

test('đang tính lại thì vẫn xem được kết quả cũ', async () => {
    api.explore.similar.mockResolvedValueOnce(ok(ready)).mockResolvedValue(ok({...ready, preparing: {id: 9, progress: 20}}));
    api.analysis.runOlap.mockResolvedValue(ok({task_id: 9}));
    show();
    fireEvent.click(await screen.findByRole('button', {name: 'Tính lại'}));
    expect(await screen.findByText('20%')).toBeInTheDocument();
    expect(screen.getByRole('button', {name: 'Phát'})).toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Tính lại'})).not.toBeInTheDocument();
});

test('không chạy được thì nói lý do, mục mới thêm thì mời tính lại, không ai giống thì cũng nói', async () => {
    api.explore.similar.mockResolvedValue(ok({...nothing, failure: 'Thiếu bộ nhớ'}));
    api.analysis.runOlap.mockResolvedValue({status: 403, message: 'Bạn không có quyền chạy'});
    const {unmount} = show();
    expect(await screen.findByText('Lần tính gần nhất không xong: Thiếu bộ nhớ')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'Bắt đầu'}));
    expect(await screen.findByText('Bạn không có quyền chạy')).toBeInTheDocument();
    unmount();

    api.explore.similar.mockResolvedValue(ok({...ready, known: false, similar: []}));
    const second = show();
    const notice = await screen.findByRole('alert');
    expect(notice).toHaveTextContent('Uyên được thêm vào sau lần tính gần nhất');
    expect(within(notice).getByRole('button', {name: 'Tính lại'})).toBeInTheDocument();
    second.unmount();

    api.explore.similar.mockResolvedValue(ok({...ready, similar: []}));
    show();
    expect(await screen.findByText('Không có người nào giống.')).toBeInTheDocument();
});

test('không được xem cả đồ thị thì hiện đúng lý do máy chủ nói', async () => {
    api.explore.similar.mockRejectedValue({response: {data: {status: 403, message: 'Phải được xem cả đồ thị'}}});
    show();
    expect(await screen.findByText('Phải được xem cả đồ thị')).toBeInTheDocument();
});
