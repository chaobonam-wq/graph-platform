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

import {act, fireEvent, render, screen, waitFor} from '@testing-library/react';
import AlgorithmHome from './index';
import GraphAnalysisContext from '../../Context';
import * as api from '../../../api';
import {setUser} from '../../../utils/auth/user';
import {GRAPH_STATUS} from '../../../utils/config/constants';

jest.mock('../../../api', () => ({
    analysis: {
        fetchFavoriteQueries: jest.fn(),
        getExecutionLogs: jest.fn(),
        getGraphData: jest.fn(),
        runOltp: jest.fn(),
        runOlap: jest.fn(),
    },
    manage: {
        getMetaEdgeList: jest.fn(),
        getMetaVertexList: jest.fn(),
        getMetaPropertyList: jest.fn(),
    },
}));
const mockAlgorithmFormProps = jest.fn();
jest.mock('../algorithmsForm/Home', () => props => {
    mockAlgorithmFormProps(props);
    return <div>algorithm forms {props.engine}</div>;
});
const mockGraphResultProps = jest.fn();
jest.mock('../GraphResult/Home', () => props => {
    mockGraphResultProps(props);
    return <div>algorithm result counts {String(props.graphNums.vertexCount)} {String(props.graphNums.edgeCount)}</div>;
});
jest.mock('../LogsDetail/Home', () => props => (
    <div>
        <span>favorite page {props.pageFavorite}</span>
        <button onClick={() => props.onFavoritePageChange(2, 10)}>Go page 2</button>
        {props.executionLogsError && (
            <button onClick={props.onRetryExecutionLogs}>Retry records</button>
        )}
        {props.favoriteQueriesError && (
            <button onClick={props.onRetryFavoriteQueries}>Retry favorites</button>
        )}
    </div>
));
jest.mock('../olap/OlapResult', () => props => <div>olap task {String(props.taskId)}</div>);
jest.mock('react-i18next', () => ({
    initReactI18next: {type: '3rdParty', init: jest.fn()},
    useTranslation: () => ({t: key => key}),
}));

const okList = {status: 200, data: {records: [], total: 0}};
const deferred = () => {
    let resolve;
    const promise = new Promise(done => {
        resolve = done;
    });
    return {promise, resolve};
};

beforeEach(() => {
    api.analysis.fetchFavoriteQueries.mockResolvedValue(okList);
    api.analysis.getExecutionLogs.mockResolvedValue(okList);
    api.analysis.getGraphData.mockResolvedValue({
        status: 200,
        data: {vertexcount: 0, edgecount: 0},
    });
    api.manage.getMetaEdgeList.mockResolvedValue(okList);
    api.manage.getMetaVertexList.mockResolvedValue(okList);
    api.manage.getMetaPropertyList.mockResolvedValue(okList);
});

afterEach(() => jest.clearAllMocks());

it('keeps algorithm history failure separate and retries only that source', async () => {
    api.analysis.getExecutionLogs
        .mockRejectedValueOnce(new Error('offline'))
        .mockResolvedValueOnce(okList);
    render(
        <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'hugegraph'}}>
            <AlgorithmHome />
        </GraphAnalysisContext.Provider>
    );

    fireEvent.click(await screen.findByRole('button', {name: 'Retry records'}));

    await waitFor(() => expect(api.analysis.getExecutionLogs).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByRole('button', {
        name: 'Retry records',
    })).not.toBeInTheDocument());
    expect(api.analysis.fetchFavoriteQueries).toHaveBeenCalledTimes(1);
});

