import {fireEvent, render, screen, within} from '@testing-library/react';
import {MemoryRouter, useLocation} from 'react-router-dom';
import * as api from '../../../api';
import i18n from '../../../i18n';
import {addRecent} from '../../../utils/navigation/recent';
import {readWorkbenchGraphContext, writeWorkbenchGraphContext} from '../../../utils/navigation/workbenchGraphContext';
import NavigationHome from './index';

jest.mock('../../../api', () => ({
    explore: {search: jest.fn()},
    manage: {getGraphList: jest.fn(), getMetaVertexList: jest.fn(), getMetaEdgeList: jest.fn()},
}));
jest.mock('../../../utils/config/config', () => ({
    isAlgorithmsEnabled: () => true, isDataImportEnabled: () => true, isPdEnabled: () => true, isText2GqlEnabled: jest.fn(),
}));
const {isText2GqlEnabled} = jest.requireMock('../../../utils/config/config');
let mockCapabilities;
let mockScopes;
jest.mock('../../../auth/AuthContext', () => ({useAuthContext: () => ({hasCapability: one => mockCapabilities.includes(one), context: {scopes: mockScopes}})}));

const Where = () => {
    const {pathname, search, state} = useLocation();
    return <output data-testid='where'>{pathname + decodeURIComponent(search)} {state?.question}</output>;
};
const show = () => render(<MemoryRouter><NavigationHome /><Where /></MemoryRouter>);

beforeEach(() => {
    i18n.changeLanguage('vi-VN');
    localStorage.clear();
    sessionStorage.clear();
    mockCapabilities = ['data_import'];
    mockScopes = {all_graphspaces: true};
    isText2GqlEnabled.mockReturnValue(true);
    api.manage.getGraphList.mockResolvedValue({status: 200, data: {records: [
        {name: 'cong_ty', nickname: 'Công ty', statistic: {vertex: 7, edge: 6}}, {name: 'phim', nickname: 'Phim ảnh'},
    ]}});
    api.manage.getMetaVertexList.mockResolvedValue({status: 200, data: {records: [
        {name: 'người', primary_keys: ['mã'], style: {display_fields: ['tên']}}, {name: 'tổ_chức', primary_keys: ['mã'], style: {display_fields: ['tên']}},
    ]}});
    api.manage.getMetaEdgeList.mockResolvedValue({status: 200, data: {records: [{name: 'làm_ở', source_label: 'người', target_label: 'tổ_chức'}]}});
    api.explore.search.mockResolvedValue({status: 200, data: {vertices: [{id: '2:C1', label: 'tổ_chức', properties: {tên: 'Sao Mai'}}], next: null, complete: true}});
});

test('gõ tên ở trang chủ là tìm ngay trong đồ thị đang chọn', async () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    show();
    const box = await screen.findByRole('combobox');
    fireEvent.change(box, {target: {value: ' Bình '}});
    fireEvent.keyDown(box, {key: 'Enter'});
    expect(screen.getByTestId('where')).toHaveTextContent('/explore?space=DEFAULT&graph=cong_ty&text=Bình');
});

test('thấy các đồ thị của mình, bấm vào đồ thị nào thì đồ thị đó thành đồ thị đang chọn', async () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    show();
    const current = (await screen.findByText('Công ty')).closest('.ant-card');
    expect(within(current).getByText('Đang chọn')).toBeInTheDocument();
    expect(within(current).getByText('7 đối tượng, 6 quan hệ')).toBeInTheDocument();
    const other = screen.getByText('Phim ảnh').closest('.ant-card');
    expect(within(other).getByText('Chưa đếm số lượng')).toBeInTheDocument();
    fireEvent.click(within(other).getByRole('button', {name: 'Xem dữ liệu'}));
    expect(screen.getByTestId('where')).toHaveTextContent('/explore?space=DEFAULT&graph=phim');
    expect(readWorkbenchGraphContext()).toEqual({graphspace: 'DEFAULT', graph: 'phim'});
});

test('chưa có đồ thị nào thì chỉ chỗ tạo, và không bày ô tìm', async () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT'});
    api.manage.getGraphList.mockResolvedValue({status: 200, data: {records: []}});
    show();
    expect(await screen.findByRole('link', {name: 'Tạo đồ thị đầu tiên'})).toHaveAttribute('href', '/graphspace/DEFAULT?create=1');
    expect(screen.queryByRole('combobox')).not.toBeInTheDocument();
});

test('chỉ được xem thì không mời nhập dữ liệu', async () => {
    mockCapabilities = [];
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    show();
    await screen.findByText('Công ty');
    expect(screen.queryByRole('link', {name: /Nhập dữ liệu/})).not.toBeInTheDocument();
    expect(screen.getByRole('link', {name: /Quản lý đồ thị/})).toBeInTheDocument();
});

test('không được tạo đồ thị thì không mời tạo, mà nói phải nhờ ai', async () => {
    mockCapabilities = [];
    mockScopes = {admin_graphspaces: []};
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT'});
    api.manage.getGraphList.mockResolvedValue({status: 200, data: {records: []}});
    show();
    expect(await screen.findByText(i18n.t('need_graph.none_to_see'))).toBeInTheDocument();
    expect(screen.queryByRole('link', {name: 'Tạo đồ thị đầu tiên'})).not.toBeInTheDocument();
    expect(screen.getByRole('link', {name: /Quản lý đồ thị/})).not.toHaveTextContent('Tạo đồ thị mới');
});

test('tắt AI thì không mời hỏi đáp', async () => {
    isText2GqlEnabled.mockReturnValue(false);
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    show();
    await screen.findByText('Công ty');
    expect(screen.queryByText('Hỏi đáp')).not.toBeInTheDocument();
    expect(screen.queryByText('Hỏi thử:')).not.toBeInTheDocument();
});

test('có sẵn vài câu hỏi viết bằng dữ liệu thật, bấm là hỏi luôn', async () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    show();
    const question = await screen.findByRole('link', {name: /làm ở.*Sao Mai/});
    fireEvent.click(question);
    expect(screen.getByTestId('where')).toHaveTextContent(`/ask?space=DEFAULT&graph=cong_ty ${question.textContent}`);
});

test('những người vừa xem hiện lại để mở nhanh, chỉ của đồ thị đang chọn', async () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    addRecent({space: 'DEFAULT', graph: 'cong_ty', id: '1:A', label: 'người', name: 'Trần Văn Mẫu'});
    addRecent({space: 'DEFAULT', graph: 'phim', id: '1:B', label: 'người', name: 'Diễn Viên Khác'});
    show();
    await screen.findByText('Công ty');
    expect(screen.getByRole('link', {name: /Trần Văn Mẫu/})).toHaveAttribute('href', expect.stringContaining('graph=cong_ty&id=1%3AA'));
    expect(screen.queryByText('Diễn Viên Khác')).not.toBeInTheDocument();
});

test('đã chọn đồ thị thì có lối vào phần phân tích', async () => {
    writeWorkbenchGraphContext(localStorage, {graphspace: 'DEFAULT', graph: 'cong_ty'});
    show();
    expect(await screen.findByRole('link', {name: /Tìm mối liên hệ/})).toHaveAttribute('href', '/algorithms/DEFAULT/cong_ty');
});
