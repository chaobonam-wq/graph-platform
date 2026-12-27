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
import userEvent from '@testing-library/user-event';
import {message} from 'antd';
import {EditLayer, validateGraphFields, ViewLayer} from './EditLayer';
import * as api from '../../../api';

jest.mock('react-i18next', () => ({
    initReactI18next: {type: '3rdParty', init: jest.fn()},
    useTranslation: () => ({t: key => key}),
}));

jest.mock('../../../api', () => ({
    manage: {
        getGraphSchema: jest.fn(),
        exportSchema: jest.fn(),
        getSchemaList: jest.fn(),
        getSchema: jest.fn(),
        addSchema: jest.fn(),
        addGraphSchema: jest.fn(),
        addGraph: jest.fn(),
        loadSampleGraph: jest.fn(),
        getGraph: jest.fn(),
        updateGraph: jest.fn(),
    },
}));

beforeEach(() => {
    jest.clearAllMocks();
    Object.values(api.manage).forEach(mock => mock.mockReset());
    jest.spyOn(message, 'success');
    jest.spyOn(message, 'error');
    sessionStorage.setItem('hubble_config_', JSON.stringify({pd_enabled: true}));
    URL.createObjectURL = jest.fn(() => 'blob:schema');
    URL.revokeObjectURL = jest.fn();
    window.matchMedia = jest.fn().mockImplementation(query => ({
        matches: false,
        media: query,
        addListener: jest.fn(),
        removeListener: jest.fn(),
        addEventListener: jest.fn(),
        removeEventListener: jest.fn(),
    }));
});

afterEach(() => {
    act(() => message.destroy());
    jest.restoreAllMocks();
});


const clickCurrentOption = async (combobox, label) => {
    const list = document.getElementById(combobox.getAttribute('aria-controls'));
    expect(list).toBeInTheDocument();
    const popup = list.closest('.ant-select-dropdown');
    expect(popup).toBeInTheDocument();
    await userEvent.click(await within(popup).findByText(label, {
        selector: '.ant-select-item-option-content',
    }));
};

const expectCreateComplete = async (dialog, onCancel, refresh) => {
    await waitFor(() => {
        expect(onCancel).toHaveBeenCalledTimes(1);
        expect(refresh).toHaveBeenCalledTimes(1);
        expect(within(dialog).getByRole('button', {name: /^common\.action\.(create|save)$/})).not.toHaveClass('ant-btn-loading');
    });
};


test('shows schema and downloads the exported Groovy document', async () => {
    api.manage.getGraphSchema.mockResolvedValue({
        status: 200,
        data: {schema: 'graph.schema().propertyKey("name")'},
    });
    api.manage.exportSchema.mockResolvedValue('schema export');
    const click = jest.spyOn(HTMLAnchorElement.prototype, 'click')
        .mockImplementation(() => {});

    render(
        <ViewLayer
            visible
            onCancel={jest.fn()}
            graphspace='DEFAULT'
            graph='hugegraph'
        />
    );

    expect(await screen.findByText('graph.schema().propertyKey("name")'))
        .toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'graph.schema_view.export'}));

    await waitFor(() => expect(api.manage.exportSchema)
        .toHaveBeenCalledWith('DEFAULT', 'hugegraph'));
    await waitFor(() => expect(screen.getByRole('button', {
        name: 'graph.schema_view.export',
    })).not.toHaveClass('ant-btn-loading'));
    expect(URL.createObjectURL).toHaveBeenCalled();
    expect(click).toHaveBeenCalled();
    click.mockRestore();
});

test('keeps schema load failure visible and retries the current graph', async () => {
    api.manage.getGraphSchema
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce({status: 200, data: {schema: 'recovered'}});

    render(
        <ViewLayer
            visible
            onCancel={jest.fn()}
            graphspace='DEFAULT'
            graph='hugegraph'
        />
    );

    expect(await screen.findByText('graph.schema_view.load_failed')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'graph.schema_view.retry'}));
    expect(await screen.findByText('recovered')).toBeInTheDocument();
    expect(api.manage.getGraphSchema).toHaveBeenCalledTimes(2);
});

