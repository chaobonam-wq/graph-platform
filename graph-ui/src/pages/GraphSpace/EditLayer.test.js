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

import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {EditLayer} from './EditLayer';
import * as api from '../../api';
import {isAuthEnabled} from '../../utils/config/config';

jest.mock('react-i18next', () => {
    const t = (key, options) => key === 'graphspace.unit.inherited'
        ? `Inherited (${options.value})` : key;
    return {
        initReactI18next: {type: '3rdParty', init: jest.fn()},
        useTranslation: () => ({t}),
    };
});

jest.mock('../../api', () => ({
    auth: {getUserList: jest.fn()},
    manage: {
        addGraphSpace: jest.fn(),
        getGraphSpace: jest.fn(),
        updateGraphSpace: jest.fn(),
    },
}));

jest.mock('../../utils/config/config', () => ({
    isAuthEnabled: jest.fn(),
}));

beforeEach(() => {
    jest.clearAllMocks();
    isAuthEnabled.mockReturnValue(true);
    api.auth.getUserList.mockReturnValue(new Promise(() => {}));
    api.manage.addGraphSpace.mockResolvedValue({status: 200});
    api.manage.updateGraphSpace.mockResolvedValue({status: 200});
    window.matchMedia = jest.fn().mockImplementation(query => ({
        matches: false,
        media: query,
        addListener: jest.fn(),
        removeListener: jest.fn(),
    }));
});

test('uses the shared keyboard-focusable help affordance for every field label', () => {
    render(
        <EditLayer visible detail={{}} onCancel={jest.fn()} refresh={jest.fn()} />
    );

    const nameHelp = screen.getByRole('img', {name: /graphspace\.form\.id_help/});
    expect(nameHelp).toHaveAttribute('tabindex', '0');
    expect(nameHelp).toHaveAttribute('role', 'img');
});

test('reserves enough label width for long localized labels', () => {
    render(
        <EditLayer visible detail={{}} onCancel={jest.fn()} refresh={jest.fn()} />
    );

    const form = document.querySelector('.graphspace-edit-form');
    const labelColumn = form.querySelector('.ant-form-item-label');
    const controlColumn = form.querySelector('.ant-form-item-control');

    expect(labelColumn).toHaveStyle({flex: '0 0 200px'});
    expect(controlColumn).toHaveStyle({flex: '1 1 0'});
});

test('does not expose per-GraphSpace authentication controls', () => {
    render(
        <EditLayer visible detail={{}} onCancel={jest.fn()} refresh={jest.fn()} />
    );

    expect(screen.queryByRole('switch')).not.toBeInTheDocument();
    expect(screen.queryByText('graphspace.form.auth')).not.toBeInTheDocument();
});


test('creates without an alias and never copies the GraphSpace name into nickname', async () => {
    render(
        <EditLayer visible detail={{}} onCancel={jest.fn()} refresh={jest.fn()} />
    );
    fireEvent.change(screen.getByPlaceholderText('graphspace.form.id_placeholder'), {
        target: {value: 'demo_space'},
    });
    fireEvent.click(screen.getByRole('button', {name: 'common.action.create'}));

    await waitFor(() => expect(api.manage.addGraphSpace).toHaveBeenCalled());
    expect(api.manage.addGraphSpace.mock.calls[0][0].nickname).not.toBe('demo_space');
});


test('keeps the path name immutable while allowing display-name edits', async () => {
    api.manage.getGraphSpace.mockResolvedValue({
        status: 200,
        data: {name: 'demo_space', nickname: 'demo_space'},
    });
    render(
        <EditLayer
            visible
            detail={{name: 'demo_space'}}
            onCancel={jest.fn()}
            refresh={jest.fn()}
        />
    );

    const pathName = screen.getByPlaceholderText('graphspace.form.id_placeholder');
    const displayName = screen.getByPlaceholderText('graphspace.form.name_placeholder');
    await waitFor(() => expect(pathName).toHaveValue('demo_space'));
    expect(pathName).toBeDisabled();
    expect(displayName).toBeEnabled();
    expect(displayName).toHaveValue('');
});

test('preserves a real GraphSpace alias while editing', async () => {
    api.manage.getGraphSpace.mockResolvedValue({
        status: 200,
        data: {name: 'demo_space', nickname: 'Demo Space'},
    });
    render(
        <EditLayer
            visible
            detail={{name: 'demo_space'}}
            onCancel={jest.fn()}
            refresh={jest.fn()}
        />
    );
    await waitFor(() => expect(
        screen.getByPlaceholderText('graphspace.form.name_placeholder')
    ).toHaveValue('Demo Space'));
});

