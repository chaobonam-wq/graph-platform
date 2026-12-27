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

import {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import {Button, Card, Dropdown, Space, Typography, Tooltip} from 'antd';
import {MoreOutlined} from '@ant-design/icons';
import {Link, useNavigate} from 'react-router-dom';
import {useTranslation} from 'react-i18next';
import {GraphCanvas} from '../../../visualization/react';
import {adaptHubbleSchema} from '../../../visualization/hubble/adapter';
import style from '../index.module.scss';
import {isDataImportEnabled} from '../../../utils/config/config';
import {size} from '../../../utils/format/units';
import {getResourceDisplayName} from '../../../utils/format/displayName';
import * as api from '../../../api';
import {useAuthContext} from '../../../auth/AuthContext';
import {sanitizePublicError} from '../../../utils/form/publicError';
import {countsHint, formatRecordedCount, isKnownCount} from '../../../utils/graph/graphStatistics';
import {writeDay} from '../../../utils/format/moment';
import {readable} from '../../../utils/graph/vertexText';

const EMPTY_SCHEMA = {vertices: [], edges: []};
const CARD_LAYOUT = {type: 'dagre', options: {rankdir: 'LR', nodesep: 30, ranksep: 60}};
// A small card cannot show a dense graph at a useful label size.
const MAX_THUMBNAIL_ELEMENTS = 6;
/** Số tên hiện trên thẻ cho mỗi nhóm, còn lại thì chỉ ghi số lượng để thẻ không bị cắt ngang chữ. */
const MAX_NAMES = 4;

const TitleField = ({item, onClick, onKeyDown, schemaTypeCounts}) => {
    const {t, i18n: {language}} = useTranslation();
    const graphName = getResourceDisplayName(item.name, item.nickname);
    const createdAt = writeDay(item.create_time) ?? '--';

    return (
        <>
            <Typography.Text
                style={{maxWidth: 244}}
                ellipsis={{ellipsis: true}}
                title={graphName}
                onClick={onClick}
                onKeyDown={onKeyDown}
                role='button'
                tabIndex={0}
            >
                {graphName}
            </Typography.Text>
            {item.default && <span className={style.default}>{t('common.label.default')}</span>}
            <div className={style.subtitle} title={`${t('graph.card.storage')}: ${item.storage >= 0 ? size(item.storage * 1024, language) : '--'}`}>
                {t('graph.card.created', {date: createdAt})}
                {' · '}
                {schemaTypeCounts ? t('graph.card.schema_types', schemaTypeCounts) : t('graph.card.schema_info')}
            </div>
        </>
    );
};

const GraphCard = ({item, menus, canMutate = true}) => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const graphName = getResourceDisplayName(item.name, item.nickname);
    const graphspace = item.graphspace || 'DEFAULT';
    const {identityEpoch} = useAuthContext();
    const key = JSON.stringify([graphspace, item.name, identityEpoch]);
    const collectionRequest = useRef(null);
    const [collecting, setCollecting] = useState(false);
    const [collectionError, setCollectionError] = useState('');
    const [schema, setSchema] = useState(null);
    const [snapshot, setSnapshot] = useState(null);
    const schemaView = item.schemaview || (schema?.key === key ? schema.data : null);
    const statistic = snapshot?.key === key && snapshot.collected ? snapshot.data
        : item.statistic?.vertex != null && item.statistic?.edge != null
            ? item.statistic : snapshot?.key === key ? snapshot.data : null;
    useEffect(() => {
        collectionRequest.current = null;
        setCollecting(false);
        setCollectionError('');
        return () => { collectionRequest.current = null; };
    }, [key]);

    const collectStatistics = async () => {
        if (collectionRequest.current !== null) return;
        const request = Symbol('graph-card-statistics');
        collectionRequest.current = request;
        setCollecting(true);
        setCollectionError('');
        try {
            const response = await api.manage.getGraphStatistic(graphspace, item.name,
                {suppressBusinessErrorToast: true});
            if (collectionRequest.current !== request) return;
            if (response?.status !== 200 || !isKnownCount(response.data?.vertex_count)
                || !isKnownCount(response.data?.edge_count)) {
                throw Object.assign(new Error(''), {response});
            }
            setSnapshot({key, collected: true, data: {
                ...response.data,
                vertex: response.data.vertex_count,
                edge: response.data.edge_count,
            }});
        } catch (error) {
            if (collectionRequest.current === request) {
                setCollectionError(sanitizePublicError(error?.response?.data?.message
                    ?? error?.response?.message ?? error?.message)
                    || t('graph.detail.statistics_unavailable'));
            }
        } finally {
            if (collectionRequest.current === request) {
                collectionRequest.current = null;
                setCollecting(false);
            }
        }
    };
    useEffect(() => {
        let active = true;
        if (!item.schemaview) {
            api.manage.getGraphView(graphspace, item.name, {suppressBusinessErrorToast: true}).then(res => {
                if (active) setSchema({key, data: res.status === 200 ? res.data : null, loaded: true});
            }).catch(() => {
                if (active) setSchema({key, data: null, loaded: true});
            });
        }
        if (item.statistic?.vertex == null || item.statistic?.edge == null) {
            api.analysis.getGraphData(graphspace, item.name, {suppressBusinessErrorToast: true}).then(res => {
                if (active) setSnapshot(current => current?.key === key && current.collected ? current : {key, data: res.status === 200 ? {
                    ...res.data, vertex: res.data?.vertexcount, edge: res.data?.edgecount,
                } : null, error: res.status !== 200});
            }).catch(() => {
                if (active) setSnapshot(current => current?.key === key && current.collected
                    ? current : {key, data: null, error: true});
            });
        }
        return () => { active = false; };
    }, [graphspace, item.name, item.schemaview, item.statistic, key]);
    const prepared = useMemo(() => {
        try {
            return {data: adaptHubbleSchema(schemaView || EMPTY_SCHEMA), error: null};
        }
        catch (error) {
            return {data: {nodes: [], edges: []}, error};
        }
    }, [schemaView]);
    const schemaIsEmpty = !prepared.error && prepared.data.nodes.length === 0 && prepared.data.edges.length === 0;
    const showSchemaSummary = prepared.data.nodes.length + prepared.data.edges.length > MAX_THUMBNAIL_ELEMENTS;
    const hasElementCounts = isKnownCount(statistic?.vertex) && isKnownCount(statistic?.edge);
    const overviewPath = `/graphspace/${graphspace}/graph/${item.name}/detail`;
    const target = `?${new URLSearchParams({space: graphspace, graph: item.name})}`;
    const schemaPath = `/graphspace/${graphspace}/graph/${item.name}/meta`;

    const handleGotoSchema = useCallback(() => {
        navigate(schemaPath);
    }, [navigate, schemaPath]);

    const handleSchemaKeyDown = useCallback(event => {
        if (event.key === 'Enter' || event.key === ' ') {
            event.preventDefault();
            handleGotoSchema();
        }
    }, [handleGotoSchema]);

    return (
        <Card styles={{header: {
                paddingLeft: 20,
            }}}
            className={style.card}
            title={(
                <TitleField
                    item={item}
                    onClick={handleGotoSchema}
                    onKeyDown={handleSchemaKeyDown}
                    schemaTypeCounts={schemaView ? {
                        vertices: schemaView.vertices?.length || 0,
                        edges: schemaView.edges?.length || 0,
                    } : null}
                />
            )}

            extra={(
                <Dropdown
                    menu={{items: menus}}
                    trigger={['click']}
                >
                    <Button
                        type='text'
                        icon={<MoreOutlined />}
                        aria-label={t('graph.card.more_actions', {graph: graphName})}
                    />
                </Dropdown>
            )}
            actions={[
                <Tooltip fresh key='counts' title={collectionError || (hasElementCounts ? countsHint(statistic, t) : t('graph.card.collect_counts'))}>
                    <div className={style.count_group}>
                        <div className={style.count_actions}>
                        <Button className={style.count_button} type='link' size='small' loading={collecting}
                            title={hasElementCounts ? t('graph.card.element_counts', {
                                vertices: formatRecordedCount(statistic.vertex, statistic),
                                edges: formatRecordedCount(statistic.edge, statistic),
                            }) : undefined}
                            onClick={() => collectStatistics()}>
                            <span className={style.element_counts}>
                                {hasElementCounts ? t('graph.card.element_counts', {
                                    vertices: formatRecordedCount(statistic.vertex, statistic),
                                    edges: formatRecordedCount(statistic.edge, statistic),
                                }) : t(collectionError ? 'graph.detail.retry_statistics'
                                    : snapshot?.key === key
                                        ? snapshot.error ? 'graph.detail.statistics_unavailable'
                                            : 'graph.detail.not_collected' : 'graph.detail.loading')}
                            </span>
                        </Button>
                        </div>
                    </div>
                </Tooltip>,
                <Link key='overview' to={overviewPath}>{t('graph.card.overview')}</Link>,
                <Link key='explore' to={`/explore${target}`}>
                    {t('graph.card.explore')}
                </Link>,
            ].filter(Boolean)}
        >
            {!schemaView ? (
                <div className={style.empty_schema}>
                    <span>{t(schema?.key === key && schema.loaded
                        ? 'graph.card.schema_unavailable' : 'graph.card.schema_loading')}</span>
                    <Button size='small' onClick={handleGotoSchema}>{t('graph.menu.view_schema')}</Button>
                </div>
            ) : prepared.error ? (
                <div role='alert'>{t('schema.image_view.load_failed')}</div>
            ) : schemaIsEmpty ? (
                <div className={style.empty_schema}>
                    <strong>{t('graph.card.empty_schema')}</strong>
                    <span>{t('graph.card.empty_schema_help')}</span>
                    <Space>
                        {canMutate && isDataImportEnabled() && (
                            <Button type='primary' size='small' onClick={() => navigate(`/task/quick${target}`)}>{t('ingest.quick.title')}</Button>
                        )}
                        <Button size='small' onClick={handleGotoSchema}>
                            {canMutate
                                ? t('graph.card.open_schema')
                                : t('graph.menu.view_schema')}
                        </Button>
                    </Space>
                </div>
            ) : (
                <div
                    className={style.card_content}
                    onClick={handleGotoSchema}
                    onKeyDown={handleSchemaKeyDown}
                    role='button'
                    tabIndex={0}
                    aria-label={t('graph.card.view_schema', {graph: graphName})}
                >
                    {showSchemaSummary ? (
                        <div className={style.schema_summary}>
                            <div className={style.schema_summary_hint}>{t('graph.card.schema_summary_hint')}</div>
                            {[['vertices', prepared.data.nodes], ['edges', prepared.data.edges]].map(([kind, items]) => (
                                <div className={style.schema_summary_group} key={kind}>
                                    <strong>{t(`graph.card.schema_summary_${kind}`)}</strong>
                                    <div className={style.schema_summary_items}>
                                        {items.length ? items.slice(0, MAX_NAMES).map(element => (
                                            <span key={element.id} title={readable(element.style?.labelText)}>
                                                {readable(element.style?.labelText)}
                                            </span>
                                        )) : <span>—</span>}
                                        {items.length > MAX_NAMES && <em>+{items.length - MAX_NAMES}</em>}
                                    </div>
                                </div>
                            ))}
                        </div>
                    ) : (
                        <GraphCanvas
                            key={JSON.stringify([graphspace, item.name])}
                            data={prepared.data}
                            preset='thumbnail'
                            layout={CARD_LAYOUT}
                            style={{height: 153}}
                            aria-label={t('graph.card.view_schema', {graph: graphName})}
                        />
                    )}
                </div>
            )}
        </Card>
    );
};

export default GraphCard;
