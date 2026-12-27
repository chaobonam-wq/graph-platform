/*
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
import {Input} from 'antd';
import GraphAnalysisContext from '../../../Context';
import {
    AlgorithmPersistenceContext,
    algorithmFormStorageKey,
    clearPersistedAlgorithmForms,
    clearPersistedAlgorithmFormsForUser,
} from '../algorithmFormPersistence';
import PersistentForm from './index';

const Form = props => <PersistentForm form={PersistentForm.useForm()[0]} {...props} />;
Form.Item = PersistentForm.Item;

const formTree = (graph = 'hugegraph', algorithm = 'K-out') => (
    <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph}}>
        <AlgorithmPersistenceContext.Provider value={algorithm}>
            <Form>
                <Form.Item name='source'>
                    <Input aria-label='source' />
                </Form.Item>
            </Form>
        </AlgorithmPersistenceContext.Provider>
    </GraphAnalysisContext.Provider>
);

const renderForm = (graph = 'hugegraph', algorithm = 'K-out') => render(
    formTree(graph, algorithm)
);
beforeEach(() => {
    window.localStorage.clear();
    window.localStorage.setItem('user', 'alice');
});

beforeAll(() => {
    window.matchMedia = window.matchMedia || (() => ({
        matches: false,
        addListener: jest.fn(),
        removeListener: jest.fn(),
    }));
});

test('persists and restores parameters per graph and algorithm', async () => {
    const first = renderForm();
    const source = screen.getByLabelText('source');

    fireEvent.change(source, {target: {value: '1:alice'}});
    expect(JSON.parse(window.localStorage.getItem(
        algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out')
    ))).toEqual({source: '1:alice'});
    first.unmount();

    renderForm();
    await waitFor(() => expect(screen.getByLabelText('source')).toHaveValue('1:alice'));
});

test('submits with Cmd/Ctrl+Enter', async () => {
    const onFinish = jest.fn();
    const {container} = render(
        <Form onFinish={onFinish}>
            <Form.Item name='source' initialValue='1:marko'>
                <Input />
            </Form.Item>
        </Form>
    );
    const form = container.querySelector('form');

    fireEvent.keyDown(form, {key: 'Enter', metaKey: true});
    await waitFor(() => expect(onFinish).toHaveBeenCalledTimes(1));

    fireEvent.keyDown(form, {key: 'Enter', ctrlKey: true});
    await waitFor(() => expect(onFinish).toHaveBeenCalledTimes(2));
});

test.each([
    ['plain Enter', {key: 'Enter'}],
    ['Alt modifier', {key: 'Enter', metaKey: true, altKey: true}],
    ['Shift modifier', {key: 'Enter', metaKey: true, shiftKey: true}],
    ['composition', {key: 'Enter', metaKey: true, isComposing: true}],
    ['repeat', {key: 'Enter', metaKey: true, repeat: true}],
])('ignores shortcut during %s', async (name, event) => {
    const onFinish = jest.fn();
    const {container} = render(<Form onFinish={onFinish} />);

    fireEvent.keyDown(container.querySelector('form'), event);

    await Promise.resolve();
    expect(onFinish).not.toHaveBeenCalled();
});

test.each([
    ['disabled', {isDisabled: true}],
    ['loading', {isRunning: true}],
])('does not submit while the run action is %s', async (name, state) => {
    const onFinish = jest.fn();
    const {container} = render(<Form {...state} onFinish={onFinish} />);

    fireEvent.keyDown(container.querySelector('form'), {
        key: 'Enter',
        metaKey: true,
    });

    await Promise.resolve();
    expect(onFinish).not.toHaveBeenCalled();
});

test('resets an existing form when the next graph has no saved draft', async () => {
    const view = renderForm();
    fireEvent.change(screen.getByLabelText('source'), {target: {value: '1:alice'}});

    view.rerender(formTree('empty-graph'));

    await waitFor(() => expect(screen.getByLabelText('source')).toHaveValue(''));
});

test('isolates storage keys by login user and schema version', () => {
    const alice = algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out', 'alice');
    const bob = algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out', 'bob');

    expect(alice).not.toBe(bob);
    expect(alice).toContain('hubble.algorithm.v1.alice.');
});

test('logout cleanup removes only the current user algorithm drafts', () => {
    const alice = algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out', 'alice');
    const bob = algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out', 'bob');
    window.localStorage.setItem(alice, '{"source":"1:alice"}');
    window.localStorage.setItem(bob, '{"source":"1:bob"}');

    clearPersistedAlgorithmFormsForUser('alice');

    expect(window.localStorage.getItem(alice)).toBeNull();
    expect(window.localStorage.getItem(bob)).not.toBeNull();
});

test('ignores malformed drafts and unavailable browser storage', async () => {
    const key = algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out');
    window.localStorage.setItem(key, '{bad json');
    const setItem = jest.spyOn(Storage.prototype, 'setItem')
        .mockImplementationOnce(() => {
            throw new DOMException('quota exceeded', 'QuotaExceededError');
        });

    renderForm();
    await waitFor(() => expect(screen.getByLabelText('source')).toHaveValue(''));
    expect(() => fireEvent.change(
        screen.getByLabelText('source'), {target: {value: '1:alice'}}
    )).not.toThrow();

    setItem.mockRestore();
});

test('isolates drafts and reset only clears the current graph', () => {
    const current = algorithmFormStorageKey('DEFAULT', 'hugegraph', 'K-out');
    const other = algorithmFormStorageKey('DEFAULT', 'other', 'K-out');
    window.localStorage.setItem(current, '{"source":"1:alice"}');
    window.localStorage.setItem(other, '{"source":"1:bob"}');

    clearPersistedAlgorithmForms('DEFAULT', 'hugegraph');

    expect(window.localStorage.getItem(current)).toBeNull();
    expect(window.localStorage.getItem(other)).not.toBeNull();
});