test('explains template list failure and retries without a silent empty select', async () => {
    api.manage.getSchemaList
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce({status: 200, data: {records: []}});

    render(
        <EditLayer
            visible
            onCancel={jest.fn()}
            refresh={jest.fn()}
            graphspace='DEFAULT'
        />
    );

    expect(await screen.findByText('graph.form.schema_load_failed')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', {name: 'graph.form.schema_retry'}));
    await waitFor(() => expect(api.manage.getSchemaList).toHaveBeenCalledTimes(2));
    expect(screen.queryByText('graph.form.schema_load_failed')).not.toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole('combobox')).toBeEnabled());
});

test('reports unexpected validation rejection at the Modal event boundary', async () => {
    api.manage.getSchemaList.mockResolvedValue({status: 200, data: {records: []}});
    const validateForm = jest.fn().mockRejectedValue(new Error('validation failed'));
    const unhandledRejection = jest.fn(event => event.preventDefault());
    const messageError = jest.spyOn(message, 'error').mockImplementation(() => undefined);
    window.addEventListener('unhandledrejection', unhandledRejection);
    render(
        <EditLayer
            visible
            onCancel={jest.fn()}
            refresh={jest.fn()}
            graphspace='DEFAULT'
            validateForm={validateForm}
        />
    );

    await waitFor(() => expect(screen.getByRole('combobox')).toBeEnabled());
    await userEvent.click(screen.getByRole('button', {name: /^common\.action\.(create|save)$/}));

    await waitFor(() => expect(messageError).toHaveBeenCalledWith(
        'common.msg.operation_failed'
    ));
    expect(api.manage.addGraph).not.toHaveBeenCalled();
    expect(api.manage.updateGraph).not.toHaveBeenCalled();
    expect(unhandledRejection).not.toHaveBeenCalled();
    window.removeEventListener('unhandledrejection', unhandledRejection);
    messageError.mockRestore();
});

test('recognizes only Ant Design field-validation rejection as a form error', async () => {
    const form = {
        validateFields: jest.fn().mockRejectedValue({
            errorFields: [{name: ['graph'], errors: ['Required']}],
        }),
    };

    await expect(validateGraphFields(form)).resolves.toBeNull();
});

test('submits a valid create after field validation passes', async () => {
    api.manage.getSchemaList.mockResolvedValue({status: 200, data: {records: []}});
    api.manage.addGraph.mockResolvedValue({status: 200});
    const onCancel = jest.fn();
    const refresh = jest.fn();
    render(
        <EditLayer
            visible
            onCancel={onCancel}
            refresh={refresh}
            graphspace='DEFAULT'
        />
    );
    const dialog = await screen.findByRole('dialog');
    const current = within(dialog);

    await waitFor(() => expect(current.getByRole('combobox')).toBeEnabled());
    await userEvent.type(
        current.getByPlaceholderText('graph.form.name_placeholder'),
        'valid_graph'
    );
    await userEvent.click(current.getByRole('button', {name: /^common\.action\.(create|save)$/}));

    await waitFor(() => expect(api.manage.addGraph).toHaveBeenCalledWith(
        'DEFAULT',
        expect.objectContaining({
            graph: 'valid_graph',
            auth: false,
            graphspace: 'DEFAULT',
        })
    ));
    await expectCreateComplete(dialog, onCancel, refresh);
});

test('submits a valid alias update after field validation passes', async () => {
    api.manage.getGraph.mockResolvedValue({
        status: 200,
        data: {name: 'movie_graph', nickname: 'Movies'},
    });
    api.manage.updateGraph.mockResolvedValue({status: 200});
    const onCancel = jest.fn();
    const refresh = jest.fn();
    render(
        <EditLayer
            visible
            onCancel={onCancel}
            refresh={refresh}
            graphspace='DEFAULT'
            graph='movie_graph'
        />
    );

    const alias = screen.getByPlaceholderText('graph.form.nickname_placeholder');
    await waitFor(() => expect(alias).toHaveValue('Movies'));
    await userEvent.clear(alias);
    await userEvent.type(alias, 'Movie_Catalog');
    await userEvent.click(screen.getByRole('button', {name: /^common\.action\.(create|save)$/}));

    await waitFor(() => expect(api.manage.updateGraph).toHaveBeenCalledWith(
        'DEFAULT',
        'movie_graph',
        {nickname: 'Movie_Catalog'},
        {suppressBusinessErrorToast: true}
    ));
    await waitFor(() => expect(onCancel).toHaveBeenCalled());
    expect(refresh).toHaveBeenCalled();
});