it('does not treat a pending favorite page as an empty page and roll back', async () => {
    let resolvePageTwo;
    api.analysis.fetchFavoriteQueries
        .mockResolvedValueOnce(okList)
        .mockImplementationOnce(() => new Promise(resolve => {
            resolvePageTwo = resolve;
        }));
    render(
        <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'hugegraph'}}>
            <AlgorithmHome />
        </GraphAnalysisContext.Provider>
    );
    await waitFor(() => expect(api.analysis.fetchFavoriteQueries).toHaveBeenCalledTimes(1));

    fireEvent.click(screen.getByRole('button', {name: 'Go page 2'}));
    await waitFor(() => expect(api.analysis.fetchFavoriteQueries).toHaveBeenCalledTimes(2));
    expect(screen.getByText('favorite page 2')).toBeInTheDocument();
    expect(api.analysis.fetchFavoriteQueries).toHaveBeenCalledTimes(2);

    await act(async () => {
        resolvePageTwo({
            status: 200,
            data: {records: [{id: 2}], total: 11},
        });
    });
    await waitFor(() => expect(screen.getByText('favorite page 2')).toBeInTheDocument());
    expect(api.analysis.fetchFavoriteQueries).toHaveBeenCalledTimes(2);
});

it('invalidates old graph counts immediately when the graph changes', async () => {
    const oldGraph = deferred();
    const newGraph = deferred();
    api.analysis.getGraphData.mockImplementation((graphSpace, graph) => (
        graph === 'old' ? oldGraph.promise : newGraph.promise
    ));
    const view = render(
        <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'old'}}>
            <AlgorithmHome />
        </GraphAnalysisContext.Provider>
    );
    view.rerender(
        <GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'empty'}}>
            <AlgorithmHome />
        </GraphAnalysisContext.Provider>
    );

    expect(screen.getByText('algorithm result counts -1 -1')).toBeInTheDocument();
    await act(async () => oldGraph.resolve({
        status: 200,
        data: {vertexcount: 5, edgecount: 7},
    }));
    expect(screen.getByText('algorithm result counts -1 -1')).toBeInTheDocument();

    await act(async () => newGraph.resolve({
        status: 200,
        data: {vertexcount: 0, edgecount: 0},
    }));
    expect(screen.getByText('algorithm result counts 0 0')).toBeInTheDocument();
});

const countsHomeFor = (graph = 'graph-a', graphSpace = 'DEFAULT') => (
    <GraphAnalysisContext.Provider value={{graphSpace, graph}}>
        <AlgorithmHome />
    </GraphAnalysisContext.Provider>
);

it('refreshes server graph totals through the callback passed to the result without resetting confirmed counts', async () => {
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 7, edgecount: 9, approximate: true, scan_limit: 100000}});
    render(countsHomeFor());
    expect(await screen.findByText('algorithm result counts 7 9')).toBeInTheDocument();
    expect(mockGraphResultProps.mock.lastCall[0].graphNums).toMatchObject({approximate: true, scan_limit: 100000});
    const initialCalls = api.analysis.getGraphData.mock.calls.length;
    const onRefreshGraphNums = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    api.analysis.getGraphData.mockResolvedValueOnce({status: 200, data: {vertexcount: 7, edgecount: 9}});
    await act(async () => onRefreshGraphNums());
    expect(api.analysis.getGraphData).toHaveBeenCalledTimes(initialCalls + 1);
    expect(api.analysis.getGraphData).toHaveBeenLastCalledWith('DEFAULT', 'graph-a', {suppressBusinessErrorToast: true});
    expect(screen.getByText('algorithm result counts 7 9')).toBeInTheDocument();
    api.analysis.getGraphData.mockResolvedValueOnce({status: 200, data: {vertexcount: 8, edgecount: 12}});
    await act(async () => onRefreshGraphNums());
    expect(screen.getByText('algorithm result counts 8 12')).toBeInTheDocument();
    api.analysis.getGraphData.mockRejectedValueOnce(new Error('statistics unavailable'));
    await act(async () => { await expect(onRefreshGraphNums()).resolves.toEqual({status: 'unavailable'}); });
    expect(screen.getByText('algorithm result counts null null')).toBeInTheDocument();
});

