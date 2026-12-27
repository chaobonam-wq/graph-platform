import {act, fireEvent, render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import Ask from './Ask';
import openStream from '../../../api/http/eventStream';

let mockTarget = {space: 'DEFAULT', graph: 'nhan_su'};

jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'en-US'}})};
});
jest.mock('../../../api/http/eventStream', () => jest.fn());
jest.mock('../../../api', () => ({ai: {answersPath: (space, graph) => `${space}/${graph}`}}));
jest.mock('../../../customHook/graph/useTarget', () => () => mockTarget);
jest.mock('../../../customHook/graph/useLabels', () => () => ({data: null}));
jest.mock('../useStatus', () => () => ({data: {chat: {available: true}}}));
jest.mock('./useSuggestions', () => () => ['Có bao nhiêu người?']);
jest.mock('../../../auth/AuthContext', () => ({useAuthContext: () => ({hasCapability: () => true})}));

const show = () => render(<MemoryRouter><Ask /></MemoryRouter>);
const answered = text => (_path, _body, {onEvent}) => {
    onEvent({type: 'result', answer: text, duration_ms: 1200});
    return Promise.resolve();
};
const askSample = () => act(async () => fireEvent.click(screen.getByRole('button', {name: 'Có bao nhiêu người?'})));

beforeEach(() => {
    mockTarget = {space: 'DEFAULT', graph: 'nhan_su'};
    openStream.mockReset();
});

test('chưa hỏi gì thì có lời mời và câu mẫu, bấm câu mẫu là hỏi luôn', async () => {
    openStream.mockImplementation(answered('Có 12 người.'));
    show();
    expect(screen.getByText('ai.ask.start')).toBeInTheDocument();
    await askSample();
    expect(screen.getByText('Có 12 người.')).toBeInTheDocument();
    expect(screen.queryByText('ai.ask.start')).not.toBeInTheDocument();
});

test('đi trang khác rồi quay lại thì cuộc trò chuyện vẫn còn, đồ thị khác thì không thấy', async () => {
    mockTarget = {space: 'DEFAULT', graph: 'cua_hang'};
    openStream.mockImplementation(answered('Có 5 cửa hàng.'));
    const first = show();
    await askSample();
    first.unmount();

    const second = show();
    expect(screen.getByText('Có 5 cửa hàng.')).toBeInTheDocument();
    second.unmount();

    mockTarget = {space: 'DEFAULT', graph: 'khac'};
    show();
    expect(screen.queryByText('Có 5 cửa hàng.')).not.toBeInTheDocument();
});

test('câu đang trả lời dở mà rời trang thì không giữ lại một nửa', async () => {
    mockTarget = {space: 'DEFAULT', graph: 'do_dang'};
    openStream.mockImplementation((_path, _body, {onEvent}) => {
        onEvent({type: 'delta', text: 'Đang viết'});
        return new Promise(() => {});
    });
    const first = show();
    await askSample();
    expect(screen.getByText('Đang viết')).toBeInTheDocument();
    first.unmount();
    show();
    expect(screen.getByText('ai.ask.start')).toBeInTheDocument();
});

test('bắt đầu cuộc trò chuyện mới thì xóa hẳn', async () => {
    mockTarget = {space: 'DEFAULT', graph: 'xoa'};
    openStream.mockImplementation(answered('Xong.'));
    const first = show();
    await askSample();
    fireEvent.click(screen.getByRole('button', {name: 'ai.ask.clear'}));
    first.unmount();
    show();
    expect(screen.getByText('ai.ask.start')).toBeInTheDocument();
});