test('recovers from an update request rejection and allows retry', async () => {
    api.manage.getGraph.mockResolvedValue({
        status: 200,
        data: {name: 'movie_graph', nickname: 'Movies'},
    });
    api.manage.updateGraph
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce({status: 200});
    const onCancel = jest.fn();
    const refresh = jest.fn();
    const unhandledRejection = jest.fn(event => event.preventDefault());
    const messageError = jest.spyOn(message, 'error').mockImplementation(() => undefined);
    window.addEventListener('unhandledrejection', unhandledRejection);
    render(
        <EditLayer
            visible
            onCancel={onCancel}
            refresh={refresh}
            graphspace='DEFAULT'
            graph='movie_graph'
        />
    );

    const alias = screen.getByPlaceholderText('graph.form.nickname_placeholder');
    await waitFor(() => expect(alias).toHaveValue('Movies'));
    await userEvent.clear(alias);
    await userEvent.type(alias, 'Movie_Catalog');
    const confirm = screen.getByRole('button', {name: /^common\.action\.(create|save)$/});
    await userEvent.click(confirm);

    await waitFor(() => expect(messageError).toHaveBeenCalledWith(
        'common.msg.operation_failed'
    ));
    expect(confirm).not.toHaveClass('ant-btn-loading');
    expect(onCancel).not.toHaveBeenCalled();
    expect(refresh).not.toHaveBeenCalled();
    expect(unhandledRejection).not.toHaveBeenCalled();

    await userEvent.click(confirm);

    await waitFor(() => expect(api.manage.updateGraph).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(onCancel).toHaveBeenCalled());
    expect(refresh).toHaveBeenCalled();
    window.removeEventListener('unhandledrejection', unhandledRejection);
    messageError.mockRestore();
});

test('names the graph after its display name until the user types a technical name, then opens it', async () => {
    api.manage.getSchemaList.mockResolvedValue({status: 200, data: {records: []}});
    api.manage.addGraph.mockResolvedValue({status: 200});
    const onCreated = jest.fn();
    render(<EditLayer visible onCancel={jest.fn()} refresh={jest.fn()} onCreated={onCreated} graphspace='DEFAULT' />);
    const current = within(await screen.findByRole('dialog'));
    await waitFor(() => expect(current.getByRole('combobox')).toBeEnabled());
    const shown = current.getByPlaceholderText('graph.form.nickname_placeholder');
    const technical = current.getByPlaceholderText('graph.form.name_placeholder');
    fireEvent.change(shown, {target: {value: 'Khách hàng'}});
    expect(technical).toHaveValue('khach_hang');
    fireEvent.change(technical, {target: {value: 'crm'}});
    fireEvent.change(shown, {target: {value: 'Khách hàng mới'}});
    expect(technical).toHaveValue('crm');
    fireEvent.click(current.getByRole('button', {name: 'common.action.create'}));
    await waitFor(() => expect(onCreated).toHaveBeenCalledWith('crm'));
    expect(api.manage.addGraph).toHaveBeenCalledWith('DEFAULT', expect.objectContaining({graph: 'crm', nickname: 'Khách hàng mới'}));
});

test('creates without an alias and never copies the graph name into nickname', async () => {
    api.manage.getSchemaList.mockResolvedValue({status: 200, data: {records: []}});
    api.manage.addGraph.mockResolvedValue({status: 200});
    const onCancel = jest.fn();
    const refresh = jest.fn();
    render(
        <EditLayer visible onCancel={onCancel} refresh={refresh} graphspace='DEFAULT' />
    );
    const dialog = await screen.findByRole('dialog');
    const current = within(dialog);
    await waitFor(() => expect(current.getByRole('combobox')).toBeEnabled());
    await userEvent.type(current.getByPlaceholderText('graph.form.name_placeholder'), 'movies');
    fireEvent.click(current.getByRole('button', {name: /^common\.action\.(create|save)$/}));

    await waitFor(() => {
        expect(api.manage.addGraph).toHaveBeenCalledTimes(1);
        expect(api.manage.addGraph).toHaveBeenCalledWith(
            'DEFAULT', expect.objectContaining({graph: 'movies'})
        );
    });
    expect(api.manage.addGraph.mock.calls[0][1].nickname).not.toBe('movies');
    await expectCreateComplete(dialog, onCancel, refresh);
});

