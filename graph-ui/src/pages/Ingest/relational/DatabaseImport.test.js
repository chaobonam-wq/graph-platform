import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../../api';
import DatabaseImport from './DatabaseImport';

let mockManages = true;
jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'vi-VN'}})};
});
jest.mock('../../../auth/graphspaceAccess', () => ({useGraphspaceAccess: () => ({canManage: mockManages})}));
jest.mock('../../../components/GraphPicture', () => ({graph}) => <div>{`vẽ ${graph.vertices.length} đỉnh ${graph.edges.length} cạnh`}</div>);
jest.mock('../../../api', () => ({ingest: {getTables: jest.fn(), proposeDatabase: jest.fn(), buildDatabase: jest.fn(), watchImports: jest.fn()}}));

const ok = data => Promise.resolve({status: 200, data});
const field = (column, key = false) => ({column, type: 'TEXT', key, use: true});
const PLAN = {
    tables: [
        {schema: 'public', table: 'phong', use: 'VERTEX', label: 'phòng', display: 'ten', fields: [field('ma', true), field('ten')], links: [], notes: []},
        {
            schema: 'public', table: 'nguoi', use: 'VERTEX', label: 'người', display: 'ten', fields: [field('ma', true), field('ten'), field('ma_phong')], notes: [],
            links: [{columns: ['ma_phong'], schema: 'public', table: 'phong', label: 'thuộc', inward: false, use: true}],
        },
    ],
};
const open = () => render(
    <MemoryRouter initialEntries={['/task/database?space=S&graph=g']}>
        <Routes>
            <Route path='/task/database' element={<DatabaseImport />} />
            <Route path='/task' element={<div>đã sang trang việc nhập</div>} />
        </Routes>
    </MemoryRouter>);
const button = name => screen.findByRole('button', {name});
const connect = async () => {
    fireEvent.change(await screen.findByLabelText('ingest.source.database'), {target: {value: 'nhan_su_cua_cong_ty_mau'}});
    fireEvent.change(screen.getByLabelText('ingest.source.host'), {target: {value: '10.0.0.5'}});
    fireEvent.click(await button('ingest.source.list_tables'));
};

beforeAll(() => {
    window.matchMedia ??= () => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
});

beforeEach(() => {
    jest.clearAllMocks();
    mockManages = true;
    api.ingest.getTables.mockImplementation(() => ok(['phong', 'nguoi', 'nhat_ky'].map(table => ({schema: 'public', table}))));
    api.ingest.proposeDatabase.mockImplementation(() => ok(PLAN));
    api.ingest.watchImports.mockImplementation(() => ok({records: [{id: 1, name: 'a', last_run: {status: 'RUNNING', rows_read: 5, rows_failed: 0}}]}));
    api.ingest.buildDatabase.mockImplementation(() => ok({jobs: [{id: 1}, {id: 2}]}));
});

test('nối tới, bỏ bớt bảng, đổi tên gọi rồi dựng', async () => {
    open();
    await connect();
    fireEvent.click(await screen.findByLabelText('nhat_ky'));
    fireEvent.click(await button('ingest.database.propose'));
    expect(await screen.findByText('vẽ 2 đỉnh 1 cạnh')).toBeInTheDocument();
    expect(api.ingest.proposeDatabase).toHaveBeenCalledWith('S', 'g', expect.objectContaining({
        config: expect.objectContaining({kind: 'POSTGRESQL', host: '10.0.0.5', port: 5432}), tables: [{schema: 'public', table: 'phong'}, {schema: 'public', table: 'nguoi'}],
    }));
    const [name] = screen.getAllByLabelText('ingest.database.label_of');
    fireEvent.change(name, {target: {value: ''}});
    expect(await screen.findByText('ingest.database.problems.label_missing')).toBeInTheDocument();
    expect(await button('ingest.database.build')).toBeDisabled();
    fireEvent.change(name, {target: {value: 'phòng ban'}});
    fireEvent.click(await button('ingest.database.build'));
    expect(await screen.findByText('ingest.result.running')).toBeInTheDocument();
    fireEvent.click(await button('ingest.result.jobs'));
    expect(await screen.findByText('đã sang trang việc nhập')).toBeInTheDocument();
    const [, , sent] = api.ingest.buildDatabase.mock.calls[0];
    expect(sent.name).toBe('nhan_su_cua_cong_ty_');
    expect(sent.plan.tables.map(({label}) => label)).toEqual(['phòng ban', 'người']);
});

test('nối không được thì lý do ở lại trên màn', async () => {
    api.ingest.getTables.mockResolvedValueOnce({status: 502, message: 'Không nối được tới 10.0.0.5:5432'});
    open();
    await connect();
    expect(await screen.findByText('Không nối được tới 10.0.0.5:5432')).toBeInTheDocument();
    fireEvent.click(await button('ingest.source.list_tables'));
    expect(await screen.findByLabelText('nhat_ky')).toBeInTheDocument();
    expect(screen.queryByText('Không nối được tới 10.0.0.5:5432')).not.toBeInTheDocument();
});

test('đổi nơi nối tới thì danh sách bảng cũ biến mất', async () => {
    open();
    await connect();
    await button('ingest.database.propose');
    fireEvent.click(await button('ingest.database.change'));
    fireEvent.change(screen.getByLabelText('ingest.source.host'), {target: {value: '10.0.0.6'}});
    await waitFor(() => expect(screen.queryByLabelText('nhat_ky')).not.toBeInTheDocument());
});

test('không quản trị không gian thì nói rõ và không hiện ô nhập', () => {
    mockManages = false;
    open();
    expect(screen.getByText('ingest.source.admin_only')).toBeInTheDocument();
    expect(screen.queryByLabelText('ingest.source.host')).not.toBeInTheDocument();
});
