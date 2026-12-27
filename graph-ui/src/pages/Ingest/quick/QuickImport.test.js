import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import * as api from '../../../api';
import QuickImport from './QuickImport';

jest.mock('react-i18next', () => {
    const t = key => key;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'vi-VN'}})};
});
jest.mock('../../../components/GraphPicture', () => ({graph}) => <div>{`vẽ ${graph.vertices.length} đỉnh`}</div>);
jest.mock('../../../api', () => ({
    manage: {
        getMetaVertexList: jest.fn(), getMetaEdgeList: jest.fn(), getMetaPropertyList: jest.fn(), addMetaProperty: jest.fn(), addMetaVertex: jest.fn(),
        updateMetaVertex: jest.fn(), addMetaEdge: jest.fn(),
    },
    ingest: {uploadFile: jest.fn(), tryDatasource: jest.fn(), saveDatasource: jest.fn(), saveImport: jest.fn(), runImport: jest.fn(), watchImports: jest.fn()},
}));

const ok = data => Promise.resolve({status: 200, data});
const open = () => render(
    <MemoryRouter initialEntries={['/task/quick?space=S&graph=g']}>
        <Routes>
            <Route path='/task/quick' element={<QuickImport />} />
            <Route path='/task/detail/:id' element={<div>đã sang trang lượt nhập</div>} />
        </Routes>
    </MemoryRouter>);
const pick = async container => {
    await screen.findByText('common.drop_file');
    fireEvent.change(container.querySelector('input[type=file]'), {target: {files: [new File(['x'], 'khách.csv')]}});
};

beforeAll(() => {
    window.matchMedia ??= () => ({matches: false, addListener: () => {}, removeListener: () => {}, addEventListener: () => {}, removeEventListener: () => {}});
});

beforeEach(() => {
    jest.clearAllMocks();
    const {manage, ingest} = api;
    for (const list of [manage.getMetaVertexList, manage.getMetaEdgeList, manage.getMetaPropertyList]) list.mockImplementation(() => ok({records: []}));
    for (const add of [manage.addMetaProperty, manage.addMetaVertex, manage.addMetaEdge, ingest.runImport]) add.mockImplementation(() => ok({}));
    ingest.uploadFile.mockImplementation(() => ok({file: 'f1', file_name: 'khách.csv', format: {kind: 'CSV', delimiter: ','}}));
    ingest.tryDatasource.mockImplementation(() => ok({
        columns: ['mã', 'thành phố'],
        rows: [['K1', 'Huế'], ['K2', 'Huế'], ['K3', 'Vinh']].map(([code, city], at) => ({place: String(at), cells: {mã: code, 'thành phố': city}})),
    }));
    ingest.watchImports.mockImplementation(() => ok({records: []}));
    ingest.saveDatasource.mockImplementation(() => ok({id: 7}));
    ingest.saveImport.mockImplementation(() => ok({id: 9}));
});

test('tải file, xem trước rồi nhập: khai báo cấu trúc trước, chạy sau', async () => {
    const {container} = open();
    await pick(container);
    // Chưa ai chọn quan hệ nào thì chỉ có ba dòng, mỗi dòng một đỉnh.
    expect(await screen.findByText('vẽ 3 đỉnh')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'ingest.quick.split_of'}));
    expect(await screen.findByText('vẽ 5 đỉnh')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'ingest.quick.start'}));
    expect(await screen.findByText('đã sang trang lượt nhập')).toBeInTheDocument();
    expect(api.manage.addMetaVertex.mock.calls.map(([, , form]) => form.name)).toEqual(['khách', 'thành_phố']);
    expect(api.manage.addMetaEdge).toHaveBeenCalledWith('S', 'g', expect.objectContaining({name: 'thành_phố', source_label: 'khách', target_label: 'thành_phố'}));
    expect(api.ingest.saveImport.mock.calls[0][3]).toMatchObject({datasource_id: 7, schedule: 'MANUAL'});
    expect(api.ingest.runImport).toHaveBeenCalledWith('S', 'g', 9, false);
    expect(api.manage.addMetaEdge.mock.invocationCallOrder[0]).toBeLessThan(api.ingest.runImport.mock.invocationCallOrder[0]);
});

test('hỏng giữa chừng thì nói lý do, và lần sau dùng lại nguồn đã lưu', async () => {
    api.ingest.saveImport.mockImplementationOnce(() => Promise.resolve({status: 400, message: 'Chưa lưu được'}));
    const {container} = open();
    await pick(container);
    await screen.findByText('vẽ 3 đỉnh');
    fireEvent.click(screen.getByRole('button', {name: 'ingest.quick.start'}));
    expect(await screen.findByText('Chưa lưu được')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'ingest.quick.start'}));
    expect(await screen.findByText('đã sang trang lượt nhập')).toBeInTheDocument();
    expect(api.ingest.saveDatasource).toHaveBeenCalledTimes(1);
});

test('chưa nói mỗi dòng là gì thì chưa cho nhập', async () => {
    const {container} = open();
    await pick(container);
    await screen.findByText('vẽ 3 đỉnh');
    fireEvent.change(container.querySelector('#quick-kind'), {target: {value: ''}});
    expect(await screen.findByText('ingest.quick.problems.kind_missing')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole('button', {name: 'ingest.quick.start'})).toBeDisabled());
});

test('lần trước đã tách cột nào thì lần này tách sẵn cột ấy', async () => {
    api.manage.getMetaVertexList.mockImplementation(() => ok({records: [
        {name: 'khách', id_strategy: 'PRIMARY_KEY', primary_keys: ['mã'], properties: []}, {name: 'nơi', id_strategy: 'PRIMARY_KEY', primary_keys: ['tên'], properties: []},
    ]}));
    api.manage.getMetaEdgeList.mockImplementation(() => ok({records: [{name: 'ở', source_label: 'khách', target_label: 'nơi'}]}));
    const mapping = {vertices: [{label: 'khách', fields: {mã: 'mã'}}], edges: [{label: 'ở', source: ['mã'], target: ['thành phố']}]};
    api.ingest.watchImports.mockImplementation(() => ok({records: [{name: 'khách.csv – 25/12 10:00:00', mapping}]}));
    const {container} = open();
    await pick(container);
    expect(await screen.findByText('vẽ 5 đỉnh')).toBeInTheDocument();
    expect(screen.getByLabelText('ingest.quick.relation_of')).toHaveValue('ở');
});

test('file không đọc được thì hiện lời máy chủ', async () => {
    api.ingest.uploadFile.mockImplementation(() => Promise.resolve({status: 400, message: 'Hãy lưu thành CSV UTF-8'}));
    const {container} = open();
    await pick(container);
    expect(await screen.findByText('Hãy lưu thành CSV UTF-8')).toBeInTheDocument();
});
