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

import PageHeader from '../../components/PageHeader';
import {useState, useCallback, useEffect, useMemo, useRef} from 'react';
import {Alert, Button} from 'antd';
import AnalysisHome from '../analysis/Home';
import AlgorithmHome from '../algorithm/Home';
import AsyncTaskHome from '../asyncTasks/Home';
import GraphAnalysisContext from '../Context';
import {useGraphAccess} from '../../auth/graphspaceAccess';
import TopBar from '../component/TopBar';
import {GRAPH_ANALYSIS_MODULE} from '../../utils/config/constants';
import * as api from '../../api';
import {useTranslation} from 'react-i18next';
import {isAlgorithmsEnabled} from '../../utils/config/config';

const {GREMLIN, ALGORITHMS, ASYNCTASKS} = GRAPH_ANALYSIS_MODULE;
const INLINE_ERROR_CONFIG = {suppressBusinessErrorToast: true};

const pageHeaderNameKeys = {
    [GREMLIN]: 'analysis.query.name',
    [ALGORITHMS]: 'analysis.algorithm.name',
    [ASYNCTASKS]: 'analysis.async_task.name',
};

const GraphAnalysisHome = props => {
    const {moduleName, initialAlgorithmEngine = 'oltp', initialAlgorithmTask} = props;
    const {t} = useTranslation();

    const [currentOlapMode, setCurrentOlapMode] = useState(false);
    const [isOlapModeLoading, setOlapModeLoading] = useState(false);
    const [olapError, setOlapError] = useState(false);
    const olapRequest = useRef(null);
    const olapGraph = useRef(null);
    const [context, setContext] = useState({graphSpace: null, graph: null});
    const access = useGraphAccess(context.graphSpace, context.graph);
    const shared = useMemo(() => ({...context, access}), [access, context]);

    const onOlapModeChange = useCallback(
        async open => {
            const {graphSpace, graph} = context;
            const request = Symbol('switch-olap');
            olapRequest.current = request;
            setOlapModeLoading(true);
            setOlapError(false);
            try {
                const response = await api.analysis.switchOlapMode(
                    graphSpace, graph, open ? 0 : 1, INLINE_ERROR_CONFIG
                );
                if (olapRequest.current !== request) {
                    return;
                }
                if (response?.status !== 200) {
                    throw new Error('olap update unavailable');
                }
                setCurrentOlapMode(open);
            }
            catch {
                if (olapRequest.current === request) {
                    setOlapError(true);
                }
            }
            finally {
                if (olapRequest.current === request) {
                    setOlapModeLoading(false);
                }
            }
        },
        [context]
    );

    const getCurrentOlapMode = useCallback(
        async (graphSpace, graph) => {
            if (!graphSpace || !graph || !isAlgorithmsEnabled()) {
                olapRequest.current = null;
                setCurrentOlapMode(false);
                setOlapModeLoading(false);
                return;
            }
            const request = Symbol('get-olap');
            olapRequest.current = request;
            setOlapModeLoading(true);
            setOlapError(false);
            try {
                const response = await api.analysis.getOlapMode(
                    graphSpace, graph, INLINE_ERROR_CONFIG
                );
                if (olapRequest.current !== request) {
                    return;
                }
                const {status, data} = response || {};
                if (status !== 200 || !data) {
                    throw new Error('olap status unavailable');
                }
                const {status: currentOlapStatus} = data;
                setCurrentOlapMode(currentOlapStatus === '0');
            }
            catch {
                if (olapRequest.current === request) {
                    setOlapError(true);
                    setCurrentOlapMode(false);
                }
            }
            finally {
                if (olapRequest.current === request) {
                    setOlapModeLoading(false);
                }
            }
        },
        []
    );

    const onGraphInfoChange = useCallback(
        (graphSpace, graph) => {
            const {name: currentGraph} = graph || {};
            const graphKey = graphSpace && currentGraph
                ? JSON.stringify([graphSpace, currentGraph]) : null;
            // Only selecting a different graph should start a new mode read.
            if (olapGraph.current !== graphKey) {
                olapGraph.current = graphKey;
                if (graphKey) {
                    getCurrentOlapMode(graphSpace, currentGraph);
                }
                else {
                    olapRequest.current = null;
                    setCurrentOlapMode(false);
                    setOlapModeLoading(false);
                    setOlapError(false);
                }
            }
            setContext({graphSpace, graph: currentGraph});
        },
        [getCurrentOlapMode]
    );

    useEffect(() => () => {
        olapRequest.current = null;
    }, []);

    const retryOlap = useCallback(() => {
        getCurrentOlapMode(context.graphSpace, context.graph);
    }, [context.graph, context.graphSpace, getCurrentOlapMode]);

    const topBar = (
        <TopBar
            moduleName={moduleName}
            onGraphInfoChange={onGraphInfoChange}
            showOlapSwitch={moduleName !== ASYNCTASKS && isAlgorithmsEnabled()}
            showNavigationButton={moduleName !== ASYNCTASKS}
            isOlapModeEnable={currentOlapMode}
            isOlapModeLoading={isOlapModeLoading}
            onOlapModeChange={onOlapModeChange}
        />
    );

    const renderModule = () => {
        switch (moduleName) {
            case GREMLIN:
                return <AnalysisHome toolbarExtra={topBar} />;
            case ALGORITHMS:
                return <AlgorithmHome initialEngine={initialAlgorithmEngine} initialTask={initialAlgorithmTask} />;
            case ASYNCTASKS:
                return <AsyncTaskHome />;
            default:
                break;
        }
    };

    return (
        <GraphAnalysisContext.Provider value={shared}>
            {moduleName !== GREMLIN && <PageHeader
                className='graphAnalysisHeader'
                onBack={false}
                title={t(pageHeaderNameKeys[moduleName])}
                extra={topBar}
            />}
            {olapError && (
                <Alert
                    type='error'
                    showIcon
                    title={t('analysis.topbar.olap_failed')}
                    action={(
                        <Button size='small' onClick={retryOlap}>
                            {t('analysis.topbar.retry_olap')}
                        </Button>
                    )}
                />
            )}
            {renderModule()}
        </GraphAnalysisContext.Provider>
    );
};

export default GraphAnalysisHome;
