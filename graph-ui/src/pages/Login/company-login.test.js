import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {message} from 'antd';
import Login from './index';
import CompanyAccount from '../My/CompanyAccount';
import * as api from '../../api';
import * as user from '../../utils/auth/user';
import {setConfig} from '../../utils/config/config';
import {assignBrowserLocation, replaceBrowserLocation} from '../../utils/navigation/browserNavigation';

jest.mock('../../utils/navigation/browserNavigation', () => ({assignBrowserLocation: jest.fn(), replaceBrowserLocation: jest.fn()}));
jest.mock('../../api', () => ({
    auth: {login: jest.fn(), getPersonal: jest.fn(), getCompanyLink: jest.fn(), deleteCompanyLink: jest.fn()},
    config: {getConfig: jest.fn()},
}));
jest.mock('react-i18next', () => {
    // Hàm dịch thật giữ nguyên giữa các lần vẽ, nên bản giả cũng phải vậy.
    const t = (key, values) => (values?.time ? `${key} ${values.time}` : key);
    return {useTranslation: () => ({t, i18n: {changeLanguage: jest.fn()}})};
});

const open = (address, page) => {
    window.history.replaceState(null, '', address);
    return render(<MemoryRouter initialEntries={[address]} future={{v7_relativeSplatPath: true, v7_startTransition: true}}>{page}</MemoryRouter>);
};

describe('Đăng nhập bằng tài khoản công ty', () => {
    beforeEach(() => {
        jest.clearAllMocks();
        jest.spyOn(message, 'error').mockImplementation(() => {});
        jest.spyOn(message, 'success').mockImplementation(() => {});
        localStorage.clear();
        sessionStorage.clear();
        window.matchMedia = jest.fn().mockImplementation(() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn(),
            addEventListener: jest.fn(), removeEventListener: jest.fn()}));
        api.config.getConfig.mockResolvedValue({status: 200, data: {}});
    });

    it('chỉ hiện nút khi máy chủ có bật', () => {
        const {unmount} = open('/login', <Login />);
        expect(screen.queryByText('admin.company.login')).not.toBeInTheDocument();
        unmount();

        setConfig({company_login_enabled: true});
        open('/login', <Login />);
        expect(screen.getByText('admin.company.login')).toBeInTheDocument();
    });

    it('bấm nút thì rời sang máy chủ danh tính, không gửi mẫu đăng nhập', async () => {
        setConfig({company_login_enabled: true});
        open('/login', <Login />);
        sessionStorage.setItem('redirect', '/trang-cua-lan-truoc');
        await userEvent.click(screen.getByRole('button', {name: /admin.company.login/}));
        expect(sessionStorage.getItem('redirect')).toBeNull();
        expect(assignBrowserLocation).toHaveBeenCalledWith('/api/v1.3/auth/oidc/start/company');
        expect(api.auth.login).not.toHaveBeenCalled();
    });

    it('quay về thành công thì nhớ mình là ai rồi tới đúng trang định vào', async () => {
        sessionStorage.setItem('redirect', '/gremlin/DEFAULT/ban-hang');
        api.auth.getPersonal.mockResolvedValue({status: 200, data: {user_name: 'an.nguyen'}});
        open('/login?company=ok', <Login />);
        await waitFor(() => expect(replaceBrowserLocation).toHaveBeenCalledWith(`${window.location.origin}/gremlin/DEFAULT/ban-hang`));
        expect(user.getUser().user_name).toBe('an.nguyen');
        expect(localStorage.getItem('user')).toBe('an.nguyen');
        expect(window.location.search).toBe('');
        expect(message.error).not.toHaveBeenCalled();
    });

    it.each([['no_account', 'no_account'], ['name_taken', 'name_taken'], ['<b>x</b>', 'failed']])(
        'kết quả %s thì nói lý do và ở lại trang đăng nhập', async (result, shown) => {
            open(`/login?redirect=%2Fprofile&company=${encodeURIComponent(result)}`, <Login />);
            await waitFor(() => expect(message.error).toHaveBeenCalledWith(`admin.company.result.${shown}`, 8));
            expect(api.auth.getPersonal).not.toHaveBeenCalled();
            expect(replaceBrowserLocation).not.toHaveBeenCalled();
            expect(window.location.search).toBe('?redirect=%2Fprofile');
        });

    it('trang hồ sơ: chưa nối thì mời nối, nối rồi thì cho bỏ', async () => {
        api.auth.getCompanyLink.mockResolvedValueOnce({status: 200, data: {available: true, linked_at: null}});
        const {unmount} = open('/profile?company=used', <CompanyAccount />);
        await userEvent.click(await screen.findByRole('button', {name: 'admin.company.link'}));
        expect(assignBrowserLocation).toHaveBeenCalledWith('/api/v1.3/auth/oidc/start/company?link=true');
        expect(message.error).toHaveBeenCalledWith('admin.company.result.used', 8);
        unmount();

        api.auth.getCompanyLink.mockResolvedValue({status: 200, data: {available: true, linked_at: '2026-12-24 09:00:00'}});
        open('/profile?company=linked', <CompanyAccount />);
        expect(await screen.findByText('admin.company.linked_at 2026-12-24 09:00')).toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'admin.company.unlink'})).toBeInTheDocument();
        expect(message.success).toHaveBeenCalledWith('admin.company.result.linked');
    });

    it('trang hồ sơ: máy chủ không bật thì không có mục này', async () => {
        api.auth.getCompanyLink.mockResolvedValue({status: 200, data: {available: false, linked_at: null}});
        open('/profile', <CompanyAccount />);
        await waitFor(() => expect(api.auth.getCompanyLink).toHaveBeenCalled());
        expect(screen.queryByText('admin.company.title')).not.toBeInTheDocument();
    });
});
