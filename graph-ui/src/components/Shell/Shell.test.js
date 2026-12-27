import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../api';
import i18n from '../../i18n';
import {assignBrowserLocation, replaceBrowserLocation} from '../../utils/navigation/browserNavigation';
import {clearLogin, endLogoutTransition, getUser, setUser} from '../../utils/auth/user';
import Shell from './index';

jest.mock('../../api', () => ({auth: {status: jest.fn(), logout: jest.fn()}}));
jest.mock('../../utils/navigation/browserNavigation', () => ({assignBrowserLocation: jest.fn(), replaceBrowserLocation: jest.fn()}));
jest.mock('../../utils/config/config', () => ({isAlgorithmsEnabled: () => true, isDataImportEnabled: () => true, isPdEnabled: () => true, isText2GqlEnabled: () => true, isAuthEnabled: () => true}));
jest.mock('../../auth/AuthContext', () => ({useAuthContext: () => ({context: {capabilities: ['data_import']}})}));
jest.mock('../../customHook/graph/useStartGraph', () => () => true);
jest.mock('../GraphContextSwitcher', () => () => <div>chọn đồ thị</div>);
jest.mock('../QuickFind', () => () => <div>ô tìm nhanh</div>);

let narrow = false;
const show = (path = '/explore') => render(
    <MemoryRouter initialEntries={[path]}>
        <Routes><Route element={<Shell />}><Route path='*' element={<p>nội dung</p>} /></Route></Routes>
    </MemoryRouter>);
const signIn = () => setUser({id: 'lan', user_name: 'lan', user_nickname: 'Nguyễn Mẫu Lan'});

beforeEach(async () => {
    narrow = false;
    window.matchMedia = query => ({matches: narrow && query.includes('900px'), addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
    localStorage.clear();
    sessionStorage.clear();
    jest.clearAllMocks();
    endLogoutTransition();
    api.auth.status.mockResolvedValue({status: 200});
    signIn();
    await i18n.changeLanguage('vi-VN');
});

test('shows the areas, the pages of the open area and the name of the page', async () => {
    show();
    const areas = screen.getByRole('navigation', {name: 'Các khu việc'});
    expect(within(areas).getAllByRole('link').map(link => link.textContent)).toEqual(['Tra cứu', 'Dữ liệu', 'Phân tích']);
    expect(within(areas).getByRole('link', {name: /Tra cứu/})).toHaveAttribute('aria-current', 'true');
    const pages = screen.getByRole('navigation', {name: i18n.t('workbench.navigation')});
    expect(within(pages).getByRole('link', {name: /Trang chủ/})).toHaveAttribute('href', '/navigation');
    expect(within(pages).getByText('chọn đồ thị')).toBeVisible();
    await waitFor(() => expect(document.title).toBe(`${i18n.t('explore.title')} · Graph Platform`));
    expect(screen.getByRole('main')).toHaveTextContent('nội dung');
});

test('no area is marked on a page of its own, and the menu still leads somewhere', () => {
    show('/profile');
    const areas = screen.getByRole('navigation', {name: 'Các khu việc'});
    within(areas).getAllByRole('link').forEach(link => expect(link).not.toHaveAttribute('aria-current'));
    expect(screen.getByRole('link', {name: /Trang chủ/})).toBeInTheDocument();
    expect(screen.queryByText('chọn đồ thị')).not.toBeInTheDocument();
});

test('remembers that the menu was folded', () => {
    const {unmount} = show();
    fireEvent.click(screen.getByRole('button', {name: i18n.t('workbench.navigation_close')}));
    unmount();
    show();
    expect(screen.getByRole('button', {name: i18n.t('workbench.navigation_open')})).toHaveAttribute('aria-expanded', 'false');
});

test('on a phone everything sits in a drawer', async () => {
    narrow = true;
    show();
    expect(screen.queryByText('ô tìm nhanh')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: i18n.t('workbench.navigation_open')}));
    const drawer = await screen.findByRole('dialog');
    expect(within(drawer).getByRole('link', {name: /Truy vấn đồ thị/})).toBeInTheDocument();
    expect(within(drawer).getByRole('link', {name: /Nhập dữ liệu/})).toBeInTheDocument();
});

test('an ended session goes to the sign-in page and remembers the place', async () => {
    api.auth.status.mockResolvedValue({status: 401});
    show('/explore?graph=g');
    await waitFor(() => expect(assignBrowserLocation).toHaveBeenCalledWith('/login?redirect=%2Fexplore%3Fgraph%3Dg'));
    expect(sessionStorage.getItem('redirect')).toBe('/explore?graph=g');
    expect(getUser()?.id).toBeUndefined();
});

test('nobody signed in: straight to the sign-in page without asking the server', () => {
    clearLogin();
    show();
    expect(assignBrowserLocation).toHaveBeenCalledWith('/login?redirect=%2Fexplore');
    expect(api.auth.status).not.toHaveBeenCalled();
});

test('a network failure does not sign anyone out', async () => {
    api.auth.status.mockRejectedValue(new Error('offline'));
    show();
    await act(async () => {});
    expect(assignBrowserLocation).not.toHaveBeenCalled();
    expect(getUser().id).toBe('lan');
});

const leave = async () => {
    fireEvent.click(await screen.findByRole('button', {name: /Nguyễn Mẫu Lan/}));
    fireEvent.click(await screen.findByText(i18n.t('Topbar.exit.name')));
};

test('signs out', async () => {
    api.auth.logout.mockResolvedValue({status: 200});
    show();
    expect(await screen.findByRole('button', {name: /Nguyễn Mẫu Lan/})).toHaveTextContent('NL');
    await leave();
    await waitFor(() => expect(replaceBrowserLocation).toHaveBeenCalledWith('/login'));
    expect(getUser()?.id).toBeUndefined();
});

test('stays signed in when the server could not sign out', async () => {
    api.auth.logout.mockResolvedValue({status: 500});
    show();
    await leave();
    await waitFor(() => expect(api.auth.logout).toHaveBeenCalled());
    expect(replaceBrowserLocation).not.toHaveBeenCalled();
    expect(getUser().id).toBe('lan');
});
