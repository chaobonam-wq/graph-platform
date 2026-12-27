/*
 *
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with this
 * work for additional information regarding copyright ownership. The ASF
 * licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations
 * under the License.
 */

import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {ConfigProvider, Modal} from 'antd';
import Schema from './index';
import * as api from '../../api';

let mockGraphspace = 'SPACE';
let mockPdEnabled = true;
let mockWorkbenchContext = {};
let mockAccess = {canManage: true, canWrite: true};
let mockAuthContext = {context: {username: 'alice'}};
const mockTranslate = (key, values) => ({
    'schema_template.title': `${values?.name || 'unknown'} - Schema templates`,
    'schema_template.create': 'Create template',
    'schema_template.search_placeholder': 'Search',
    'schema_template.load_failed': 'Could not load schema templates.',
    'schema_template.retry': 'Retry schema templates',
    'schema_template.graphspace_failed': 'Could not load graph-space details.',
    'schema_template.retry_graphspace': 'Retry graph-space details',
    'schema_template.column.name': 'Name',
    'schema_template.column.created_at': 'Created',
    'schema_template.column.updated_at': 'Updated',
    'schema_template.column.creator': 'Creator',
    'schema_template.column.operation': 'Actions',
    'schema_template.builtin_section.title': 'Example templates',
    'schema_template.builtin_section.description': 'Review an example before saving it.',
    'schema_template.builtin_section.unsaved': 'Not saved',
    'schema_template.builtin_section.use': 'Use example',
    'schema_template.builtin_section.use_named': `Use example ${values?.name}`,
    'schema_template.builtin_section.remove': 'Remove example',
    'schema_template.builtin_section.remove_named': `Remove example ${values?.name}`,
    'schema_template.builtin_section.restore': 'Restore example templates',
    'schema_template.user_section.title': 'Saved user templates',
    'schema_template.user_section.description': 'Templates saved on the Server.',
    'schema_template.builtin.people_network': 'People network',
    'schema_template.builtin.hlm': 'Dream of the Red Chamber',
    'schema_template.builtin.covid19': 'COVID-19 Contact Network',
    'schema_template.builtin.product_catalog': 'Product catalog',
    'schema_template.builtin_description.people_network': 'People relationships.',
    'schema_template.builtin_description.product_catalog': 'Product relationships.',
    'schema_template.row.expand': `Expand ${values?.name}`,
    'schema_template.docs.intro': 'Need help designing a schema?',
    'schema_template.docs.link': 'Read the Schema design documentation',
    'schema_template.action.edit': 'Edit',
    'schema_template.action.edit_named': `Edit ${values?.name}`,
    'schema_template.action.delete': 'Delete',
    'schema_template.action.delete_named': `Delete ${values?.name}`,
    'schema_template.no_matches': 'No matching templates',
    'schema_template.clear_search': 'Clear search',
    'schema_template.empty': 'No templates yet',
    'schema_template.read_only.page_title': `${values?.name} - Schema template library`,
    'schema_template.read_only.title': 'Read-only template library',
    'schema_template.read_only.description': 'Browse templates here without changing them.',
    'schema_template.read_only.apply_to_graph': `Apply templates to ${values?.graph}`,
    'schema_template.read_only.choose_graph': 'Choose a graph to apply a template',
    'graphspace.default_name': 'Default GraphSpace',
}[key] || key);

jest.mock('../../api', () => ({
    manage: {
        getGraphSpace: jest.fn(),
        getSchemaList: jest.fn(),
        addSchema: jest.fn(),
        updateSchema: jest.fn(),
        delSchema: jest.fn(),
    },
}));
jest.mock('./EditLayer', () => ({visible, mode, detail}) => (
    visible ? (
        <div data-testid='schema-edit-layer'>
            {mode}:{detail?.name}:{detail?.schema}
        </div>
    ) : null
));
jest.mock('../../components/CodeEditor', () => props => (
    <div role='region' aria-label={props.ariaLabel} data-readonly={props.readOnly}>
        {props.value}
    </div>
));
jest.mock('../../components/DataPreparationNav', () => () => null);
jest.mock('../../utils/config/config', () => ({
    isPdEnabled: () => mockPdEnabled,
}));
jest.mock('../../utils/navigation/workbenchGraphContext', () => ({
    readWorkbenchGraphContext: () => mockWorkbenchContext,
}));
jest.mock('../../auth/graphspaceAccess', () => ({
    useGraphspaceAccess: () => mockAccess,
}));
jest.mock('../../auth/AuthContext', () => ({
    useAuthContext: () => mockAuthContext,
}));
jest.mock('react-router-dom', () => ({
    useNavigate: () => jest.fn(),
    useParams: () => ({graphspace: mockGraphspace}),
}));
jest.mock('react-i18next', () => ({
    useTranslation: () => ({t: mockTranslate}),
}));

