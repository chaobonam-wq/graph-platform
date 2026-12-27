import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {MemoryRouter, useLocation} from 'react-router-dom';
import * as api from '../../api';
import openStream from '../../api/http/eventStream';
import i18n from '../../i18n';
import Explore from './Explore';

jest.mock('../../api', () => ({ai: {answersPath: () => '/answers'}, explore: {search: jest.fn(), around: jest.fn(), similar: jest.fn()}, manage: {getMetaVertexList: jest.fn(), getMetaEdgeList: jest.fn()}}));
jest.mock('../../api/http/eventStream', () => ({__esModule: true, default: jest.fn()}));
jest.mock('../Ai/useStatus', () => () => ({data: {chat: {available: true}}}));
jest.mock('../../components/GraphPicture', () => ({graph, onPick}) => (
    <button type='button' onClick={() => onPick(graph.vertices[1])}>hình {graph.vertices.length}</button>
));

const binh = {id: '1:Bình', label: 'người', properties: {tên: 'Bình', tuổi: 30}};
const saoMai = {id: '2:Sao Mai', label: 'công_ty', properties: {tên: 'Sao Mai'}};
const ok = data => ({status: 200, data});
const Where = () => <output data-testid='where'>{decodeURIComponent(useLocation().search)}</output>;
const show = (more = '') => render(<MemoryRouter initialEntries={[`/explore?space=DEFAULT&graph=g${more}`]}><Explore /><Where /></MemoryRouter>);

beforeEach(() => {
    window.matchMedia = () => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
    i18n.changeLanguage('vi-VN');
    localStorage.clear();
    jest.clearAllMocks();
    api.manage.getMetaVertexList.mockResolvedValue(ok({records: [{name: 'người', primary_keys: ['tên']}, {name: 'công_ty', primary_keys: ['tên']}]}));
    api.manage.getMetaEdgeList.mockResolvedValue(ok({records: []}));
    api.explore.search.mockResolvedValue(ok({vertices: [binh, saoMai], next: 'sau', complete: true}));
    api.explore.around.mockResolvedValue(ok({relations: [{label: 'làm_ở', count: 1, complete: true}], graph_view: {vertices: [binh, saoMai], edges: [{id: 'e', label: 'làm_ở', source: binh.id, target: saoMai.id, properties: {chức_vụ: 'Kế toán'}}]}}));
});

test('mở ra là thấy dữ liệu, gõ tên thì tìm theo tên', async () => {
    show();
    expect(await screen.findByRole('button', {name: /Bình.*tuổi: 30/})).toBeInTheDocument();
    expect(api.explore.search).toHaveBeenLastCalledWith('DEFAULT', 'g', {text: undefined, label: undefined, after: undefined});
    fireEvent.change(screen.getByRole('textbox'), {target: {value: 'sao'}});
    await waitFor(() => expect(api.explore.search).toHaveBeenLastCalledWith('DEFAULT', 'g', {text: 'sao', label: undefined, after: undefined}));
});

test('bấm vào một dòng thì đọc được thông tin và quan hệ viết thành câu, rồi đi tiếp sang đỉnh kia', async () => {
    show();
    fireEvent.click(await screen.findByRole('button', {name: /Bình/}));
    const detail = screen.getByRole('region', {name: 'Chi tiết'});
    const relation = (await within(detail).findByRole('heading', {name: /Làm ở/})).closest('section');
    expect(relation).toHaveTextContent('Làm ở1Sao Maichức vụ: Kế toán');
    fireEvent.click(within(detail).getByRole('button', {name: 'Sao Mai'}));
    expect(screen.getByTestId('where')).toHaveTextContent('id=2:Sao+Mai');
    await waitFor(() => expect(api.explore.around).toHaveBeenLastCalledWith('DEFAULT', 'g', {id: '2:Sao Mai', label: 'công_ty'}));
});

test('loại quan hệ nhiều cạnh thì ghi đúng tổng số, bấm mới lấy hết về', async () => {
    const workers = Array.from({length: 12}, (_, at) => ({id: `1:Người ${at}`, label: 'người', properties: {tên: `Người ${at}`}}));
    const view = some => ({vertices: [saoMai, ...some], edges: some.map(one => ({id: `e${one.id}`, label: 'làm_ở', source: one.id, target: saoMai.id, properties: {}}))});
    api.explore.around.mockImplementation((space, graph, vertex, more) => Promise.resolve(ok({relations: [{label: 'làm_ở', count: 12, complete: true}], graph_view: view(more ? workers : workers.slice(0, 11))})));
    show('&id=2:Sao Mai&type=công_ty');
    expect(await screen.findByRole('heading', {name: 'Người làm ở Sao Mai 12'})).toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Người 10'})).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'Xem hết 12'}));
    expect(await screen.findByRole('button', {name: 'Người 11'})).toBeInTheDocument();
    expect(api.explore.around).toHaveBeenLastCalledWith('DEFAULT', 'g', {id: '2:Sao Mai', label: 'công_ty'}, {edge_label: 'làm_ở', size: 1000});
});

