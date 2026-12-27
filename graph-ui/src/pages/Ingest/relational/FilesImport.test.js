import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../../api';
import FilesImport from './FilesImport';

let mockAccess;
jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'vi-VN'}})};
});
jest.mock('../../../auth/graphspaceAccess', () => ({useGraphAccess: () => mockAccess}));
jest.mock('../../../components/GraphPicture', () => ({graph}) => <div>{`vẽ ${graph.vertices.length} đỉnh ${graph.edges.length} cạnh`}</div>);
jest.mock('../../../api', () => ({
    ingest: {uploadTables: jest.fn(), proposeFiles: jest.fn(), buildFiles: jest.fn(), watchImports: jest.fn()}, manage: {getGraph: jest.fn()},
}));

const ok = data => Promise.resolve({status: 200, data});
const field = (column, key = false) => ({column, type: 'TEXT', key, use: true});
const received = (file, name) => ({file, file_name: name, size: 2048, format: {type: 'CSV'}});
const PLAN = {
    tables: [
        {schema: null, table: 'người', use: 'VERTEX', label: 'người', display: 'họ tên', fields: [field('mã', true), field('họ tên')], links: [], notes: []},
        {
            schema: null, table: 'sức_khỏe', use: 'EXTEND', label: 'người', display: null, fields: [field('mã người', true), field('chiều cao')], notes: [],
            links: [{columns: ['mã người'], schema: null, table: 'người', label: 'có_người', inward: false, use: true}],
        },
        {schema: null, table: 'nhật_ký', use: 'SKIP', label: 'nhật_ký', display: null, fields: [field('lúc'), field('việc')], links: [], notes: [{remark: 'NO_KEY', columns: [], table: null}]},
    ],
};
const open = () => render(
    <MemoryRouter initialEntries={['/task/files?space=S&graph=g']}>
        <Routes>
            <Route path='/task/files' element={<FilesImport />} />
            <Route path='/explore' element={<div>đã sang trang tìm dữ liệu</div>} />
        </Routes>
    </MemoryRouter>);
const drop = (container, ...names) => fireEvent.change(container.querySelector('input[type=file]'), {target: {files: names.map(name => new File(['a'], name))}});
const button = name => screen.findByRole('button', {name});

beforeAll(() => {
    window.matchMedia ??= () => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
});

beforeEach(() => {
    jest.clearAllMocks();
    mockAccess = {keep: true};
    api.manage.getGraph.mockImplementation(() => ok({nickname: 'Dân cư'}));
    api.ingest.uploadTables.mockImplementation((space, file) => ok([received(`mã ${file.name}`, file.name)]));
    api.ingest.proposeFiles.mockImplementation(() => ok(PLAN));
    const run = more => ({status: 'SUCCESS', rows_read: 10, rows_failed: 0, ...more});
    api.ingest.watchImports.mockImplementation(() => ok({records: [{id: 2, name: 'b', last_run: run({rows_failed: 3})}, {id: 1, name: 'a', last_run: run()}, {id: 9, name: 'việc cũ', last_run: run({status: 'RUNNING'})}]}));
    api.ingest.buildFiles.mockImplementation(() => ok({jobs: [{id: 1}, {id: 2}]}));
});

test('thả nhiều file, xem đề xuất rồi dựng', async () => {
    const {container} = open();
    drop(container, 'người.csv', 'sức khỏe.csv');
    // Lần vẽ đầu tiên phải nạp cả thư viện giao diện nên lâu hơn hẳn.
    expect(await screen.findByText('sức khỏe', {}, {timeout: 10000})).toBeInTheDocument();
    await waitFor(() => expect(screen.getByText('ingest.database.propose').closest('button')).toBeEnabled(), {timeout: 10000});
    fireEvent.click(await button('ingest.database.propose'));
    expect(await screen.findByText('vẽ 1 đỉnh 0 cạnh')).toBeInTheDocument();
    expect(screen.getByText('ingest.database.added_to')).toBeInTheDocument();
    fireEvent.click(await button('ingest.database.build'));
    expect(await screen.findByText('ingest.result.finished')).toBeInTheDocument();
    expect(screen.getByText('ingest.result.wrong')).toBeInTheDocument();
    fireEvent.click(await button('ingest.result.look'));
    expect(await screen.findByText('đã sang trang tìm dữ liệu')).toBeInTheDocument();
    const [, , sent] = api.ingest.buildFiles.mock.calls[0];
    expect(sent.name).toBe('Dân cư');
    expect(sent.files).toEqual([
        {file: 'mã người.csv', file_name: 'người.csv', format: {type: 'CSV'}},
        {file: 'mã sức khỏe.csv', file_name: 'sức khỏe.csv', format: {type: 'CSV'}},
    ]);
    expect(sent.plan).toEqual(PLAN);
});

test('mỗi trang tính là một bảng, thả lại file cùng tên thì thay, bỏ bớt được', async () => {
    api.ingest.uploadTables.mockImplementationOnce(() => ok([received('1', 'Người'), received('2', 'Nơi ở')])).mockImplementationOnce(() => ok([received('3', 'Người')]));
    const {container} = open();
    drop(container, 'dân cư.xlsx');
    expect(await screen.findByText('Nơi ở')).toBeInTheDocument();
    drop(container, 'dân cư mới.xlsx');
    expect(await screen.findByText('dân cư mới.xlsx')).toBeInTheDocument();
    fireEvent.click(screen.getAllByText('ingest.files.leave_out')[0]);
    await waitFor(() => expect(screen.queryByText('Nơi ở')).not.toBeInTheDocument());
    fireEvent.click(await button('ingest.database.propose'));
    await waitFor(() => expect(api.ingest.proposeFiles).toHaveBeenCalled());
    expect(api.ingest.proposeFiles.mock.calls[0][2]).toEqual({files: [{file: '3', file_name: 'Người', format: {type: 'CSV'}}], keys: {}, accept_suggestions: false});
});