const waitForLoadingToFinish = () => waitFor(() => {
    expect(document.querySelector('.ant-spin-spinning')).not.toBeInTheDocument();
});

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({
        matches: false,
        addListener: jest.fn(),
        removeListener: jest.fn(),
    }));
});

afterEach(() => {
    window.history.replaceState({}, '', '/');
    mockGraphspace = 'SPACE';
    mockPdEnabled = true;
    mockWorkbenchContext = {};
    mockAccess = {canManage: true, canWrite: true};
    mockAuthContext = {context: {username: 'alice'}};
    jest.clearAllMocks();
    window.localStorage.clear();
});


it('keeps a PD read-only account from mutating schema templates', async () => {
    mockAccess = {canManage: false, canWrite: false};
    window.history.replaceState({}, '', '/graphspace/SPACE/schema?create=true');
    api.manage.getGraphSpace.mockResolvedValue({
        status: 200,
        data: {nickname: 'Space'},
    });
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {
            records: [{
                name: 'saved_schema',
                creator: 'alice',
                schema: 'schema.propertyKey("name").asText().create()',
            }],
            total: 1,
        },
    });

    render(<Schema />);

    expect(await screen.findByText('saved_schema')).toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Create template'}))
        .not.toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Edit saved_schema'}))
        .not.toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Delete saved_schema'}))
        .not.toBeInTheDocument();
    expect(screen.queryByRole('button', {name: 'Use example People network'}))
        .not.toBeInTheDocument();
    expect(screen.queryByTestId('schema-edit-layer')).not.toBeInTheDocument();
});

it('links a non-PD read-only library without graph context to the graph overview', async () => {
    mockGraphspace = 'DEFAULT';
    mockPdEnabled = false;
    mockWorkbenchContext = {graphspace: 'STALE_SPACE', graph: 'stale_graph'};
    api.manage.getGraphSpace.mockResolvedValue({status: 200, data: {nickname: 'Default'}});
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [], total: 0},
    });

    render(<Schema />);

    expect(await screen.findByRole('link', {name: 'Choose a graph to apply a template'}))
        .toHaveAttribute('href', '/graphspace/DEFAULT');
    await waitForLoadingToFinish();
});

it('expands a saved template row into a wide read-only Groovy code block', async () => {
    api.manage.getGraphSpace.mockResolvedValue({status: 200, data: {nickname: 'Space'}});
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [{
            name: 'custom_schema',
            schema: 'schema.propertyKey("name").asText().create()',
        }], total: 1},
    });

    render(<Schema />);
    const rowName = await screen.findByText('custom_schema');
    await waitForLoadingToFinish();
    expect(screen.queryByRole('button', {name: 'View'})).not.toBeInTheDocument();
    expect(screen.getByRole('button', {name: 'Edit custom_schema'})).toBeInTheDocument();
    expect(screen.getByRole('button', {name: 'Delete custom_schema'})).toBeInTheDocument();

    fireEvent.click(rowName);
    const code = screen.getByRole('region', {name: 'Expand custom_schema'});
    expect(code).toHaveAttribute('data-readonly', 'true');
    expect(code).toHaveTextContent('schema.propertyKey');
});


it('opens create mode when reached from the new-graph shortcut', async () => {
    window.history.replaceState({}, '', '/graphspace/SPACE/schema?create=true');
    api.manage.getGraphSpace.mockResolvedValue({status: 200, data: {nickname: 'Space'}});
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [], total: 0},
    });

    render(<Schema />);

    expect(await screen.findByTestId('schema-edit-layer')).toHaveTextContent('create');
    await waitForLoadingToFinish();
});

