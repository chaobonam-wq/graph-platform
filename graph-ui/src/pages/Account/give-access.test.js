import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../api';
import Accounts from './users/Accounts';
import Members from './access/Members';

const mockT = (key, values) => (values?.name ? `${key} ${values.name}` : key);
jest.mock('react-i18next', () => ({...jest.requireActual('react-i18next'), useTranslation: () => ({t: mockT, i18n: {language: 'vi-VN'}})}));
jest.mock('../../auth/AuthContext', () => ({useAuthContext: () => ({context: {user_name: 'admin'}})}));
jest.mock('../../components/SpaceSelect', () => () => null);
jest.mock('../../api', () => ({
    manage: {getGraphSpaceList: jest.fn()},
    auth: {getAccounts: jest.fn(), getMembers: jest.fn(), getRoles: jest.fn(), saveMember: jest.fn(), findAccounts: jest.fn()},
}));

const ok = data => Promise.resolve({status: 200, data});
const account = (username, more) => ({username, nickname: username, super_admin: false, disabled: false, spaces: [], ...more});

beforeEach(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener() {}, removeListener() {}, addEventListener() {}, removeEventListener() {}}));
    api.manage.getGraphSpaceList.mockReturnValue(ok({records: []}));
    api.auth.getAccounts.mockReturnValue(ok({total: 3, records: [
        account('admin', {super_admin: true}), account('lan'), account('minh', {spaces: [{space: 'DEFAULT', admin: false}]}),
    ]}));
    api.auth.getMembers.mockReturnValue(ok([]));
    api.auth.getRoles.mockReturnValue(ok([{id: 7, name: 'Người xem'}]));
    api.auth.saveMember.mockReturnValue(ok({}));
});

test('an account that sees nothing says so and leads straight to its access form', async () => {
    render(
        <MemoryRouter initialEntries={['/account/accounts']}>
            <Routes>
                <Route path='/account/accounts' element={<Accounts />} />
                <Route path='/account/members' element={<Members space='DEFAULT' onSpace={() => {}} />} />
            </Routes>
        </MemoryRouter>
    );
    await screen.findByText('minh', {selector: 'td'}, {timeout: 10000}).catch(() => screen.findAllByText('minh'));
    expect(screen.getAllByText('admin.account.no_access')).toHaveLength(1);

    fireEvent.click(screen.getByRole('button', {name: 'admin.account.give'}));
    expect(await screen.findByText('admin.member.edit_title lan', {}, {timeout: 10000})).toBeInTheDocument();
    fireEvent.click(screen.getByRole('checkbox'));
    // Quản trị không gian thì không phải chọn vai trò nữa.
    await waitFor(() => expect(screen.queryByLabelText('admin.member.roles')).not.toBeInTheDocument(), {timeout: 10000});
    fireEvent.click(screen.getByRole('button', {name: 'common.action.save'}));
    await waitFor(() => expect(api.auth.saveMember).toHaveBeenCalledWith('DEFAULT', 'lan', {admin: true, roles: []}), {timeout: 10000});
    await waitFor(() => expect(api.auth.getMembers).toHaveBeenCalledTimes(2), {timeout: 10000});
});
