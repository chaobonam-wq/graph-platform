import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import GraphAnalysisContext from '../../../Context';
import Filter from './index';

beforeAll(() => {
    window.matchMedia = jest.fn(() => ({matches: false, addListener: jest.fn(), removeListener: jest.fn()}));
});

jest.mock('react-i18next', () => ({
    initReactI18next: {type: '3rdParty', init: jest.fn()},
    useTranslation: () => ({t: key => key.split('.').pop()}),
}));
jest.mock('../../../../customHook/graph/useLabels', () => () => ({data: {
    vertices: [{name: 'person', properties: [{name: 'age', data_type: 'LONG'}]}], edges: [{name: 'knows', properties: []}],
}}));

const choose = async (label, option) => {
    fireEvent.mouseDown(screen.getByLabelText(label));
    await userEvent.click(await screen.findByTitle(option));
};

it('turns the form into rules and clears them again', async () => {
    const onChange = jest.fn();
    render(<GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'g'}}><Filter open onChange={onChange} /></GraphAnalysisContext.Provider>);
    await userEvent.click(screen.getByLabelText('logic_or'));
    await choose('field', 'age');
    await choose('rule', 'gte');
    await userEvent.type(screen.getByLabelText('value'), '30');
    await userEvent.click(screen.getByRole('button', {name: 'filter'}));
    await waitFor(() => expect(onChange).toHaveBeenCalledWith({logic: 'or', rules: {
        vertex: [{type: 'vertex', op_type: 'property', property: 'age', data_type: 'LONG', rule: 'gte', value: '30'}], edge: [],
    }}));
    await userEvent.click(screen.getByRole('button', {name: 'clear'}));
    expect(onChange).toHaveBeenLastCalledWith({logic: 'and', rules: {vertex: [], edge: []}});
});
