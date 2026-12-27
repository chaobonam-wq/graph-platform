import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import * as api from '../../../api';
import Datasources from './Datasources';

jest.mock('react-i18next', () => {
    const t = (key, values) => `${key.split('.').pop()}${values?.count === undefined ? '' : ` ${values.count}`}`;
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'vi'}})};
});
jest.mock('../../../api', () => ({ingest: {getDatasources: jest.fn(), deleteDatasource: jest.fn()}}));
jest.mock('../../../components/SpaceSelect', () => () => null);
jest.mock('../../../components/DataPreparationNav', () => () => null);

const source = (id, more) => ({id, name: `nguồn ${id}`, type: 'FILE', config: {file_name: `${id}.csv`}, used_by: 0, editable: true, ...more});

beforeAll(() => {
    window.matchMedia = jest.fn(() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
});
beforeEach(() => {
    api.ingest.getDatasources.mockResolvedValue({status: 200, data: {records: [source(3), source(2), source(1), source(4, {editable: false})], total: 40}});
    api.ingest.deleteDatasource.mockReset();
});

const chooseAll = async () => {
    render(<MemoryRouter initialEntries={['/source?space=S']}><Datasources /></MemoryRouter>);
    await screen.findByText('nguồn 1', {}, {timeout: 10000});
    fireEvent.click(screen.getAllByRole('checkbox')[0]);
    const bar = screen.getByRole('status').closest('fieldset');
    await userEvent.click(within(bar).getByRole('button', {name: 'delete'}));
    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveTextContent('delete_chosen 3');
    await userEvent.click(within(dialog).getByRole('button', {name: 'delete'}));
};

it('xóa một lượt mọi nguồn đã chọn, bỏ qua nguồn không được sửa', async () => {
    api.ingest.deleteDatasource.mockResolvedValue({status: 200});
    await chooseAll();
    await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
    expect(api.ingest.deleteDatasource.mock.calls).toEqual([['S', 1, true], ['S', 2, true], ['S', 3, true]]);
});

it('nguồn nào không xóa được thì nói lý do và vẫn được chọn, các nguồn khác vẫn xóa', async () => {
    api.ingest.deleteDatasource.mockImplementation((space, id) => (id === 2
        ? Promise.resolve({status: 409, message: 'Nguồn \'nguồn 2\' đang được dùng'}) : Promise.resolve({status: 200})));
    await chooseAll();
    expect(await screen.findByText('Nguồn \'nguồn 2\' đang được dùng')).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('count 1');
    expect(api.ingest.deleteDatasource).toHaveBeenCalledTimes(3);
});
