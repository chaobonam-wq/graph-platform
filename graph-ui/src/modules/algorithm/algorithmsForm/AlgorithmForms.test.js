import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import i18n from '../../../i18n';
import GraphAnalysisContext from '../../Context';
import AlgorithmForms from './AlgorithmForms';
import {OLTP_GROUPS} from './algorithms';

const schema = {edge: [{name: 'quen'}], vertex: [{name: 'người'}], property: [{name: 'tuổi', data_type: 'INT'}, {name: 'tên', data_type: 'TEXT'}]};
const only = (...names) => [{key: 'paths', items: OLTP_GROUPS.flatMap(({items}) => items).filter(({name}) => names.includes(name))}];
const view = (groups, props) => (
    <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'g'}}>
        <AlgorithmForms engine='oltp' groups={groups} search='' schema={schema} onRun={jest.fn()} {...props} />
    </GraphAnalysisContext.Provider>
);

beforeAll(() => {
    window.matchMedia = () => ({matches: false, addListener: jest.fn(), removeListener: jest.fn(), addEventListener: jest.fn(), removeEventListener: jest.fn()});
    return i18n.changeLanguage('vi-VN');
});
beforeEach(() => window.localStorage.clear());

test('finds algorithms without accents and says when nothing matches', () => {
    const {rerender} = render(view(only('shortestPath', 'rings'), {search: 'duong ngan'}));
    expect(screen.getByText(/Shortest path/)).toBeVisible();
    expect(screen.queryByText(/Rings/)).not.toBeInTheDocument();
    rerender(view(only('shortestPath', 'rings'), {search: 'zzz'}));
    expect(screen.getByText('Không có thuật toán nào khớp')).toBeVisible();
});

test('opens the form instead of running while a required field is empty, then runs with what was typed', async () => {
    const onRun = jest.fn().mockResolvedValue();
    render(view(only('shortestPath'), {onRun}));
    const start = screen.getByRole('button', {name: 'Chạy Đường ngắn nhất (Shortest path)'});
    await userEvent.click(start);
    expect(await screen.findAllByText('Chưa nhập ô này')).toHaveLength(2);
    expect(screen.getByRole('button', {expanded: true, name: /Shortest path/})).toBeInTheDocument();
    expect(onRun).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText('Đỉnh bắt đầu'), {target: {value: '1:An'}});
    fireEvent.change(screen.getByLabelText('Đỉnh kết thúc'), {target: {value: '1:Chi'}});
    await userEvent.click(start);
    await waitFor(() => expect(onRun).toHaveBeenCalledWith(expect.objectContaining({name: 'shortestPath'}),
        {source: '1:An', target: '1:Chi', max_depth: 10, direction: 'both'}));
});

test('adds and removes steps, each with its own fields', async () => {
    const onRun = jest.fn().mockResolvedValue();
    const {container} = render(view(only('customizedpaths'), {onRun}));
    await userEvent.click(screen.getByRole('button', {expanded: false, name: /Customized paths/}));
    expect(screen.getByText('Bước 1')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', {name: /Thêm bước/}));
    const second = screen.getByText('Bước 2').closest('div').parentElement;
    fireEvent.change(within(second).getByLabelText('Trọng số khi cạnh không có'), {target: {value: '3'}});
    const drop = within(screen.getByText('Bước 1').parentElement).getByRole('button', {name: 'Bỏ'});
    expect(drop).toBeEnabled();
    await userEvent.click(drop);
    expect(screen.queryByText('Bước 2')).not.toBeInTheDocument();
    expect(within(screen.getByText('Bước 1').parentElement).getByRole('button', {name: 'Bỏ'})).toBeDisabled();
    fireEvent.keyDown(container.querySelector('form'), {key: 'Enter', ctrlKey: true});
    await waitFor(() => expect(onRun).toHaveBeenCalled());
    expect(onRun.mock.lastCall[1]).toEqual({steps: [{direction: 'both', default_weight: 3}], sort_by: 'none', limit: 100});
});

test('gives every field its own label, even when forms share parameter names', async () => {
    render(view(only('shortestPath', 'paths', 'rings')));
    const fields = screen.getAllByLabelText('Đỉnh bắt đầu');
    expect(new Set(fields.map(field => field.id)).size).toBe(3);
});

test('remembers what was typed for each graph', async () => {
    const first = render(view(only('rays')));
    fireEvent.change(screen.getByLabelText('Đỉnh bắt đầu'), {target: {value: '1:An'}});
    first.unmount();
    render(view(only('rays')));
    await waitFor(() => expect(screen.getByLabelText('Đỉnh bắt đầu')).toHaveValue('1:An'));
});
