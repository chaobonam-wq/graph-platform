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

import AddData from '../Ingest/job/transfer/AddData';
import ExportForm from '../Ingest/job/transfer/ExportForm';
import {useGraphAccess} from '../../auth/graphspaceAccess';
import PageHeader from '../../components/PageHeader';
import {
    Alert, Row, Col, Button, Spin, Space, Table,
    Card, Empty, Statistic, Tag, Tooltip,
} from 'antd';
import {
    NodeIndexOutlined, ReloadOutlined, SearchOutlined, ShareAltOutlined,
    DownloadOutlined,
} from '@ant-design/icons';
import {useCallback, useEffect, useRef, useState} from 'react';
import {getResourceDisplayName} from '../../utils/format/displayName';
import {useNavigate, useParams} from 'react-router-dom';
import * as api from '../../api';
import GraphJourneyNav from '../../components/GraphJourneyNav';
import style from './index.module.scss';
import {useTranslation} from 'react-i18next';
import {countsHint, isKnownZeroCount, formatRecordedCount} from '../../utils/graph/graphStatistics';
import {isDataImportEnabled} from '../../utils/config/config';
import {writeTime} from '../../utils/format/moment';
import {readable} from '../../utils/graph/vertexText';

const GraphDetail = () => {
    const [pageLoading, setPageLoading] = useState(true);
    const [statisticsLoading, setStatisticsLoading] = useState(true);
    const [statistic, setStatistic] = useState({});
    const [statisticsStatus, setStatisticsStatus] = useState('loading');
    const [emptySchema, setEmptySchema] = useState(null);
    const [pageDataRoute, setPageDataRoute] = useState(null);
    const [statisticsDataRoute, setStatisticsDataRoute] = useState(null);
    const [pageError, setPageError] = useState(false);
    const [displayName, setDisplayName] = useState('');
    const pageRequest = useRef(null);
    const statisticsRequest = useRef(null);
    const {graphspace, graph} = useParams();
    const {write} = useGraphAccess(graphspace, graph);
    const [exporting, setExporting] = useState(false);
    const navigate = useNavigate();
    const {t} = useTranslation();
    const routeKey = `${graphspace}/${graph}`;
    const currentRoute = useRef(routeKey);
    currentRoute.current = routeKey;

    const handleBack = useCallback(() => {
        navigate(-1);
    }, [navigate]);

    const handleQuery = useCallback(() => {
        navigate(`/gremlin/${graphspace}/${graph}`);
    }, [graphspace, graph, navigate]);

    const handleSchema = useCallback(() => {
        navigate(`/graphspace/${graphspace}/graph/${graph}/meta`);
    }, [graphspace, graph, navigate]);

    const target = `?${new URLSearchParams({space: graphspace ?? '', graph: graph ?? ''})}`;
    const handleExplore = useCallback(() => {
        navigate(`/explore${target}`);
    }, [navigate, target]);

    const formatList = data => {
        if (!data || Object.keys(data).length === 0) {
            return [];
        }

        return Object.keys(data).map(item => ({key: item, num: formatRecordedCount(data[item], visibleStatistic)}));
    };

    const loadPage = useCallback(async () => {
        const token = Symbol('graph-detail-page');
        pageRequest.current = token;
        setPageLoading(true);
        setPageError(false);
        const inlineErrorConfig = {suppressBusinessErrorToast: true};
        try {
            const [graphspaceResponse, graphResponse] = await Promise.all([
                api.manage.getGraphSpace(graphspace, inlineErrorConfig),
                api.manage.getGraph(graphspace, graph, inlineErrorConfig),
            ]);
            if (pageRequest.current !== token) {
                return;
            }
            if (!graphspaceResponse || !graphResponse
                || graphspaceResponse.status !== 200
                || graphResponse.status !== 200) {
                setPageDataRoute(routeKey);
                setPageError(true);
                return;
            }
            setDisplayName(getResourceDisplayName(graph, graphResponse.data?.nickname));
            setPageDataRoute(routeKey);
        }
        catch {
            if (pageRequest.current !== token) {
                return;
            }
            setPageError(true);
            setPageDataRoute(routeKey);
        }
        finally {
            if (pageRequest.current === token) {
                setPageLoading(false);
            }
        }
    }, [graphspace, graph, routeKey]);

    const loadStatistics = useCallback(async () => {
        const token = Symbol('graph-detail-statistics');
        statisticsRequest.current = token;
        setStatisticsLoading(true);
        setStatisticsStatus('loading');
        setStatistic({});
        const inlineErrorConfig = {suppressBusinessErrorToast: true};
        try {
            const res = await api.manage.getGraphStatistic(graphspace, graph, inlineErrorConfig);
            if (statisticsRequest.current !== token) {
                return;
            }
            if (res.status === 200) {
                const data = res.data;
                setStatistic(data);
                setStatisticsStatus(data?.vertex_count != null && data?.edge_count != null
                    ? 'success' : 'idle');
                setStatisticsDataRoute(routeKey);
                return;
            }
            setStatisticsStatus('error');
            setStatistic({});
            setStatisticsDataRoute(routeKey);
        }
        catch {
            if (statisticsRequest.current !== token) {
                return;
            }
            setStatisticsStatus('error');
            setStatistic({});
            setStatisticsDataRoute(routeKey);
        }
        finally {
            if (statisticsRequest.current === token) {
                setStatisticsLoading(false);
            }
        }
    }, [graphspace, graph, routeKey]);

    useEffect(() => {
        if (!graphspace || !graph) {
            return undefined;
        }
        loadPage();
        loadStatistics();
        return () => {
            pageRequest.current = null;
            statisticsRequest.current = null;
        };
    }, [graphspace, graph, loadPage, loadStatistics]);

    const isPageDataCurrent = pageDataRoute === routeKey;
    const isStatisticsDataCurrent = statisticsDataRoute === routeKey;
    const visibleStatisticsStatus = isStatisticsDataCurrent
        ? statisticsStatus
        : 'loading';
    const visibleStatistic = isStatisticsDataCurrent ? statistic : {};
    const hasZeroCounts = isStatisticsDataCurrent && isKnownZeroCount(statistic.vertex_count, statistic)
        && isKnownZeroCount(statistic.edge_count, statistic);
    useEffect(() => {
        // Zero recorded data does not prove the schema is empty. Check schema
        // metadata only when it can affect the empty-graph guidance.
        if (!hasZeroCounts) return undefined;
        let active = true;
        api.manage.getGraphView(graphspace, graph, {suppressBusinessErrorToast: true}).then(res => {
            if (active) setEmptySchema({owner: statistic, data: res.status === 200 ? res.data : null});
        }).catch(() => {});
        return () => { active = false; };
    }, [graphspace, graph, hasZeroCounts, statistic]);
    const confirmedSchema = emptySchema?.owner === statistic ? emptySchema.data : null;
    const isEmptyGraph = visibleStatisticsStatus === 'success' && hasZeroCounts
        && Array.isArray(confirmedSchema?.vertices) && confirmedSchema.vertices.length === 0
        && Array.isArray(confirmedSchema?.edges) && confirmedSchema.edges.length === 0;

    return (
        <Spin spinning={pageLoading || !isPageDataCurrent}>
            {!pageLoading && isPageDataCurrent && (
                <>
                    <PageHeader
                        onBack={handleBack}
                        title={displayName || t('graph.detail.title')}
                        extra={(
                            <Space wrap>
                                <Button type={isEmptyGraph ? 'default' : 'primary'} icon={<SearchOutlined />} onClick={handleExplore}>{t('graph.card.explore')}</Button>
                                {isDataImportEnabled() && write && <AddData type='default' space={graphspace} graph={graph} />}
                                <Button onClick={handleQuery}>{t('graph.detail.query')}</Button>
                                {!isEmptyGraph && <Button icon={<DownloadOutlined />} onClick={() => setExporting(true)}>{t('ingest.export.title')}</Button>}
                            </Space>
                        )}
                    />

                    <div className='container workbench-card'>
                        <GraphJourneyNav
                            graphspace={graphspace}
                            graph={graph}
                            active='overview'
                        />

                        {pageError ? (
                            <Alert
                                type='error'
                                showIcon
                                title={t('graph.detail.unavailable')}
                                action={(
                                    <Space>
                                        <Button
                                            size='small'
                                            href={`/graphspace/${encodeURIComponent(graphspace)}`}
                                        >
                                            {t('graph.detail.back_to_graphs')}
                                        </Button>
                                        <Button size='small' type='primary' onClick={loadPage}>
                                            {t('graph.detail.retry_page')}
                                        </Button>
                                    </Space>
                                )}
                            />
                        ) : (
                            <>
                                {!isEmptyGraph && <div className={style.statusBar}>
                                    <Space size='middle'>
                                        <span>{t('graph.detail.data_status')}</span>
                                        <Tooltip title={visibleStatisticsStatus === 'success' ? countsHint(visibleStatistic, t) : undefined}>
                                        <Tag
                                            color={visibleStatisticsStatus === 'error'
                                                ? 'warning'
                                                : visibleStatisticsStatus === 'success'
                                                    ? 'success' : 'processing'}
                                            className={style[`statusTag-${visibleStatisticsStatus}`]}
                                        >
                                            {visibleStatisticsStatus === 'error'
                                                ? t('graph.detail.partial')
                                                : visibleStatisticsStatus === 'success'
                                                    ? t('graph.detail.available')
                                                    : visibleStatisticsStatus === 'loading'
                                                        ? t('graph.detail.loading')
                                                        : t('graph.detail.not_collected')}
                                        </Tag>
                                        </Tooltip>
                                        <span className={style.updatedAt}>
                                            {t('graph.detail.last_update')}
                                            {writeTime(visibleStatistic.update_time) ?? '--/--'}
                                        </span>
                                    </Space>
                                    <Button
                                        icon={<ReloadOutlined />}
                                        loading={statisticsLoading}
                                        onClick={() => loadStatistics()}
                                    >
                                        {t('graph.detail.collect_statistics')}
                                    </Button>
                                </div>}

                                {visibleStatisticsStatus === 'error' && (
                                    <Alert
                                        className={style.inlineAlert}
                                        type='warning'
                                        showIcon
                                        title={t('graph.detail.statistics_unavailable')}
                                        action={(
                                            <Button
                                                size='small'
                                                loading={statisticsLoading}
                                                onClick={() => loadStatistics()}
                                            >
                                                {t('graph.detail.retry_statistics')}
                                            </Button>
                                        )}
                                    />
                                )}

                                {isEmptyGraph ? (
                                    <Empty
                                        className={style.emptyJourney}
                                        description={(
                                            <div>
                                                <strong>{t('graph.detail.empty_title')}</strong>
                                                <p>{t('graph.detail.empty_description')}</p>
                                            </div>
                                        )}
                                    >
                                        <Space wrap>
                                            {isDataImportEnabled() && write && (
                                                <AddData space={graphspace} graph={graph} />
                                            )}
                                            <Button onClick={handleSchema}>
                                                {t('graph.detail.create_schema')}
                                            </Button>
                                        </Space>
                                    </Empty>
                                ) : (
                                    <Row gutter={[16, 16]}>
                                        <Col xs={24} lg={12}>
                                            <Card
                                                className={style.metricCard}
                                                title={(
                                                    <Space>
                                                        <NodeIndexOutlined />
                                                        {t('graph.detail.vertex_total')}
                                                    </Space>
                                                )}
                                            >
                                                <Statistic
                                                    loading={statisticsLoading}
                                                    formatter={value => formatRecordedCount(value, visibleStatistic)}
                                                    value={visibleStatisticsStatus !== 'success'
                                                        ? '--'
                                                        : visibleStatistic.vertex_count ?? 0}
                                                />
                                                <Table
                                                    columns={[
                                                        {title: t('graph.detail.vertex_type'), dataIndex: 'key', render: readable},
                                                        {title: t('graph.detail.count'), dataIndex: 'num'},
                                                    ]}
                                                    dataSource={formatList(visibleStatistic.vertices)}
                                                    pagination={false}
                                                    size='small'
                                                />
                                            </Card>
                                        </Col>

                                        <Col xs={24} lg={12}>
                                            <Card
                                                className={style.metricCard}
                                                title={(
                                                    <Space>
                                                        <ShareAltOutlined />
                                                        {t('graph.detail.edge_total')}
                                                    </Space>
                                                )}
                                            >
                                                <Statistic
                                                    loading={statisticsLoading}
                                                    formatter={value => formatRecordedCount(value, visibleStatistic)}
                                                    value={visibleStatisticsStatus !== 'success'
                                                        ? '--'
                                                        : visibleStatistic.edge_count ?? 0}
                                                />
                                                <Table
                                                    columns={[
                                                        {title: t('graph.detail.edge_type'), dataIndex: 'key', render: readable},
                                                        {title: t('graph.detail.count'), dataIndex: 'num'},
                                                    ]}
                                                    dataSource={formatList(visibleStatistic.edges)}
                                                    pagination={false}
                                                    size='small'
                                                />
                                            </Card>
                                        </Col>
                                    </Row>
                                )}
                            </>
                        )}
                    </div>
                    {exporting && <ExportForm space={graphspace} graph={graph} onClose={() => setExporting(false)} />}
                </>
            )}
        </Spin>
    );
};

export default GraphDetail;