it.each(['graph', 'space', 'return-to-a'].flatMap(change =>
    ['success', 'http-error', 'network-error'].map(outcome => [change, outcome])))('rejects stale count-refresh callbacks after a %s change with late %s responses', async (change, outcome) => {
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 7, edgecount: 9}});
    const view = render(countsHomeFor());
    expect(await screen.findByText('algorithm result counts 7 9')).toBeInTheDocument();
    const staleRefresh = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    let resolveOld;
    let rejectOld;
    api.analysis.getGraphData.mockImplementationOnce(() => new Promise((resolve, reject) => {
        resolveOld = resolve;
        rejectOld = reject;
    }));
    act(() => { void staleRefresh(); });
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 20, edgecount: 21}});
    view.rerender(countsHomeFor(change === 'space' ? 'graph-a' : 'graph-b', change === 'space' ? 'OTHER' : 'DEFAULT'));
    expect(await screen.findByText('algorithm result counts 20 21')).toBeInTheDocument();
    if (change === 'return-to-a') {
        api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 30, edgecount: 31}});
        view.rerender(countsHomeFor());
        expect(await screen.findByText('algorithm result counts 30 31')).toBeInTheDocument();
    }
    const calls = api.analysis.getGraphData.mock.calls.length;
    await act(async () => staleRefresh());
    expect(api.analysis.getGraphData).toHaveBeenCalledTimes(calls);
    await act(async () => {
        if (outcome === 'network-error') rejectOld(new Error('old scope unavailable'));
        else resolveOld({status: outcome === 'success' ? 200 : 503, data: {vertexcount: 100, edgecount: 101}});
    });
    expect(screen.getByText(change === 'return-to-a' ? 'algorithm result counts 30 31' : 'algorithm result counts 20 21')).toBeInTheDocument();
    const currentRefresh = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    view.unmount();
    await currentRefresh();
    expect(api.analysis.getGraphData).toHaveBeenCalledTimes(calls);
});

it('keeps the latest same-graph refresh and ignores a refresh response after unmount', async () => {
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 7, edgecount: 9}});
    const view = render(countsHomeFor());
    expect(await screen.findByText('algorithm result counts 7 9')).toBeInTheDocument();
    const onRefreshGraphNums = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    const first = deferred();
    const second = deferred();
    api.analysis.getGraphData.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise);
    act(() => { void onRefreshGraphNums(); void onRefreshGraphNums(); });
    await act(async () => second.resolve({status: 200, data: {vertexcount: 20, edgecount: 21}}));
    await act(async () => first.resolve({status: 200, data: {vertexcount: 10, edgecount: 11}}));
    expect(screen.getByText('algorithm result counts 20 21')).toBeInTheDocument();
    const pending = deferred();
    api.analysis.getGraphData.mockReturnValueOnce(pending.promise);
    act(() => { void onRefreshGraphNums(); });
    view.unmount();
    await act(async () => pending.resolve({status: 200, data: {vertexcount: 40, edgecount: 41}}));
});

it.each(['http-error', 'network-error'])('marks current graph totals unavailable after a %s refresh and recovers on retry', async outcome => {
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 7, edgecount: 9}});
    render(countsHomeFor());
    expect(await screen.findByText('algorithm result counts 7 9')).toBeInTheDocument();
    const onRefreshGraphNums = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    if (outcome === 'http-error') api.analysis.getGraphData.mockResolvedValueOnce({status: 503});
    else api.analysis.getGraphData.mockRejectedValueOnce(new Error('statistics unavailable'));
    await act(async () => { await expect(onRefreshGraphNums()).resolves.toEqual({status: 'unavailable'}); });
    expect(screen.getByText('algorithm result counts null null')).toBeInTheDocument();
    await act(async () => { await expect(onRefreshGraphNums()).resolves.toEqual({status: 'refreshed'}); });
    expect(screen.getByText('algorithm result counts 7 9')).toBeInTheDocument();
});

it('does not let a failed older same-graph refresh invalidate a newer successful total', async () => {
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 7, edgecount: 9}});
    render(countsHomeFor());
    expect(await screen.findByText('algorithm result counts 7 9')).toBeInTheDocument();
    const onRefreshGraphNums = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    let rejectOld;
    api.analysis.getGraphData.mockImplementationOnce(() => new Promise((resolve, reject) => { rejectOld = reject; }));
    act(() => { void onRefreshGraphNums(); });
    api.analysis.getGraphData.mockResolvedValueOnce({status: 200, data: {vertexcount: 20, edgecount: 21}});
    await act(async () => onRefreshGraphNums());
    await act(async () => rejectOld(new Error('older statistics failed')));
    expect(screen.getByText('algorithm result counts 20 21')).toBeInTheDocument();
});

