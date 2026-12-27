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
import {Link, useParams} from 'react-router-dom';
import {Alert, Button, Empty, Spin} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api/index';
import JsonViewer from '../../../components/JsonViewer';
import convertStringToJSON from '../../../utils/format/convertStringToJSON';
import {isCypherEnabled} from '../../../utils/config/config';
import {supportsQueryLanguage} from '../../../utils/query/text2gql';
import c from './index.module.scss';
import {useAuthContext} from '../../../auth/AuthContext';
import {sanitizePublicError} from '../../../utils/form/publicError';
import {displayTaskIdentity} from '../taskIdentity';
import QueryTable from './QueryTable';

const ScopedAsyncTaskResultContent = ({
    graphspace,
    graph,
    taskId,
    compact = false,
}) => {
    const {t} = useTranslation();
    const [asyncTaskResultJson, setAsyncTaskResultJson] = useState();
    const [taskStatus, setTaskStatus] = useState();
    const [taskType, setTaskType] = useState();
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const requestRef = useRef(null);

    const getResult = useCallback(
        async () => {
            const request = Symbol('async-result');
            requestRef.current = request;
            setLoading(true);
            setError('');
            setAsyncTaskResultJson();
            setTaskStatus();
            setTaskType();
            try {
                const response = await api.analysis.fetchAsyncTaskResult(graphspace, graph, taskId);
                if (requestRef.current !== request) {
                    return;
                }
                if (response?.status !== 200) {
                    throw Object.assign(new Error(''), {response});
                }
                setAsyncTaskResultJson(response.data?.task_result);
                setTaskStatus(response.data?.task_status);
                setTaskType(response.data?.task_type);
            }
            catch (failure) {
                if (requestRef.current === request) {
                    const response = failure?.response;
                    setError(sanitizePublicError(response?.data?.message ?? response?.message ?? failure?.message) || true);
                }
            }
            finally {
                if (requestRef.current === request) {
                    setLoading(false);
                }
            }
        },
        [graph, graphspace, taskId]
    );

    useEffect(
        () => {
            getResult();
            return () => {
                requestRef.current = null;
            };
        },
        [getResult, graph, graphspace, taskId]
    );
    const resultForJSON = convertStringToJSON(asyncTaskResultJson);
    const hasResult = asyncTaskResultJson !== undefined
                      && asyncTaskResultJson !== null
                      && asyncTaskResultJson !== 'null';
    const failed = taskStatus === 'failed';
    const resultSizeLimit = failed && typeof asyncTaskResultJson === 'string'
        ? asyncTaskResultJson.match(/Task result size (\d+) exceeded limit (\d+) bytes/)
        : null;
    const queryLanguage = supportsQueryLanguage(taskType, isCypherEnabled()) ? taskType : null;

    return (
        <div className={compact ? c.inlineResultBody : c.resultBody}>
            {error && (
                <Alert
                    showIcon
                    type='error'
                    title={t('analysis.async_task.result_load_failed')}
                    description={(
                        <div>
                            <p>{typeof error === 'string' ? error : t('analysis.async_task.result_error_unknown')}</p>
                            <p>{t('analysis.async_task.result_request_context', {
                                graphspace, graph, taskId: displayTaskIdentity(taskId),
                            })}</p>
                        </div>
                    )}
                    action={(
                        <Button size='small' onClick={getResult}>
                            {t('analysis.async_task.retry_result')}
                        </Button>
                    )}
                />
            )}
            {loading && <Spin description={t('analysis.async_task.result_loading')} />}
            {!loading && !error && failed && (
                <Alert
                    showIcon
                    type='error'
                    title={t(resultSizeLimit
                        ? 'analysis.async_task.result_size_limit_title'
                        : 'analysis.async_task.result_failure_title')}
                    description={resultSizeLimit ? t('analysis.async_task.result_size_limit_description', {
                        size: (Number(resultSizeLimit[1]) / 1024 / 1024).toFixed(2),
                        limit: (Number(resultSizeLimit[2]) / 1024 / 1024).toFixed(2),
                    }) : undefined}
                    action={resultSizeLimit && queryLanguage && (
                        <Button
                            size='small'
                            href={`/gremlin/${encodeURIComponent(graphspace)}/${encodeURIComponent(graph)}?language=${queryLanguage}`}
                        >
                            {t('analysis.async_task.refine_query')}
                        </Button>
                    )}
                />
            )}
            {!loading && !error && (
                !hasResult ? (
                    !failed && <Empty description={t('analysis.async_task.no_result')} />
                ) : resultForJSON === null ? (
                    asyncTaskResultJson
                ) : Array.isArray(resultForJSON.data) ? (
                    <QueryTable answer={resultForJSON} />
                ) : (
                    <JsonViewer
                        value={resultForJSON}
                    />
                )
            )}
        </div>
    );
};

export const AsyncTaskResultContent = props => {
    const {identityEpoch} = useAuthContext();
    return <ScopedAsyncTaskResultContent key={identityEpoch} {...props} />;
};

const AsyncTaskResult = () => {
    const {t} = useTranslation();
    const {
        graphspace,
        graph,
        taskId,
    } = useParams();

    return (
        <div className={c.pageCanvas}>
            <section className={c.asyncTaskResult}>
                <header className={c.resultHeader}>
                    <div>
                        <h2>{t('analysis.async_task.result_title')}</h2>
                        <p>
                            {t('analysis.async_task.result_context', {
                                graphspace,
                                graph,
                                taskId: displayTaskIdentity(taskId),
                            })}
                        </p>
                    </div>
                    <Link to={`/asyncTasks/${graphspace}/${graph}`}>
                        {t('analysis.async_task.result_back')}
                    </Link>
                </header>
                <AsyncTaskResultContent
                    graphspace={graphspace}
                    graph={graph}
                    taskId={taskId}
                />
            </section>
        </div>
    );
};

export default AsyncTaskResult;
