import {fireEvent, render, screen} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../api';
import NeedGraph from './index';

let mockManages;
let mockRecent;
jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t})};
});
jest.mock('../../auth/graphspaceAccess', () => ({useGraphspaceAccess: () => ({canManage: mockManages})}));
jest.mock('../../utils/navigation/workbenchGraphContext', () => ({readWorkbenchGraphContext: () => mockRecent}));
jest.mock('../../api', () => ({manage: {getGraphList: jest.fn()}}));

const open = address => render(
    <MemoryRouter initialEntries={[address]}>
        <Routes>
            <Route element={<NeedGraph />}>
                <Route path='/ask' element={<div>trang hỏi đáp</div>} />
                <Route path='/gremlin/:graphSpace/:graph' element={<div>trang truy vấn</div>} />
            </Route>
            <Route path='/graphspace/:space' element={<div>trang tạo đồ thị</div>} />
        </Routes>
    </MemoryRouter>);
const graphs = records => api.manage.getGraphList.mockResolvedValue({status: 200, data: {records}});

beforeEach(() => {
    mockManages = true;
    mockRecent = {graphspace: 'S'};
    graphs([]);
});

test('đã có đồ thị, chọn từ trước hoặc nằm trên địa chỉ, thì mở thẳng trang', () => {
    open('/gremlin/S/g').unmount();
    mockRecent = {graphspace: 'S', graph: 'g'};
    open('/ask');
    expect(screen.getByText('trang hỏi đáp')).toBeInTheDocument();
    expect(api.manage.getGraphList).not.toHaveBeenCalled();
});

test('chưa có đồ thị nào thì mời tạo', async () => {
    open('/ask');
    expect(await screen.findByText('need_graph.none')).toBeInTheDocument();
    fireEvent.click(screen.getByText('home.graphs.create'));
    expect(screen.getByText('trang tạo đồ thị')).toBeInTheDocument();
});

test('không được tạo đồ thị thì chỉ nói phải nhờ ai', async () => {
    mockManages = false;
    open('/ask');
    expect(await screen.findByText('need_graph.none_to_see')).toBeInTheDocument();
    expect(screen.queryByText('home.graphs.create')).not.toBeInTheDocument();
});

test('có đồ thị mà chưa chọn thì chọn ngay tại chỗ', async () => {
    graphs([{name: 'a', nickname: 'Cửa hàng'}, {name: 'b'}]);
    open('/ask');
    fireEvent.click(await screen.findByText('Cửa hàng'));
    expect(await screen.findByText('trang hỏi đáp')).toBeInTheDocument();
});
