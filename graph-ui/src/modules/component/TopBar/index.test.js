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

import {act, fireEvent, render, screen, waitFor} from '@testing-library/react';
import TopBar from './index';
import GraphAnalysisContext from '../../Context';
import * as api from '../../../api';

const mockTranslate = jest.fn(key => key);

const mockNavigate = jest.fn();
const mockParams = {graphSpace: undefined, graph: undefined, taskId: undefined};
let mockSearch = '';

jest.mock('react-router-dom', () => ({
    useLocation: () => ({search: mockSearch}),
    useNavigate: () => mockNavigate,
    useParams: () => mockParams,
}));
jest.mock('../../../api', () => ({
    analysis: {
        getGraphSpaceList: jest.fn(),
        fetchAsyncTaskResult: jest.fn(),
    },
    manage: {getGraph: jest.fn(), getGraphList: jest.fn()},
}));
jest.mock('react-i18next', () => ({
    useTranslation: () => ({t: mockTranslate}),
}));

const renderTopBar = (
    {moduleName = 'algorithms', onGraphInfoChange = jest.fn()} = {}
) => render(
    <GraphAnalysisContext.Provider value={{}}>
        <TopBar
            moduleName={moduleName}
            onGraphInfoChange={onGraphInfoChange}
            showOlapSwitch={false}
            showNavigationButton={false}
            isOlapModeEnable={false}
            isOlapModeLoading={false}
            onOlapModeChange={jest.fn()}
        />
    </GraphAnalysisContext.Provider>
);

beforeEach(() => {
    jest.clearAllMocks();
    mockSearch = '';
    mockTranslate.mockImplementation(key => key);
    Object.assign(mockParams, {
        graphSpace: undefined,
        graph: undefined,
        taskId: undefined,
    });
    api.analysis.getGraphSpaceList.mockResolvedValue({
        status: 200,
        data: {graphspaces: ['DEFAULT']},
    });
    api.manage.getGraphList.mockResolvedValue({status: 200, data: {records: []}});
    api.manage.getGraph.mockResolvedValue({status: 200, data: {status: 'loaded'}});
});

const deferred = () => {
    let resolve;
    const promise = new Promise(done => {
        resolve = done;
    });
    return {promise, resolve};
};

it('does not repeat the global GraphSpace and graph selectors', async () => {
    renderTopBar();

    expect(screen.queryByText('analysis.topbar.current_graph_space'))
        .not.toBeInTheDocument();
    expect(screen.queryByText('analysis.topbar.current_graph')).not.toBeInTheDocument();
    await waitFor(() => expect(api.analysis.getGraphSpaceList).toHaveBeenCalledTimes(1));
});

it('uses route context and brief authorized graph metadata without enumerating all spaces', async () => {
    Object.assign(mockParams, {graphSpace: 'A', graph: 'graph-b'});
    api.manage.getGraphList.mockResolvedValue({
        status: 200,
        data: {records: [{name: 'graph-a'}, {name: 'graph-b'}]},
    });
    const onGraphInfoChange = jest.fn();

    renderTopBar({onGraphInfoChange});

    await waitFor(() => expect(onGraphInfoChange).toHaveBeenCalledWith(
        'A', expect.objectContaining({name: 'graph-b'})
    ));
    expect(api.manage.getGraphList).toHaveBeenCalledWith(
        'A', expect.objectContaining({brief: true, page_no: 1, page_size: 100}), {suppressBusinessErrorToast: true}
    );
    expect(api.analysis.getGraphSpaceList).not.toHaveBeenCalled();
    expect(api.manage.getGraph).not.toHaveBeenCalled();
    expect(mockNavigate).not.toHaveBeenCalled();
});

it('keeps the statement of the address when it moves on to the graph', async () => {
    mockSearch = '?language=cypher&query=RETURN+1';
    api.manage.getGraphList.mockResolvedValue({status: 200, data: {records: [{name: 'graph-a'}]}});

    renderTopBar({moduleName: 'gremlin'});

    await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith(
        '/gremlin/DEFAULT/graph-a?language=cypher&query=RETURN+1', {replace: true}));
});

it('does not select a fallback graph when route access is forbidden', async () => {
    Object.assign(mockParams, {graphSpace: 'protected', graph: 'private'});
    api.manage.getGraphList.mockRejectedValueOnce(
        Object.assign(new Error('forbidden'), {status: 403})
    );
    const onGraphInfoChange = jest.fn();

    renderTopBar({onGraphInfoChange});

    expect(await screen.findByText('analysis.topbar.graphs_failed')).toBeInTheDocument();
    expect(api.analysis.getGraphSpaceList).not.toHaveBeenCalled();
    expect(api.manage.getGraph).not.toHaveBeenCalled();
    expect(mockNavigate).not.toHaveBeenCalled();
    expect(onGraphInfoChange.mock.calls.some(([, graph]) => graph?.name)).toBe(false);
});

it('does not replace a missing route-selected graph with another graph', async () => {
    Object.assign(mockParams, {graphSpace: 'A', graph: 'missing'});
    api.manage.getGraphList.mockResolvedValue({
        status: 200, data: {records: [{name: 'other'}]},
    });
    const onGraphInfoChange = jest.fn();

    renderTopBar({onGraphInfoChange});

    expect(await screen.findByText('analysis.topbar.graphs_failed')).toBeInTheDocument();
    expect(api.manage.getGraphList).toHaveBeenCalledTimes(1);
    expect(onGraphInfoChange.mock.calls.some(([, graph]) => graph?.name)).toBe(false);
    expect(mockNavigate).not.toHaveBeenCalled();
});

