import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, Route, Routes, useLocation} from 'react-router-dom';
import TabPage from './index';

let mockCapabilities;
jest.mock('../../auth/AuthContext', () => ({
    useAuthContext: () => ({loading: false, hasCapability: one => mockCapabilities.includes(one)}),
}));
jest.mock('react-i18next', () => ({useTranslation: () => ({t: key => key})}));

const screens = [
    {key: 'a', needs: 'see_a', children: <p>nội dung a</p>},
    {key: 'b', needs: 'see_b', children: <p>nội dung b</p>},
];
const Place = () => <output>{useLocation().pathname}</output>;
const open = path => render(
    <MemoryRouter initialEntries={[path]}>
        <Place />
        <Routes>
            <Route path='/page/:tab?' element={<TabPage path='/page' title='Trang' screens={screens} />} />
            <Route path='/navigation' element={<p>trang chủ</p>} />
        </Routes>
    </MemoryRouter>
);

test('mỗi thẻ có địa chỉ riêng, địa chỉ thiếu thì về thẻ đầu tiên được xem', async () => {
    mockCapabilities = ['see_a', 'see_b'];
    open('/page');
    expect(screen.getByRole('status')).toHaveTextContent('/page/a');
    await userEvent.click(screen.getByRole('tab', {name: 'admin.tab.b'}));
    expect(screen.getByRole('status')).toHaveTextContent('/page/b');
    expect(screen.getByText('nội dung b')).toBeInTheDocument();
});

test('thẻ không có quyền thì không hiện, gõ thẳng địa chỉ cũng không vào được', () => {
    mockCapabilities = ['see_b'];
    open('/page/a');
    expect(screen.getByRole('status')).toHaveTextContent('/page/b');
    expect(screen.queryByRole('tab', {name: 'admin.tab.a'})).not.toBeInTheDocument();
});

test('không có quyền nào thì về trang chủ', () => {
    mockCapabilities = [];
    open('/page/a');
    expect(screen.getByText('trang chủ')).toBeInTheDocument();
});