it.each([false, true].flatMap(returnToAlice =>
    ['success', 'http-error', 'network-error'].map(outcome => [returnToAlice, outcome])))('isolates graph counts across setUser on the mounted graph (return to Alice: %s, old response: %s)', async (returnToAlice, outcome) => {
    setUser({id: 'alice', user_name: 'alice'});
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 7, edgecount: 9}});
    const view = render(countsHomeFor());
    expect(await screen.findByText('algorithm result counts 7 9')).toBeInTheDocument();
    const staleRefresh = mockGraphResultProps.mock.lastCall[0].onRefreshGraphNums;
    let resolveOld;
    let rejectOld;
    api.analysis.getGraphData.mockImplementationOnce(() => new Promise((resolve, reject) => {
        resolveOld = resolve;
        rejectOld = reject;
    }));
    act(() => { void staleRefresh(); });
    const beforeIdentityChange = api.analysis.getGraphData.mock.calls.length;
    let resolveCurrent;
    api.analysis.getGraphData.mockImplementationOnce(() => new Promise(resolve => { resolveCurrent = resolve; }));
    let immediateOldRefresh;
    let synchronousCalls;
    await act(async () => {
        setUser({id: 'bob', user_name: 'bob'});
        // This invocation runs before React commits the new identity epoch.
        immediateOldRefresh = staleRefresh();
        synchronousCalls = api.analysis.getGraphData.mock.calls.length;
        await expect(immediateOldRefresh).resolves.toEqual({status: 'disposed'});
    });
    expect(synchronousCalls).toBe(beforeIdentityChange);
    expect(api.analysis.getGraphData).toHaveBeenCalledTimes(beforeIdentityChange + 1);
    expect(api.analysis.getGraphData).toHaveBeenLastCalledWith('DEFAULT', 'graph-a', {suppressBusinessErrorToast: true});
    expect(screen.getByText('algorithm result counts -1 -1')).toBeInTheDocument();
    await act(async () => resolveCurrent({status: 200, data: {vertexcount: 20, edgecount: 21}}));
    expect(screen.getByText('algorithm result counts 20 21')).toBeInTheDocument();
    if (returnToAlice) {
        api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: 30, edgecount: 31}});
        await act(async () => setUser({id: 'alice', user_name: 'alice'}));
        expect(screen.getByText('algorithm result counts 30 31')).toBeInTheDocument();
    }
    const calls = api.analysis.getGraphData.mock.calls.length;
    await act(async () => { await expect(staleRefresh()).resolves.toEqual({status: 'disposed'}); });
    expect(api.analysis.getGraphData).toHaveBeenCalledTimes(calls);
    await act(async () => {
        if (outcome === 'network-error') rejectOld(new Error('old account count failure'));
        else resolveOld({status: outcome === 'success' ? 200 : 503, data: {vertexcount: 100, edgecount: 101}});
    });
    expect(screen.getByText(returnToAlice ? 'algorithm result counts 30 31' : 'algorithm result counts 20 21')).toBeInTheDocument();
    view.unmount();
});


const algorithmResult = () => mockGraphResultProps.mock.lastCall[0];
const forms = () => mockAlgorithmFormProps.mock.lastCall[0];
const shortest = {name: 'shortestPath', layout: 'relationship', fields: [{name: 'source', label: 'source'}], more: []};
const found = id => ({status: 200, data: {graph_view: {vertices: [{id}], edges: []}, paths: [[id, 'B']]}});