it('recovers a rejected GraphSpace request without leaving the selector loading', async () => {
    api.analysis.getGraphSpaceList
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce({status: 200, data: {graphspaces: ['DEFAULT']}});

    renderTopBar();

    const retry = await screen.findByRole('button', {
        name: 'analysis.topbar.retry_graph_spaces',
    });
    fireEvent.click(retry);

    await waitFor(() => expect(api.analysis.getGraphSpaceList).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByText(
        'analysis.topbar.graph_spaces_failed'
    )).not.toBeInTheDocument());
});

it('recovers a rejected graph request and ignores the failed result', async () => {
    api.manage.getGraphList
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce({status: 200, data: {records: []}});

    renderTopBar();

    const retry = await screen.findByRole('button', {
        name: 'analysis.topbar.retry_graphs',
    });
    fireEvent.click(retry);

    await waitFor(() => expect(api.manage.getGraphList).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByText(
        'analysis.topbar.graphs_failed'
    )).not.toBeInTheDocument());
});

it('ignores a late graph response after the route switches GraphSpace', async () => {
    const oldGraphs = deferred();
    Object.assign(mockParams, {graphSpace: 'A'});
    api.analysis.getGraphSpaceList.mockResolvedValue({
        status: 200,
        data: {graphspaces: ['A', 'B']},
    });
    api.manage.getGraphList.mockImplementation(graphSpace => (
        graphSpace === 'A'
            ? oldGraphs.promise
            : Promise.resolve({
                status: 200,
                data: {records: [{name: 'graph-b', status: 'created'}]},
            })
    ));

    const view = renderTopBar();
    await waitFor(() => expect(api.manage.getGraphList).toHaveBeenCalledWith(
        'A', expect.objectContaining({brief: true, page_no: 1, page_size: 100}), expect.any(Object)
    ));

    Object.assign(mockParams, {graphSpace: 'B'});
    view.rerender(
        <GraphAnalysisContext.Provider value={{}}>
            <TopBar
                moduleName='gremlin'
                onGraphInfoChange={jest.fn()}
                showOlapSwitch={false}
                showNavigationButton={false}
                isOlapModeEnable={false}
                isOlapModeLoading={false}
                onOlapModeChange={jest.fn()}
            />
        </GraphAnalysisContext.Provider>
    );
    await waitFor(() => expect(api.manage.getGraphList).toHaveBeenCalledWith(
        'B', expect.objectContaining({brief: true, page_no: 1, page_size: 100}), expect.any(Object)
    ));
    await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith(
        '/gremlin/B/graph-b', {replace: true}
    ));

    await act(async () => oldGraphs.resolve({
        status: 200,
        data: {records: [{name: 'graph-a', status: 'created'}]},
    }));
    expect(mockNavigate).not.toHaveBeenCalledWith(
        '/gremlin/A/graph-a', expect.any(Object)
    );
});

it.each(['gremlin', 'algorithms', 'asyncTasks'])(
    'keeps a route-selected graph when switching inside the %s module',
    async moduleName => {
        Object.assign(mockParams, {graphSpace: 'A', graph: 'graph-a'});
        api.analysis.getGraphSpaceList.mockResolvedValue({
            status: 200,
            data: {graphspaces: ['A']},
        });
        api.manage.getGraphList.mockResolvedValue({
            status: 200,
            data: {records: [
                {name: 'graph-a', status: 'created'},
                {name: 'graph-b', status: 'created'},
            ]},
        });

        const onGraphInfoChange = jest.fn();
        const view = renderTopBar(
            {moduleName, onGraphInfoChange}
        );
        await waitFor(() => expect(onGraphInfoChange).toHaveBeenCalledWith(
            'A', expect.objectContaining({name: 'graph-a'})
        ));

        mockNavigate.mockClear();
        onGraphInfoChange.mockClear();
        Object.assign(mockParams, {graph: 'graph-b'});
        view.rerender(
            <GraphAnalysisContext.Provider value={{}}>
                <TopBar
                    moduleName={moduleName}
                    onGraphInfoChange={onGraphInfoChange}
                    showOlapSwitch={false}
                    showNavigationButton={false}
                    isOlapModeEnable={false}
                    isOlapModeLoading={false}
                    onOlapModeChange={jest.fn()}
                />
            </GraphAnalysisContext.Provider>
        );

        await waitFor(() => expect(onGraphInfoChange).toHaveBeenCalledWith(
            'A', expect.objectContaining({name: 'graph-b'})
        ));
        expect(mockNavigate).not.toHaveBeenCalledWith(
            `/${moduleName}/A/graph-a`, {replace: true}
        );
    }
);

it('resolves a route-selected late-page graph from the same bounded response', async () => {
    Object.assign(mockParams, {graphSpace: 'A', graph: 'graph_10000'});
    const selected = {name: 'graph_10000', nickname: 'Late graph'};
    api.manage.getGraphList.mockResolvedValue({
        status: 200,
        data: {records: [{name: 'graph_00000'}], total: 10001, selected},
    });
    const onGraphInfoChange = jest.fn();

    renderTopBar({onGraphInfoChange});

    await waitFor(() => expect(onGraphInfoChange).toHaveBeenCalledWith('A', selected));
    expect(api.manage.getGraphList).toHaveBeenCalledTimes(1);
    expect(api.manage.getGraphList).toHaveBeenCalledWith('A', {
        brief: true, page_no: 1, page_size: 100, query: '', selected: 'graph_10000',
    }, expect.any(Object));
    expect(mockNavigate).not.toHaveBeenCalled();
});