it('uses the GraphSpace name when its alias is empty', async () => {
    api.manage.getGraphSpace.mockResolvedValue({
        status: 200,
        data: {name: 'SPACE', nickname: ''},
    });
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [], total: 0},
    });

    render(<Schema />);

    expect(await screen.findByText('SPACE - Schema templates')).toBeInTheDocument();
    await waitForLoadingToFinish();
});

it('localizes the default GraphSpace instead of exposing its stored nickname', async () => {
    mockGraphspace = 'DEFAULT';
    api.manage.getGraphSpace.mockResolvedValue({
        status: 200,
        data: {name: 'DEFAULT', nickname: 'Không gian mặc định'},
    });
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [], total: 0},
    });

    render(<Schema />);

    expect(await screen.findByText('Default GraphSpace - Schema templates'))
        .toBeInTheDocument();
    expect(screen.queryByText('默认图空间 - Schema templates'))
        .not.toBeInTheDocument();
    await waitForLoadingToFinish();
});

it('does not present a failed schema-template request as an empty list', async () => {
    api.manage.getGraphSpace.mockResolvedValue({status: 200, data: {nickname: 'Space'}});
    api.manage.getSchemaList
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce({status: 200, data: {records: [], total: 0}});

    render(<Schema />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
        'Could not load schema templates.'
    );
    await waitForLoadingToFinish();
    fireEvent.click(screen.getByRole('button', {name: 'Retry schema templates'}));

    await waitFor(() => expect(api.manage.getSchemaList).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    await waitForLoadingToFinish();
});

it('distinguishes search no-results and clears the search', async () => {
    api.manage.getGraphSpace.mockResolvedValue({status: 200, data: {nickname: 'Space'}});
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [], total: 0},
    });
    render(<Schema />);
    await screen.findByText('No templates yet');

    fireEvent.change(screen.getByPlaceholderText('Search'), {
        target: {value: 'missing'},
    });
    fireEvent.keyDown(screen.getByPlaceholderText('Search'), {
        key: 'Enter', code: 'Enter', charCode: 13,
    });

    expect(await screen.findByText('No matching templates')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'Clear search'}));
    expect(await screen.findByText('No templates yet')).toBeInTheDocument();
    expect(screen.getByPlaceholderText('Search')).toHaveValue('');
    await waitForLoadingToFinish();
});

const seedTemplates = (size = 51) => {
    const records = Array.from({length: size}, (_, index) => ({
        name: `template-${String(index + 1).padStart(2, '0')}`,
        schema: 'schema.propertyKey("name").asText().create()',
    }));
    api.manage.getGraphSpace.mockResolvedValue({status: 200, data: {nickname: 'Space'}});
    api.manage.getSchemaList.mockImplementation(async (_space, {page_no, page_size = 10}) => {
        const offset = (page_no - 1) * page_size;
        return {status: 200, data: {
            records: records.slice(offset, offset + page_size),
            total: records.length,
        }};
    });
    api.manage.delSchema.mockImplementation(async (_space, name) => {
        const index = records.findIndex(record => record.name === name);
        if (index === -1) {
            return {status: 404};
        }
        records.splice(index, 1);
        return {status: 200};
    });
    return records;
};

const displayedTemplates = () => within(document.querySelector('.ant-table-tbody'))
    .getAllByText(/^template-\d+$/).map(cell => cell.textContent);

// This flow reads all 51 templates across three pages.
it('refetches the same page after a size change and displays every template exactly once', async () => {
    const templates = seedTemplates();
    await act(async () => {
        render(
            <ConfigProvider theme={{hashed: false, token: {motion: false}}} virtual={false}>
                <Schema />
            </ConfigProvider>
        );
    });
    expect(displayedTemplates()).toEqual(templates.slice(0, 10).map(template => template.name));

    await act(async () => {
        fireEvent.mouseDown(screen.getByLabelText('Page Size'));
    });
    await act(async () => {
        fireEvent.click(screen.getByText('20 / page', {selector: '.ant-select-item-option-content'}));
    });
    expect(api.manage.getSchemaList).toHaveBeenLastCalledWith(
        'SPACE', {query: '', page_no: 1, page_size: 20}, expect.any(Object)
    );
    const names = displayedTemplates();
    for (const page of [2, 3]) {
        await act(async () => {
            fireEvent.click(screen.getByTitle(String(page)));
        });
        expect(api.manage.getSchemaList).toHaveBeenLastCalledWith(
            'SPACE', {query: '', page_no: page, page_size: 20}, expect.any(Object)
        );
        names.push(...displayedTemplates());
    }
    expect(names).toEqual(templates.map(template => template.name));
});

