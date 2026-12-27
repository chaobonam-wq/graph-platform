import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import * as api from '../../../api';
import Servers from './Servers';

jest.mock('react-i18next', () => ({
    initReactI18next: {type: '3rdParty', init: () => {}},
    useTranslation: () => ({t: (key, values) => (values ? `${key} ${JSON.stringify(values)}` : key), i18n: {language: 'vi'}}),
}));
jest.mock('../../../api', () => ({
    operations: {getServers: jest.fn(), addServer: jest.fn(), leadServer: jest.fn(), removeServer: jest.fn()},
}));

const server = (id, more) => ({id, http_address: `${id}:8080`, raft_address: `${id}:9080`, leading: false, alive: true, behind: 0, ...more});
const show = async servers => {
    api.operations.getServers.mockResolvedValue({status: 200, data: {enabled: true, servers}});
    render(<Servers />);
    await screen.findByText('a:8080');
};
const row = id => screen.getByText(`${id}:8080`).closest('tr');

beforeEach(() => {
    jest.clearAllMocks();
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}}));
});

test('máy chính không có nút nào, máy mất liên lạc thì không cho làm máy chính', async () => {
    await show([server('a', {leading: true}), server('b'), server('c', {alive: false, behind: 12})]);
    expect(within(row('a')).queryByRole('button')).toBeNull();
    expect(within(row('b')).getByRole('button', {name: 'admin.servers.lead'})).toBeEnabled();
    expect(within(row('c')).getByRole('button', {name: 'admin.servers.lead'})).toBeDisabled();
    expect(within(row('c')).getByText('admin.servers.down')).toBeInTheDocument();
    expect(screen.getByText('admin.servers.no_spare')).toBeInTheDocument();
});

test('hỏi lại rồi mới đổi máy chính', async () => {
    api.operations.leadServer.mockResolvedValue({status: 200});
    await show([server('a', {leading: true}), server('b'), server('c')]);
    await userEvent.click(within(row('b')).getByRole('button', {name: 'admin.servers.lead'}));
    expect(api.operations.leadServer).not.toHaveBeenCalled();
    const dialog = await screen.findByRole('dialog');
    await userEvent.click(within(dialog).getAllByRole('button').at(-1));
    await waitFor(() => expect(api.operations.leadServer).toHaveBeenCalledWith('b'));
});

test('thêm máy hỏng thì hộp thoại vẫn mở để sửa', async () => {
    api.operations.addServer.mockResolvedValueOnce({status: 400}).mockResolvedValueOnce({status: 200});
    await show([server('a', {leading: true})]);
    await userEvent.click(screen.getByRole('button', {name: /admin.servers.add/}));
    const dialog = await screen.findByRole('dialog');
    await userEvent.type(within(dialog).getByRole('textbox'), ' d=h:1:2 ');
    const save = within(dialog).getByRole('button', {name: 'admin.servers.add'});
    await userEvent.click(save);
    await waitFor(() => expect(api.operations.addServer).toHaveBeenCalledWith('d=h:1:2'));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    await waitFor(() => expect(save).not.toHaveClass('ant-btn-loading'));
    await userEvent.click(save);
    await waitFor(() => expect(api.operations.addServer).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
});
