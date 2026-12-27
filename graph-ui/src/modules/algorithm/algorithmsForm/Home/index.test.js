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

import {fireEvent, render, screen} from '@testing-library/react';
import {useState} from 'react';
import {algorithmFormStorageKey} from '../algorithmFormPersistence';
import AlgorithmFormHome from './index';

let mockMounted = 0;
jest.mock('../AlgorithmForms', () => {
    const React = jest.requireActual('react');
    return function MockForms({engine, groups, search}) {
        React.useEffect(() => { mockMounted += 1; }, []);
        return <div>{engine} {groups.length} [{search}]</div>;
    };
});
jest.mock('../../AlgorithmSearch', () => ({disabled, onSearch}) => (
    <input aria-label='algorithm search' disabled={disabled} onChange={event => onSearch(event.target.value)} />
));
jest.mock('react-i18next', () => ({useTranslation: () => ({t: key => key})}));

const Home = props => {
    const [engine, setEngine] = useState('oltp');
    return <AlgorithmFormHome engine={engine} onEngineChange={setEngine} graphSpace='DEFAULT' graph='g' {...props} />;
};

test('switches between the two lists and keeps the search', () => {
    render(<Home />);
    fireEvent.change(screen.getByLabelText('algorithm search'), {target: {value: 'rank'}});
    expect(screen.getByText('oltp 3 [rank]')).toBeVisible();
    fireEvent.click(screen.getByRole('tab', {name: 'analysis.algorithm.olap.tab'}));
    expect(screen.getByText('olap 5 [rank]')).toBeVisible();
});

test('waits for a graph before searching', () => {
    const {rerender} = render(<Home graph={undefined} />);
    expect(screen.getByLabelText('algorithm search')).toBeDisabled();
    rerender(<Home />);
    expect(screen.getByLabelText('algorithm search')).toBeEnabled();
});

test('forgets what was typed for this graph and starts the forms again', () => {
    const key = algorithmFormStorageKey('DEFAULT', 'g', 'oltp.kout_post');
    window.localStorage.setItem(key, '{"source":"A"}');
    render(<Home />);
    const before = mockMounted;
    fireEvent.click(screen.getByRole('button', {name: 'analysis.algorithm.reset_parameters'}));
    expect(window.localStorage.getItem(key)).toBeNull();
    expect(mockMounted).toBe(before + 1);
});