it('runs an algorithm and hands the picture, the ends and the values to the result', async () => {
    api.analysis.runOltp.mockResolvedValue(found('A'));
    render(countsHomeFor());
    await screen.findByText('algorithm result counts 0 0');
    const calls = api.analysis.getExecutionLogs.mock.calls.length;
    await act(async () => forms().onRun(shortest, {source: 'A', target: 'B'}));
    expect(api.analysis.runOltp).toHaveBeenCalledWith('DEFAULT', 'graph-a', 'shortestPath', {source: 'A', target: 'B'});
    expect(algorithmResult()).toMatchObject({queryStatus: GRAPH_STATUS.SUCCESS, data: {vertices: [{id: 'A'}]},
        options: {layout: 'relationship', startId: 'A', startNodes: ['A'], endNodes: ['B'], paths: [['A', 'B']], result: {paths: [['A', 'B']]}}});
    expect(forms().currentAlgorithm).toBe('shortestPath');
    expect(api.analysis.getExecutionLogs.mock.calls.length).toBeGreaterThan(calls);
});

it('shows a failure with the names of the fields', async () => {
    api.analysis.runOltp.mockResolvedValue({status: 404, data: null, message: "Không có đỉnh 'Z' ở 'source'"});
    render(countsHomeFor());
    await screen.findByText('algorithm result counts 0 0');
    await act(async () => forms().onRun(shortest, {source: 'Z'}));
    expect(algorithmResult()).toMatchObject({queryStatus: GRAPH_STATUS.FAILED, queryMessage: 'Không có đỉnh \'Z\' ở "analysis.algorithm.field.source"'});
});

it('keeps the newest result when two runs finish in reverse order', async () => {
    const older = deferred();
    api.analysis.runOltp.mockReturnValueOnce(older.promise).mockResolvedValueOnce(found('new'));
    render(countsHomeFor());
    await screen.findByText('algorithm result counts 0 0');
    act(() => { void forms().onRun(shortest, {}); });
    expect(algorithmResult().queryStatus).toBe(GRAPH_STATUS.LOADING);
    await act(async () => forms().onRun(shortest, {}));
    await act(async () => older.resolve(found('old')));
    expect(algorithmResult().data.vertices).toEqual([{id: 'new'}]);
});

it.each(['graph', 'identity', 'cleared'])('ignores a result that arrives after the %s changed', async change => {
    const pending = deferred();
    api.analysis.runOltp.mockReturnValueOnce(pending.promise);
    const view = render(countsHomeFor());
    await screen.findByText('algorithm result counts 0 0');
    act(() => { void forms().onRun(shortest, {}); });
    if (change === 'graph') view.rerender(countsHomeFor('graph-b'));
    else if (change === 'identity') act(() => { setUser({id: 'algorithm-reader', user_name: 'algorithm-reader'}); });
    else act(() => { algorithmResult().resetGraphStatus(GRAPH_STATUS.STANDBY, undefined, {}); });
    await act(async () => pending.resolve(found('late')));
    expect(algorithmResult().data).toEqual({});
    expect(algorithmResult().queryStatus).toBe(GRAPH_STATUS.STANDBY);
});

it('submits whole-graph algorithms and follows the new run, but not after the graph changed', async () => {
    api.analysis.runOlap.mockResolvedValueOnce({status: 200, data: {task_id: 12}});
    const view = render(countsHomeFor());
    await screen.findByText('algorithm result counts 0 0');
    act(() => forms().onEngineChange('olap'));
    expect(screen.getByText('olap task undefined')).toBeVisible();
    await act(async () => forms().onRun({name: 'pagerank', fields: [], more: []}, {'pagerank.damping': 0.85}));
    expect(api.analysis.runOlap).toHaveBeenCalledWith('DEFAULT', 'graph-a', 'pagerank', {'pagerank.damping': 0.85});
    expect(screen.getByText('olap task 12')).toBeVisible();
    const pending = deferred();
    api.analysis.runOlap.mockReturnValueOnce(pending.promise);
    act(() => { void forms().onRun({name: 'wcc', fields: [], more: []}, {}); });
    view.rerender(countsHomeFor('graph-b'));
    await act(async () => pending.resolve({status: 200, data: {task_id: 13}}));
    expect(screen.getByText('olap task undefined')).toBeVisible();
});