it('reloads the previous page when deletion empties the final page', async () => {
    const templates = seedTemplates(11);
    const firstPage = templates.slice(0, 10).map(template => template.name);
    await act(async () => {
        render(<Schema />);
    });
    expect(displayedTemplates()).toEqual(firstPage);

    await act(async () => {
        fireEvent.click(screen.getByTitle('2'));
    });
    expect(displayedTemplates()).toEqual(['template-11']);

    // Exercise the confirmation callback without waiting for the static dialog portal to animate.
    const confirm = jest.spyOn(Modal, 'confirm').mockImplementation(() => {});
    try {
        fireEvent.click(screen.getByLabelText('Delete template-11'));
        expect(confirm).toHaveBeenCalledTimes(1);
        const [{onOk}] = confirm.mock.calls[0];
        await act(async () => {
            await onOk();
        });
    }
    finally {
        confirm.mockRestore();
    }

    expect(api.manage.delSchema).toHaveBeenCalledWith(
        'SPACE', 'template-11', expect.any(Object)
    );
    expect(api.manage.getSchemaList.mock.calls.slice(-2).map(([, params]) =>
        [params.page_no, params.page_size])).toEqual([[2, 10], [1, 10]]);
    expect(displayedTemplates()).toEqual(firstPage);
});

it('ignores graph-space detail returned after the route has changed', async () => {
    let resolveA;
    let resolveB;
    api.manage.getGraphSpace.mockImplementation(graphspace => new Promise(resolve => {
        if (graphspace === 'SPACE_A') {
            resolveA = resolve;
        }
        else {
            resolveB = resolve;
        }
    }));
    api.manage.getSchemaList.mockResolvedValue({
        status: 200,
        data: {records: [], total: 0},
    });
    mockGraphspace = 'SPACE_A';
    const {rerender} = render(<Schema />);

    mockGraphspace = 'SPACE_B';
    rerender(<Schema />);
    await act(async () => {
        resolveB({status: 200, data: {nickname: 'Space B'}});
        await Promise.resolve();
    });
    expect(screen.getByText('Space B - Schema templates')).toBeInTheDocument();

    await act(async () => {
        resolveA({status: 200, data: {nickname: 'Space A'}});
        await Promise.resolve();
    });
    expect(screen.queryByText('Space A - Schema templates')).not.toBeInTheDocument();
    expect(screen.getByText('Space B - Schema templates')).toBeInTheDocument();
    await waitForLoadingToFinish();
});

it('hides graph-space A identity and rows while graph-space B is pending', async () => {
    let resolveGraphspaceB;
    let resolveListB;
    api.manage.getGraphSpace.mockImplementation(graphspace => {
        return graphspace === 'SPACE_A'
            ? Promise.resolve({status: 200, data: {nickname: 'Space A'}})
            : new Promise(resolve => {
                resolveGraphspaceB = resolve;
            });
    });
    api.manage.getSchemaList.mockImplementation(graphspace => {
        return graphspace === 'SPACE_A' ? Promise.resolve({
            status: 200,
            data: {records: [{name: 'Schema A', key: 'Schema A'}], total: 1},
        })
            : new Promise(resolve => {
                resolveListB = resolve;
            });
    });
    mockGraphspace = 'SPACE_A';
    const {rerender} = render(<Schema />);
    expect(await screen.findByText('Schema A')).toBeInTheDocument();
    expect(screen.getByText('Space A - Schema templates')).toBeInTheDocument();

    mockGraphspace = 'SPACE_B';
    rerender(<Schema />);
    expect(screen.queryByText('Schema A')).not.toBeInTheDocument();
    expect(screen.queryByText('Space A - Schema templates')).not.toBeInTheDocument();
    expect(screen.getByText('SPACE_B - Schema templates')).toBeInTheDocument();

    await act(async () => {
        resolveGraphspaceB({status: 200, data: {nickname: 'Space B'}});
        resolveListB({status: 200, data: {records: [], total: 0}});
        await Promise.resolve();
    });
    await waitForLoadingToFinish();
});

