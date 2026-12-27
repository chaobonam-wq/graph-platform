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

import {useCallback, useEffect, useRef, useState} from 'react';
import {Alert, Switch, Button, Tooltip} from 'antd';
import * as api from '../../../api';
import {useLocation, useNavigate, useParams} from 'react-router-dom';
import {useTranslation} from 'react-i18next';
import _ from 'lodash';
import c from './index.module.scss';
import {loadGraphOptions} from '../../../utils/graph/graphOptions';

const INLINE_ERROR_CONFIG = {suppressBusinessErrorToast: true};

const TopBar = props => {
    const {
        onGraphInfoChange,
        moduleName,
        showOlapSwitch,
        showNavigationButton,
        isOlapModeEnable,
        isOlapModeLoading,
        onOlapModeChange,
    } = props;

    const {t} = useTranslation();
    const navigate = useNavigate();
    const {search} = useLocation();
    const {
        graphSpace: graphSpaceFromParam,
        graph: graphFromParam,
        taskId,
    } = useParams();

    const [currentGraphSpace, setCurrentGraphSpace] = useState(graphSpaceFromParam);
    const [, setGraphSpaceLoading] = useState(false);
    const [graphSpaceError, setGraphSpaceError] = useState(false);
    const [currentGraph, setCurrentGraph] = useState({});
    const [, setGraphLoading] = useState(false);
    const [graphError, setGraphError] = useState(false);
    const graphSpaceRequest = useRef(null);
    const graphRequest = useRef(null);

    const getGraphSpaces = useCallback(
        async () => {
            const request = Symbol('graphspaces');
            graphSpaceRequest.current = request;
            setGraphSpaceLoading(true);
            setGraphSpaceError(false);
            try {
                const response = await api.analysis.getGraphSpaceList(INLINE_ERROR_CONFIG);
                if (graphSpaceRequest.current !== request) {
                    return;
                }
                const {status, data} = response || {};
                if (status !== 200 || !Array.isArray(data?.graphspaces)) {
                    throw new Error('graphspaces unavailable');
                }
                const {graphspaces} = data;
                const routeGraphSpace = graphspaces.includes(graphSpaceFromParam)
                    ? graphSpaceFromParam
                    : undefined;
                setCurrentGraphSpace(routeGraphSpace || graphspaces[0]);
            }
            catch {
                if (graphSpaceRequest.current === request) {
                    setGraphSpaceError(true);
                }
            }
            finally {
                if (graphSpaceRequest.current === request) {
                    setGraphSpaceLoading(false);
                }
            }
        },
        [graphSpaceFromParam]
    );

    const getGraphs = useCallback(
        async () => {
            const request = Symbol('graphs');
            graphRequest.current = request;
            setGraphLoading(true);
            setGraphError(false);
            try {
                const options = await loadGraphOptions(
                    currentGraphSpace, {selected: graphFromParam}, INLINE_ERROR_CONFIG
                );
                if (graphRequest.current !== request) {
                    return;
                }
                let graph = graphFromParam ? options.selected : options.records[0];
                if (graphFromParam && !graph) {
                    throw new Error('selected graph unavailable');
                }
                graph = graph || {};
                setCurrentGraph(current => (
                    _.isEmpty(graph) && _.isEmpty(current) ? current : graph
                ));
            }
            catch {
                if (graphRequest.current === request) {
                    setGraphError(true);
                    setCurrentGraph(current => (_.isEmpty(current) ? current : {}));
                }
            }
            finally {
                if (graphRequest.current === request) {
                    setGraphLoading(false);
                }
            }
        },
        [currentGraphSpace, graphFromParam]
    );

    useEffect(() => () => {
        graphSpaceRequest.current = null;
        graphRequest.current = null;
    }, []);

    useEffect(
        () => {
            if (!currentGraphSpace && _.isEmpty(currentGraph)) {
                getGraphSpaces();
            }
        },
        [currentGraph, currentGraphSpace, getGraphSpaces]
    );

    useEffect(
        () => {
            if (!currentGraphSpace || (
                graphSpaceFromParam && graphSpaceFromParam !== currentGraphSpace
            )) {
                return undefined;
            }
            setCurrentGraph(current => (
                graphFromParam && current.name && current.name !== graphFromParam
                    ? {} : current
            ));
            getGraphs();
            return () => {
                graphRequest.current = null;
            };
        },
        [currentGraphSpace, graphFromParam, graphSpaceFromParam, getGraphs]
    );

    useEffect(
        () => {
            onGraphInfoChange && onGraphInfoChange(currentGraphSpace, currentGraph);
        },
        [currentGraph, currentGraphSpace, onGraphInfoChange]
    );

    useEffect(
        () => {
            if (taskId || !moduleName || !currentGraphSpace || !currentGraph?.name) {
                return;
            }
            if (graphSpaceFromParam && graphFromParam) {
                return;
            }
            if (graphSpaceFromParam === currentGraphSpace && graphFromParam === currentGraph.name) {
                return;
            }
            // Giữ phần sau dấu ?, vì câu truy vấn mẫu của bản hướng dẫn nằm ở đó.
            navigate(`/${moduleName}/${currentGraphSpace}/${currentGraph.name}${search}`, {replace: true});
        },
        [
            currentGraph.name,
            currentGraphSpace,
            graphFromParam,
            graphSpaceFromParam,
            moduleName,
            navigate,
            search,
            taskId,
        ]
    );

    const handleGraphSpaceChange = useCallback(
        value => {
            graphRequest.current = null;
            setCurrentGraphSpace(value);
            setCurrentGraph({});
            setGraphError(false);
        },
        []
    );

    useEffect(() => {
        if (graphSpaceFromParam
            && graphSpaceFromParam !== currentGraphSpace) {
            handleGraphSpaceChange(graphSpaceFromParam);
        }
    }, [
        currentGraphSpace,
        graphSpaceFromParam,
        handleGraphSpaceChange,
    ]);

    const handleSwitchOlapMode = useCallback(
        checked => {
            onOlapModeChange(checked);
        },
        [onOlapModeChange]
    );

    const handleClickNavigate = useCallback(
        () => {
            navigate(`/graphspace/${currentGraphSpace}/graph/${currentGraph?.name}/meta`);
        },
        [currentGraph.name, currentGraphSpace, navigate]
    );

    return (
        <div className={c.pageHeader}>
            {
                showNavigationButton && (
                    <Tooltip placement="bottom" title={t('analysis.topbar.metadata_tooltip')}>
                        <Button size='small' onClick={handleClickNavigate} disabled={_.isEmpty(currentGraph)}>
                            {t('analysis.topbar.metadata_config')}
                        </Button>
                    </Tooltip>
                )
            }
            {
                showOlapSwitch && (
                    <div className={c.olapSwitchButton}>
                        <span className={c.olapSwitchTitle}>{t('analysis.topbar.olap_result')}</span>
                        <Switch
                            checked={isOlapModeEnable}
                            checkedChildren={t('common.verify.yes')}
                            unCheckedChildren={t('common.verify.no')}
                            onChange={handleSwitchOlapMode}
                            loading={isOlapModeLoading}
                            disabled={!currentGraphSpace || _.isEmpty(currentGraph) || graphError}
                        />
                    </div>
                )
            }
            {graphSpaceError && (
                <Alert
                    className={c.contextError}
                    type='error'
                    showIcon
                    title={t('analysis.topbar.graph_spaces_failed')}
                    action={(
                        <Button size='small' onClick={getGraphSpaces}>
                            {t('analysis.topbar.retry_graph_spaces')}
                        </Button>
                    )}
                />
            )}
            {graphError && (
                <Alert
                    className={c.contextError}
                    type='error'
                    showIcon
                    title={t('analysis.topbar.graphs_failed')}
                    action={(
                        <Button size='small' onClick={getGraphs}>
                            {t('analysis.topbar.retry_graphs')}
                        </Button>
                    )}
                />
            )}
        </div>

    );
};

export default TopBar;
