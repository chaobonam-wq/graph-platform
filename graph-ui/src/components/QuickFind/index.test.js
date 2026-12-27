import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {MemoryRouter, useLocation} from 'react-router-dom';
import * as api from '../../api';
import i18n from '../../i18n';
import {isText2GqlEnabled} from '../../utils/config/config';
import QuickFind from './index';

jest.mock('../../api', () => ({explore: {search: jest.fn()}, manage: {getMetaVertexList: jest.fn(), getMetaEdgeList: jest.fn()}}));
jest.mock('../../utils/config/config', () => ({isText2GqlEnabled: jest.fn(), isPdEnabled: () => true}));

const an = {id: '1:NG1', label: 'người', properties: {họ_tên: 'Trần Văn Mẫu', tuổi: 30}};
const ok = data => ({status: 200, data});
const Where = () => {
    const {pathname, search, state} = useLocation();
    return <output data-testid='where'>{decodeURIComponent(pathname + search)} {JSON.stringify(state)}</output>;
};
const show = props => render(<MemoryRouter initialEntries={['/gremlin/DEFAULT/g']}><QuickFind {...props} /><Where /></MemoryRouter>);
const type = text => fireEvent.change(screen.getByRole('combobox'), {target: {value: text}});
const press = (key, more) => fireEvent.keyDown(screen.getByRole('combobox'), {key, ...more});
const where = () => screen.getByTestId('where');

beforeEach(async () => {
    localStorage.clear();
    jest.clearAllMocks();
    isText2GqlEnabled.mockReturnValue(true);
    api.manage.getMetaVertexList.mockResolvedValue(ok({records: [{name: 'người', primary_keys: ['mã'], style: {display_fields: ['họ_tên']}}]}));
    api.manage.getMetaEdgeList.mockResolvedValue(ok({records: []}));
    api.explore.search.mockResolvedValue(ok({vertices: [an], next: null, complete: true}));
    await i18n.changeLanguage('vi-VN');
});

test('asks the server nothing until something is typed', () => {
    show();
    fireEvent.focus(screen.getByRole('combobox'));
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
    expect(api.explore.search).not.toHaveBeenCalled();
});

test('typing a name lists matches, choosing one opens it', async () => {
    show();
    type('mẫu');
    const found = await screen.findByRole('option', {name: /Trần Văn Mẫu.*người.*tuổi: 30/});
    fireEvent.click(found);
    expect(where()).toHaveTextContent('/explore?space=DEFAULT&graph=g&text=mẫu&id=1:NG1&type=người');
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
    expect(screen.getByRole('combobox')).toHaveValue('');
});

test('Enter searches for a name but hands a question to the assistant', async () => {
    show();
    type('Trần Văn Mẫu');
    press('Enter');
    expect(where()).toHaveTextContent('/explore?space=DEFAULT&graph=g&text=Trần+Văn+Mẫu null');
    type('Mẫu làm ở đâu?');
    press('Enter');
    expect(where()).toHaveTextContent('/ask?space=DEFAULT&graph=g {"question":"Mẫu làm ở đâu?"}');
});

test('the arrow keys walk through the list and back to the box', async () => {
    show();
    type('mẫu');
    await screen.findByRole('option', {name: /Trần Văn Mẫu/});
    press('ArrowDown');
    const box = screen.getByRole('combobox');
    expect(document.getElementById(box.getAttribute('aria-activedescendant'))).toHaveTextContent('Trần Văn Mẫu');
    press('ArrowUp');
    expect(box).not.toHaveAttribute('aria-activedescendant');
    press('ArrowUp');
    expect(screen.getAllByRole('option').at(-1)).toHaveAttribute('aria-selected', 'true');
    press('Escape');
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
});

test('Enter pressed inside a Vietnamese input method only picks the word', async () => {
    show();
    type('mẫu');
    press('Enter', {isComposing: true});
    expect(where()).toHaveTextContent('/gremlin/DEFAULT/g');
});

test('without the assistant it only searches', async () => {
    isText2GqlEnabled.mockReturnValue(false);
    show({large: true});
    type('Mẫu làm ở đâu?');
    await waitFor(() => expect(screen.getAllByRole('option')).toHaveLength(2));
    expect(screen.queryByRole('button', {name: i18n.t('shell.find.ask_button')})).not.toBeInTheDocument();
    press('Enter');
    expect(where()).toHaveTextContent('/explore?');
});

test('the slash key jumps to the box, except while typing elsewhere', () => {
    render(<MemoryRouter><QuickFind /><textarea aria-label='ghi chú' /></MemoryRouter>);
    fireEvent.keyDown(screen.getByRole('textbox', {name: 'ghi chú'}), {key: '/'});
    expect(screen.getByRole('combobox')).not.toHaveFocus();
    fireEvent.keyDown(document.body, {key: '/', ctrlKey: true});
    expect(screen.getByRole('combobox')).not.toHaveFocus();
    fireEvent.keyDown(document.body, {key: '/'});
    expect(screen.getByRole('combobox')).toHaveFocus();
});
