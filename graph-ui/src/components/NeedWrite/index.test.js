import {render, screen} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../api';
import NeedWrite from './index';

let mockCapabilities;
jest.mock('../../api', () => ({manage: {getGraph: jest.fn()}}));
jest.mock('../../auth/AuthContext', () => ({useAuthContext: () => ({loading: false, hasCapability: name => mockCapabilities.includes(name)})}));
jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t})};
});

const open = props => render(
    <MemoryRouter initialEntries={['/task?space=A&graph=g']}>
        <Routes><Route element={<NeedWrite {...props} />}><Route path='/task' element={<p>trang nhập</p>} /></Route></Routes>
    </MemoryRouter>
);
const allow = write => api.manage.getGraph.mockResolvedValue({status: 200, data: {access: {write}}});

beforeEach(() => {
    mockCapabilities = ['data_import'];
    api.manage.getGraph.mockReset();
});

test('ghi được vào đồ thị thì mở trang', async () => {
    allow(true);
    open();
    expect(await screen.findByText('trang nhập')).toBeInTheDocument();
});

test('chỉ được xem đồ thị này thì được báo ngay, trang nhập không mở', async () => {
    allow(false);
    open();
    expect(await screen.findByText('need_write.this_graph')).toBeInTheDocument();
    expect(screen.queryByText('trang nhập')).not.toBeInTheDocument();
});

test('không ghi được vào đồ thị nào thì khỏi hỏi máy chủ', () => {
    mockCapabilities = [];
    open();
    expect(screen.getByText('need_write.nowhere')).toBeInTheDocument();
});

test('trang của cả không gian không xét riêng một đồ thị', () => {
    open({anyGraph: true});
    expect(screen.getByText('trang nhập')).toBeInTheDocument();
    expect(api.manage.getGraph).not.toHaveBeenCalled();
});

test('không hỏi được quyền thì vẫn mở trang, để trang tự báo lỗi', async () => {
    api.manage.getGraph.mockRejectedValue(new Error('mất mạng'));
    open();
    expect(await screen.findByText('trang nhập')).toBeInTheDocument();
});