test('keeps an existing graph path name immutable', async () => {
    api.manage.getGraph.mockResolvedValue({
        status: 200,
        data: {name: 'movie_graph', nickname: 'movie_graph'},
    });
    render(
        <EditLayer
            visible
            onCancel={jest.fn()}
            refresh={jest.fn()}
            graphspace='DEFAULT'
            graph='movie_graph'
        />
    );

    const pathName = screen.getByPlaceholderText('graph.form.name_placeholder');
    await waitFor(() => expect(pathName).toHaveValue('movie_graph'));
    expect(pathName).toBeDisabled();
    const alias = screen.getByPlaceholderText('graph.form.nickname_placeholder');
    expect(alias).toBeEnabled();
    expect(alias).toHaveValue('');
});

test('preserves a real graph alias while editing', async () => {
    api.manage.getGraph.mockResolvedValue({
        status: 200,
        data: {name: 'movie_graph', nickname: 'Movies'},
    });
    render(
        <EditLayer
            visible
            onCancel={jest.fn()}
            refresh={jest.fn()}
            graphspace='DEFAULT'
            graph='movie_graph'
        />
    );
    await waitFor(() => expect(
        screen.getByPlaceholderText('graph.form.nickname_placeholder')
    ).toHaveValue('Movies'));
});

test.each(['hlm', 'covid19', 'people_network'])(
    'keeps the customized saved %s template selectable without builtin verification', async name => {
        api.manage.getSchemaList.mockResolvedValue({status: 200,
            data: {records: [{name, schema: 'customized user schema'}]}});
        api.manage.addGraph.mockResolvedValue({status: 200});
        render(<EditLayer visible onCancel={jest.fn()} refresh={jest.fn()} graphspace='DEFAULT' />);
        const dialog = await screen.findByRole('dialog');
        const current = within(dialog);
        const schema = current.getByRole('combobox', {name: 'graph.form.schema'});
        await waitFor(() => expect(schema).toBeEnabled());
        await userEvent.type(current.getByPlaceholderText('graph.form.name_placeholder'), 'custom_graph');
        await userEvent.click(schema);
        expect(screen.queryByText(`schema_template.builtin.${name}`)).not.toBeInTheDocument();
        await clickCurrentOption(schema, name);
        await userEvent.click(current.getByRole('button', {name: /^common\.action\.(create|save)$/}));
        await waitFor(() => expect(api.manage.addGraph).toHaveBeenCalledWith('DEFAULT',
            expect.objectContaining({schema: name})));
        expect(api.manage.addSchema).not.toHaveBeenCalled();
        expect(api.manage.getSchema).not.toHaveBeenCalled();
    }
);

test('does not leak an old graph export failure into the next graph', async () => {
    let rejectOld;
    api.manage.getGraphSchema.mockResolvedValue({
        status: 200, data: {schema: 'schema'},
    });
    api.manage.exportSchema.mockImplementationOnce(() => new Promise((resolve, reject) => {
        rejectOld = reject;
    }));
    const {rerender} = render(
        <ViewLayer visible onCancel={jest.fn()} graphspace='DEFAULT' graph='graph-a' />
    );
    try {
        await screen.findByText('schema');
        fireEvent.click(screen.getByRole('button', {name: 'graph.schema_view.export'}));

        rerender(
            <ViewLayer visible onCancel={jest.fn()} graphspace='DEFAULT' graph='graph-b' />
        );
        await waitFor(() => expect(screen.getByRole('button', {
            name: 'graph.schema_view.export',
        })).toBeEnabled());
        rejectOld(new Error('old offline'));
        await waitFor(() => expect(api.manage.getGraphSchema).toHaveBeenCalledTimes(2));
        expect(screen.queryByText('graph.schema_view.export_failed')).not.toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'graph.schema_view.export'}))
            .not.toHaveClass('ant-btn-loading');
    }
    finally {
        if (rejectOld) {
            await act(async () => rejectOld(new Error('old offline')));
        }
    }
});


