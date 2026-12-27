/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import {render, screen} from '@testing-library/react';
import {MemoryRouter, Route, Routes, useNavigate} from 'react-router-dom';
import GraphDetail from './index';
import * as api from '../../api';

jest.mock('../../api', () => ({
    manage: {
        getGraphSpace: jest.fn(),
        getGraph: jest.fn(),
        getGraphStatistic: jest.fn(),
        getGraphView: jest.fn(),
        updateGraphStatistic: jest.fn(),
    },
    analysis: {getGraphData: jest.fn()},
}));

jest.mock('antd', () => ({
    ...jest.requireActual('antd'),
    message: {
        error: jest.fn(),
        success: jest.fn(),
    },
}));

jest.mock('react-i18next', () => ({
    useTranslation: () => ({t: key => ({
        'graph.detail.title': 'Detail',
        'graph.detail.last_update': 'Last Updated: ',
        'graph.detail.update_data': 'Update Data',
        'graph.detail.vertex_total': 'Total vertices',
        'graph.detail.edge_total': 'Total edges',
        'graph.detail.vertex_type': 'Vertex type',
        'graph.detail.edge_type': 'Edge type',
        'graph.detail.count': 'Count',
        'graph.detail.statistics_unavailable': 'Statistics are unavailable. Retry later.',
        'graph.detail.unavailable': 'Graph details are unavailable. Check the server and retry.',
        'graph.detail.overview': 'Overview',
        'graph.detail.schema': 'Schema',
        'graph.detail.query': 'Query this graph',
        'graph.detail.data_status': 'Data status',
        'graph.detail.available': 'Available',
        'graph.detail.partial': 'Partial',
        'graph.detail.loading': 'Loading statistics',
        'graph.detail.not_collected': 'Not collected',
        'graph.detail.collect_statistics': 'Collect statistics',
        'graph.detail.retry_page': 'Retry graph details',
        'graph.detail.back_to_graphs': 'Back to graphs',
        'graph.detail.retry_statistics': 'Retry statistics',
        'graph.detail.update_failed': 'Data update failed. Retry later.',
        'graph.detail.empty_title': 'This graph has no schema or data yet',
        'graph.detail.empty_description': 'Create schema, prepare data, or run a safe query.',
        'graph.detail.create_schema': 'Create schema',
        'graph.detail.prepare_data': 'Prepare data',
    })[key] || key}),
}));

beforeEach(() => {
    jest.resetAllMocks();
    api.manage.getGraphView.mockResolvedValue({status: 200, data: null});
    Object.defineProperty(window, 'matchMedia', {
        writable: true,
        value: query => ({
            matches: false,
            media: query,
            addListener: jest.fn(),
            removeListener: jest.fn(),
        }),
    });
});


const Harness = () => {
    const navigate = useNavigate();
    return <>
        <button onClick={() => navigate('/graphspace/B/graph/b/detail')}>Switch graph</button>
        <Routes><Route path='/graphspace/:graphspace/graph/:graph/detail' element={<GraphDetail />} /></Routes>
    </>;
};

const renderDetail = () => render(<MemoryRouter initialEntries={['/graphspace/A/graph/a/detail']}>
    <Harness />
</MemoryRouter>);

test('renders one actionable core metadata error', async () => {
    api.manage.getGraphSpace.mockRejectedValue(new Error('connection refused'));
    api.manage.getGraph.mockRejectedValue(new Error('connection refused'));
    api.analysis.getGraphData.mockResolvedValue({status: 200, data: {vertexcount: null, edgecount: null}});
    renderDetail();
    expect(await screen.findByText('Graph details are unavailable. Check the server and retry.')).toBeInTheDocument();
    expect(screen.getAllByRole('alert')).toHaveLength(1);
    expect(screen.getByRole('link', {name: 'Back to graphs'})).toHaveAttribute('href', '/graphspace/A');
});

