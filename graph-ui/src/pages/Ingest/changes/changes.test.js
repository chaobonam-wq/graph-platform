import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import * as api from '../../../api';
import ChangesForm from './ChangesForm';

jest.mock('react-i18next', () => ({
    initReactI18next: {type: '3rdParty', init: () => {}},
    useTranslation: () => ({t: (key, values) => (values ? `${key} ${JSON.stringify(values)}` : key), i18n: {language: 'vi'}}),
}));
jest.mock('../../../api', () => ({ingest: {getChanges: jest.fn(), saveChanges: jest.fn()}}));

const show = async data => {
    const onClose = jest.fn();
    api.ingest.getChanges.mockResolvedValue({status: 200, data: {ready: true, changes: 'OFF', topic: 'graph-DEFAULT-g', waiting: 0, sent_at: null, error: null, ...data}});
    render(<ChangesForm space='DEFAULT' graph='g' onClose={onClose} />);
    await screen.findAllByRole('radio');
    return onClose;
};
const option = value => screen.getByRole('radio', {name: new RegExp(`modes.${value}`)});
const save = () => screen.getByRole('button', {name: 'common.action.save'});

beforeEach(() => {
    jest.clearAllMocks();
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}}));
});

test('chưa khai báo Kafka thì chỉ xem được, và nói rõ phải làm gì', async () => {
    await show({ready: false});
    expect(screen.getByText('ingest.changes.not_ready')).toBeInTheDocument();
    expect(option('IDS')).toBeDisabled();
    expect(save()).toBeDisabled();
});

test('chọn rồi lưu; máy chủ từ chối thì hộp thoại vẫn mở', async () => {
    api.ingest.saveChanges.mockResolvedValueOnce({status: 400}).mockResolvedValueOnce({status: 200});
    const onClose = await show();
    await userEvent.click(option('FULL'));
    await userEvent.click(save());
    await waitFor(() => expect(api.ingest.saveChanges).toHaveBeenCalledWith('DEFAULT', 'g', 'FULL'));
    expect(onClose).not.toHaveBeenCalled();
    await waitFor(() => expect(save()).toBeEnabled());
    await userEvent.click(save());
    await waitFor(() => expect(onClose).toHaveBeenCalled());
});

test('tắt khi còn thay đổi chưa gửi thì cảnh báo là sẽ bỏ', async () => {
    await show({changes: 'IDS', waiting: 12, error: 'Kafka tắt'});
    expect(screen.getByText('Kafka tắt')).toBeInTheDocument();
    expect(screen.queryByText(/ingest.changes.lost/)).toBeNull();
    await userEvent.click(option('OFF'));
    expect(screen.getByText('ingest.changes.lost {"count":12}')).toBeInTheDocument();
});