test('hỏi AI thì trả lời ngay tại chỗ về đúng đỉnh đang xem, hỏi tiếp được, và sang đỉnh khác thì đóng lại', async () => {
    openStream.mockImplementation(async (path, body, {onEvent}) => {
        onEvent({type: 'sources', sources: [], notes: []});
        onEvent({type: 'result', answer: 'Trả lời: ' + body.question, duration_ms: 1000});
    });
    show('&id=1:Bình&type=người');
    fireEvent.click(await screen.findByRole('button', {name: /Hỏi AI/}));
    const box = await screen.findByRole('region', {name: 'AI trả lời về Bình'});
    expect(await within(box).findByText('Trả lời: Kể những gì biết về Bình')).toBeInTheDocument();
    expect(openStream.mock.calls[0].slice(0, 2)).toEqual(['/answers', {question: 'Kể những gì biết về Bình', mode: 'BOTH', history: [], about: {id: '1:Bình', label: 'người'}}]);
    fireEvent.click(within(box).getByRole('button', {name: 'Còn người nào khác làm ở Sao Mai?'}));
    expect(await within(box).findByText('Trả lời: Còn người nào khác làm ở Sao Mai?')).toBeInTheDocument();
    expect(openStream.mock.calls[1][1].history).toHaveLength(1);
    fireEvent.change(within(box).getByRole('textbox'), {target: {value: ' Bao nhiêu tuổi? '}});
    fireEvent.click(within(box).getByRole('button', {name: /Gửi/}));
    expect(await within(box).findByText('Trả lời: Bao nhiêu tuổi?')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'Sao Mai'}));
    await waitFor(() => expect(screen.queryByRole('region', {name: /AI trả lời/})).not.toBeInTheDocument());
});

test('tìm người giống, mở một người trong đó rồi quay lại thì danh sách vẫn còn', async () => {
    const lan = {id: '1:Lan', label: 'người', name: 'Lan'};
    api.explore.similar.mockResolvedValue(ok({computed_at: '2026-12-25 09:00:00', known: true, similar: [{vertex: lan, score: 0.5, scores: {}, direct: [], shared: [], shared_count: 0, alike: []}]}));
    show('&id=1:Bình&type=người');
    fireEvent.click(await screen.findByRole('tab', {name: 'Người tương tự'}));
    const list = await screen.findByRole('region', {name: 'Giống Bình'});
    expect(api.explore.similar).toHaveBeenLastCalledWith('DEFAULT', 'g', {vertex: '1:Bình', by: 'RELATIONS,ACTIVITY'});
    api.explore.around.mockResolvedValue(ok({relations: [], graph_view: {vertices: [{id: '1:Lan', label: 'người', properties: {tên: 'Lan'}}], edges: []}}));
    fireEvent.click(await within(list).findByRole('button', {name: 'Lan'}));
    expect(screen.getByTestId('where')).toHaveTextContent('id=1:Lan');
    await waitFor(() => expect(screen.queryByRole('region', {name: 'Giống Bình'})).not.toBeInTheDocument());
});

test('bấm vào hình tròn trên hình cũng chuyển sang đỉnh đó', async () => {
    show('&id=1:Bình&type=người&tab=map');
    fireEvent.click(await screen.findByRole('button', {name: 'hình 2'}));
    expect(screen.getByTestId('where')).toHaveTextContent('type=công_ty');
});

test('xem thêm thì nối vào danh sách đang có', async () => {
    show();
    const results = screen.getByRole('region', {name: 'Kết quả tìm'});
    const more = await within(results).findByRole('button', {name: 'Xem thêm'}, {timeout: 4000});
    api.explore.search.mockResolvedValue(ok({vertices: [{id: '1:Lan', label: 'người', properties: {tên: 'Lan'}}], next: null, complete: true}));
    fireEvent.click(more);
    expect(await screen.findByRole('button', {name: /Lan/})).toBeInTheDocument();
    expect(screen.getByRole('button', {name: /Bình/})).toBeInTheDocument();
    expect(api.explore.search).toHaveBeenLastCalledWith('DEFAULT', 'g', {text: undefined, label: undefined, after: 'sau'});
    expect(screen.queryByRole('button', {name: 'Xem thêm'})).not.toBeInTheDocument();
});

test('trên điện thoại hồ sơ thay chỗ danh sách, bấm để về lại danh sách', async () => {
    window.matchMedia = query => ({matches: query.includes('900px'), addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
    show('&id=1:Bình&type=người');
    expect(await screen.findByRole('heading', {name: /Làm ở/})).toBeInTheDocument();
    expect(screen.queryByRole('region', {name: 'Kết quả tìm'})).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: /Về danh sách/}));
    expect(screen.getByRole('region', {name: 'Kết quả tìm'})).toBeInTheDocument();
    expect(screen.getByTestId('where')).not.toHaveTextContent('id=');
});

test('tìm không ra ai thì không còn hiện người vừa xem', async () => {
    show('&id=1:Bình&type=người');
    expect(await screen.findByRole('heading', {name: /Làm ở/})).toBeInTheDocument();
    api.explore.search.mockResolvedValue(ok({vertices: [], next: null, complete: true}));
    fireEvent.change(screen.getByRole('textbox'), {target: {value: 'zzz'}});
    // Ô tìm chờ gõ xong mới hỏi máy chủ, máy chạy kiểm thử đang bận thì lâu hơn mức chờ có sẵn là một giây.
    await waitFor(() => expect(screen.queryByRole('heading', {name: /Làm ở/})).not.toBeInTheDocument(), {timeout: 4000});
});

test('không thấy gì thì nói rõ, đồ thị trống thì chỉ chỗ nhập dữ liệu', async () => {
    api.explore.search.mockResolvedValue(ok({vertices: [], next: null, complete: true}));
    const {unmount} = show('&text=xyz');
    expect(await screen.findByText('Không thấy gì khớp với “xyz”')).toBeInTheDocument();
    unmount();
    show();
    expect(await screen.findByRole('link', {name: 'Nhập dữ liệu'})).toHaveAttribute('href', '/task/quick');
});
