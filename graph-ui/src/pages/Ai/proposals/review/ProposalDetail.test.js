import {fireEvent, render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import * as api from '../../../../api';
import ProposalDetail from './ProposalDetail';

jest.mock('react-i18next', () => {
    const t = (key, values) => (values?.kinds ? `${key}: ${values.kinds}` : key);
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'vi'}})};
});
jest.mock('../../../../api', () => ({ai: {getProposal: jest.fn(), getDocuments: jest.fn()}}));
jest.mock('../../../../customHook/graph/useTarget', () => () => ({space: 'DEFAULT', graph: 'nhan_su', query: ''}));
jest.mock('../../../../customHook/graph/useLabels', () => () => ({data: {vertices: [{name: 'người'}, {name: 'công_ty'}]}}));
jest.mock('../../useStatus', () => () => ({data: {extract: {available: true}, schema: {available: true}, proposals: {writable: true}}}));

const show = found => {
    api.ai.getProposal.mockResolvedValue({status: 200, data: {
        id: 1, name: 'Nhà tôi', status: 'READY', items: [], pending: 0, accepted: 0, rejected: 0, document_id: null, text: 'Tôi nuôi một con mèo', ...found,
    }});
    render(<MemoryRouter><ProposalDetail /></MemoryRouter>);
};

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}}));
});

test('AI không tìm thấy gì thì nói đồ thị nhận những loại nào, và mở lại đúng văn bản đó để sửa', async () => {
    show({});
    expect(await screen.findByText('ai.proposal.nothing.about: người, công ty', {}, {timeout: 10000})).toBeInTheDocument();
    expect(screen.queryByText('ai.proposal.accept_all')).not.toBeInTheDocument();
    fireEvent.click(screen.getByText('ai.proposal.nothing.again').closest('button'));
    expect(await screen.findByDisplayValue('Tôi nuôi một con mèo', {}, {timeout: 10000})).toBeInTheDocument();
});

test('muốn thêm loại còn thiếu thì cũng dùng lại văn bản đó', async () => {
    show({});
    fireEvent.click((await screen.findByText('ai.proposal.nothing.schema', {}, {timeout: 10000})).closest('button'));
    expect(await screen.findByText('ai.schema.suggest', {}, {timeout: 10000})).toBeInTheDocument();
    expect(screen.getByDisplayValue('Tôi nuôi một con mèo')).toBeInTheDocument();
});

test('AI còn đang đọc thì chưa kết luận là không có gì', async () => {
    show({status: 'READING', done: 0, total: 3});
    expect(await screen.findByText('ai.waiting', {}, {timeout: 10000})).toBeInTheDocument();
    expect(screen.queryByText('ai.proposal.nothing.title')).not.toBeInTheDocument();
});