test('bảng không có khóa thì mở ra tự chọn, máy đoán lại với cột ấy', async () => {
    const {container} = open();
    drop(container, 'nhật ký.csv');
    fireEvent.click(await button('ingest.database.propose'));
    expect(await screen.findByText('ingest.files.no_key')).toBeInTheDocument();
    fireEvent.click(container.querySelectorAll('.ant-table-row-expand-icon')[2]);
    fireEvent.mouseDown(await screen.findByRole('combobox', {name: 'ingest.files.key'}));
    fireEvent.click(await screen.findByTitle('lúc'));
    fireEvent.click(await button('ingest.files.guess_again'));
    await waitFor(() => expect(api.ingest.proposeFiles).toHaveBeenCalledTimes(2));
    expect(api.ingest.proposeFiles.mock.calls[1][2].keys).toEqual({nhật_ký: ['lúc']});
});

test('mối nối máy thấy chỉ là gợi ý: nêu số liệu, người dùng đồng ý thì mới dùng', async () => {
    const guess = use => ({tables: [
        PLAN.tables[0],
        {
            schema: null, table: 'lương', use: 'VERTEX', label: 'lương', display: null, fields: [field('kỳ', true), field('của ai')], notes: [],
            links: [{columns: ['của ai'], schema: null, table: 'người', label: 'của_ai', inward: false, use, evidence: {matched: 9, checked: 10, partial: false}}],
        },
    ]});
    api.ingest.proposeFiles.mockImplementation((space, graph, {accept_suggestions: all}) => ok(guess(all)));
    const {container} = open();
    drop(container, 'lương.csv');
    fireEvent.click(await button('ingest.database.propose'));
    expect(await screen.findByText('vẽ 2 đỉnh 0 cạnh')).toBeInTheDocument();
    fireEvent.click(container.querySelectorAll('.ant-table-row-expand-icon')[1]);
    expect(await screen.findByText('ingest.files.evidence')).toBeInTheDocument();
    fireEvent.click(await button('ingest.files.accept'));
    expect(await screen.findByText('vẽ 2 đỉnh 1 cạnh')).toBeInTheDocument();
    expect(screen.queryByText('ingest.files.suggestions')).not.toBeInTheDocument();
    // Đổi khóa sau đó thì vẫn giữ ý đã đồng ý.
    fireEvent.mouseDown(screen.getByRole('combobox', {name: 'ingest.files.key'}));
    fireEvent.click(await screen.findByTitle('của ai'));
    fireEvent.click(await button('ingest.files.guess_again'));
    await waitFor(() => expect(api.ingest.proposeFiles).toHaveBeenCalledTimes(3));
    expect(api.ingest.proposeFiles.mock.calls[2][2]).toMatchObject({keys: {lương: ['kỳ', 'của ai']}, accept_suggestions: true});
});

test('tự thêm mối nối mà máy không thấy', async () => {
    const {container} = open();
    drop(container, 'nhật ký.csv');
    fireEvent.click(await button('ingest.database.propose'));
    await screen.findByText('vẽ 1 đỉnh 0 cạnh');
    fireEvent.click(container.querySelectorAll('.ant-table-row-expand-icon')[0]);
    fireEvent.click(await button(/ingest.database.add_link/));
    fireEvent.mouseDown(screen.getByRole('combobox', {name: 'ingest.database.link_to'}));
    fireEvent.click(await screen.findByTitle('người'));
    expect(await button('ingest.database.link_add')).toBeDisabled();
    fireEvent.mouseDown(await screen.findByRole('combobox', {name: 'ingest.database.link_column'}));
    fireEvent.click((await screen.findAllByTitle('họ tên')).at(-1));
    fireEvent.click(await button('ingest.database.link_add'));
    expect(await screen.findByText('vẽ 1 đỉnh 1 cạnh')).toBeInTheDocument();
    expect(screen.getByLabelText('ingest.database.relation_of')).toHaveValue('họ_tên');
});

test('file hỏng thì nói rõ file nào, các file khác vẫn dùng được', async () => {
    api.ingest.uploadTables.mockImplementationOnce(() => Promise.resolve({status: 400, message: 'không đọc được'}));
    const {container} = open();
    drop(container, 'hỏng.xlsx', 'người.csv');
    expect(await screen.findByText('hỏng.xlsx: không đọc được')).toBeInTheDocument();
    expect(await screen.findByText('người.csv')).toBeInTheDocument();
});

test('không được sửa cấu trúc thì nói rõ, chưa hỏi xong quyền thì chưa nói gì', () => {
    mockAccess = {keep: false, asking: true};
    const {unmount} = open();
    expect(screen.queryByText('ingest.files.keeper_only')).not.toBeInTheDocument();
    unmount();
    mockAccess = {keep: false};
    const {container} = open();
    expect(screen.getByText('ingest.files.keeper_only')).toBeInTheDocument();
    expect(container.querySelector('input[type=file]')).toBeNull();
});
