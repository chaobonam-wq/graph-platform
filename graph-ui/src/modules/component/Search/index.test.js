import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import GraphAnalysisContext from '../../Context';
import {readConditions, touching} from './conditions';
import Search from './index';

jest.mock('react-i18next', () => {
    const t = key => key.split('.').pop();
    return {...jest.requireActual('react-i18next'), useTranslation: () => ({t, i18n: {language: 'vi'}})};
});
const EDGES = [
    {name: 'quen', source_label: 'người', target_label: 'người', properties: [{name: 'từ_năm', data_type: 'INT'}, {name: 'quen_qua', data_type: 'TEXT'}]},
    {name: 'ở', source_label: 'người', target_label: 'nơi', properties: []},
    {name: 'gọi', source_label: 'số', target_label: 'số', properties: [{name: 'lúc', data_type: 'DATE'}]},
];
const mockLabels = {data: {vertices: [], edges: EDGES}, failed: false};
jest.mock('../../../customHook/graph/useLabels', () => () => mockLabels);

beforeAll(() => {
    window.matchMedia = jest.fn(() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
});

const choose = async (label, option) => {
    fireEvent.mouseDown(screen.getByLabelText(label));
    await userEvent.click(await screen.findByTitle(option));
};
const show = onChange => render(
    <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'g'}}>
        <Search open vertexLabel='người' vertexId='1:An' onChange={onChange} />
    </GraphAnalysisContext.Provider>
);

it('searches every edge type when none is chosen', async () => {
    const onChange = jest.fn();
    show(onChange);
    await userEvent.click(screen.getByText('OUT'));
    await userEvent.click(screen.getByRole('button', {name: 'filter'}));
    await waitFor(() => expect(onChange).toHaveBeenCalledWith({
        edge_label: undefined, direction: 'OUT', conditions: [], vertex_id: '1:An', vertex_label: 'người',
    }));
});

it('offers only the edge types of this vertex and starts text conditions with "contains"', async () => {
    const onChange = jest.fn();
    show(onChange);
    fireEvent.mouseDown(screen.getByLabelText('edge_label'));
    expect(await screen.findByTitle('ở')).toBeInTheDocument();
    expect(screen.queryByTitle('gọi')).not.toBeInTheDocument();
    await userEvent.click(screen.getByTitle('quen'));
    await userEvent.click(screen.getByRole('button', {name: 'add_property'}));
    await choose('property', 'quen_qua');
    await userEvent.type(screen.getByLabelText('value'), 'dai hoc');
    await userEvent.click(screen.getByRole('button', {name: 'filter'}));
    await waitFor(() => expect(onChange).toHaveBeenCalledWith(expect.objectContaining({
        edge_label: 'quen', conditions: [{key: 'quen_qua', operator: 'search', value: 'dai hoc'}],
    })));
});

it('does not search while a condition is incomplete', async () => {
    const onChange = jest.fn();
    show(onChange);
    await userEvent.click(screen.getByRole('button', {name: 'add_property'}));
    await userEvent.click(screen.getByRole('button', {name: 'filter'}));
    await waitFor(() => expect(document.querySelectorAll('.ant-form-item-explain-error').length).toBeGreaterThan(0));
    expect(onChange).not.toHaveBeenCalled();
});

it('turns a range into two conditions', () => {
    expect(readConditions([{key: 'từ_năm', rule: 'ltelte', value: [2010, 2020]}])).toEqual([
        {key: 'từ_năm', operator: 'gte', value: 2010}, {key: 'từ_năm', operator: 'lte', value: 2020}]);
});

it('follows the direction when listing edge types', () => {
    expect(touching(EDGES, 'nơi', 'IN').map(({name}) => name)).toEqual(['ở']);
    expect(touching(EDGES, 'nơi', 'OUT')).toEqual([]);
});