it('opens a run named in the address and offers the names of the graph to the forms', async () => {
    api.manage.getMetaEdgeList.mockResolvedValue({status: 200, data: {records: [{name: 'quen'}]}});
    render(<GraphAnalysisContext.Provider value={{graphSpace: 'DEFAULT', graph: 'graph-a'}}>
        <AlgorithmHome initialEngine='olap' initialTask={5} />
    </GraphAnalysisContext.Provider>);
    expect(screen.getByText('olap task 5')).toBeVisible();
    await waitFor(() => expect(forms().schema.edge).toEqual([{name: 'quen'}]));
});

const schemaList = name => ({status: 200, data: {records: [{name}]}});
const currentSchema = name => ({edgeMeta: [{name: `${name}-edge`}], vertexMeta: [{name: `${name}-vertex`}]});

it.each([
    ['graph', 'edge'], ['graph', 'vertex'],
    ['return-to-a', 'edge'], ['return-to-a', 'vertex'], ['identity', 'vertex'],
])('keeps Schema inputs owned after %s changes with late %s metadata', async (change, held) => {
    const oldMetadata = deferred();
    const oldKeys = deferred();
    api.manage.getMetaEdgeList
        .mockReturnValueOnce(held === 'edge' ? oldMetadata.promise : Promise.resolve(schemaList('old-edge')))
        .mockResolvedValueOnce(schemaList('b-edge'))
        .mockResolvedValue(schemaList('a2-edge'));
    if (held === 'vertex') api.manage.getMetaVertexList.mockReturnValueOnce(oldMetadata.promise);
    api.manage.getMetaVertexList.mockResolvedValueOnce(schemaList('b-vertex'));
    if (change === 'return-to-a') api.manage.getMetaVertexList.mockResolvedValueOnce(schemaList('a2-vertex'));
    api.manage.getMetaVertexList.mockResolvedValue(schemaList('old-vertex'));
    api.manage.getMetaPropertyList
        .mockReturnValueOnce(oldKeys.promise)
        .mockResolvedValueOnce(schemaList('b-key'))
        .mockResolvedValue(schemaList('a2-key'));
    const view = render(countsHomeFor());
    await act(async () => {});
    if (change === 'identity') act(() => setUser({id: 'schema-reader', user_name: 'schema-reader'}));
    else view.rerender(countsHomeFor('graph-b'));
    await waitFor(() => expect(algorithmResult().metaData).toEqual(currentSchema('b')));
    expect(forms().schema.property).toEqual([{name: 'b-key'}]);
    let expected = 'b';
    if (change === 'return-to-a') {
        view.rerender(countsHomeFor());
        await waitFor(() => expect(algorithmResult().metaData).toEqual(currentSchema('a2')));
        expect(forms().schema.property).toEqual([{name: 'a2-key'}]);
        expected = 'a2';
    }
    await act(async () => {
        oldMetadata.resolve(schemaList(`old-${held}`));
        oldKeys.resolve(schemaList('old-key'));
    });
    expect(algorithmResult().metaData).toEqual(currentSchema(expected));
    expect(forms().schema.property).toEqual([{name: `${expected}-key`}]);
    view.unmount();
});

it('hides confirmed old Schema inputs as soon as the selected graph changes', async () => {
    api.manage.getMetaEdgeList.mockResolvedValue(schemaList('a-edge'));
    api.manage.getMetaVertexList.mockResolvedValue(schemaList('a-vertex'));
    api.manage.getMetaPropertyList.mockResolvedValue(schemaList('a-key'));
    const view = render(countsHomeFor());
    await waitFor(() => expect(algorithmResult().metaData).toEqual(currentSchema('a')));
    const pending = deferred();
    api.manage.getMetaEdgeList.mockReturnValueOnce(pending.promise);
    api.manage.getMetaPropertyList.mockReturnValueOnce(pending.promise);
    view.rerender(countsHomeFor('graph-b'));
    expect(algorithmResult().metaData).toBeUndefined();
    expect(forms().schema.property).toBeUndefined();
    view.unmount();
    const vertexCalls = api.manage.getMetaVertexList.mock.calls.length;
    await act(async () => pending.resolve(schemaList('disposed')));
    expect(api.manage.getMetaVertexList).toHaveBeenCalledTimes(vertexCalls);
});

