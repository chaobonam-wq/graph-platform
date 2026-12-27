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
import {
    Table,
    Space,
    Row,
    Col,
    Button,
    Input,
    Segmented,
    DatePicker,
    Dropdown,
    Card,
    Modal,
    message,
    Pagination,
    Spin,
    Alert,
    Tooltip,
    Empty,
} from 'antd';
import {useState, useEffect, useCallback} from 'react';
import {useTranslation} from 'react-i18next';
import {CloneLayer, EditLayer, ViewLayer} from './edit/EditLayer';
import {DownOutlined, PlusOutlined} from '@ant-design/icons';
import {Link, useParams, useNavigate, useSearchParams} from 'react-router-dom';
import {writeWorkbenchGraphContext} from '../../utils/navigation/workbenchGraphContext';
import style from './index.module.scss';
import * as api from '../../api';
import {isGraphCreateEnabled, isKafkaEnabled, isPdEnabled, isSchemaCloneEnabled} from '../../utils/config/config';
import {isGraphDefaultMutationEnabled} from '../../utils/config/productMode';
import dayjs from 'dayjs';
import GraphCard from './list/Card';
import ClearGraphConfirmModal from './edit/ClearGraphConfirmModal';
import ChangesForm from '../Ingest/changes/ChangesForm';
import KeyboardAction from '../../components/KeyboardAction';
import {getResourceDisplayName} from '../../utils/format/displayName';
import {reasonOf, sanitizePublicError} from '../../utils/form/publicError';
import {formatRecordedCount} from '../../utils/graph/graphStatistics';
import EditableNicknameCell from './list/EditableNicknameCell';
import {useGraphspaceAccess} from '../../auth/graphspaceAccess';
import {writeDay} from '../../utils/format/moment';

const GraphNicknameColumn = ({canEdit, onSave, row, t}) => {
    const handleSave = useCallback(nickname => onSave(row, nickname), [onSave, row]);
    const renderValue = useCallback(displayName => (
        <Link to={`/gremlin/${row.graphspace || 'DEFAULT'}/${row.name}`}>
            {displayName}
            {row.default && (
                <span className={style.default}>
                    {t('common.label.default')}
                </span>
            )}
        </Link>
    ), [row, t]);

    return (
        <EditableNicknameCell
            canEdit={canEdit}
            name={row.name}
            nickname={row.nickname}
            onSave={handleSave}
            renderValue={renderValue}
        />
    );
};

const Graph = () => {
    const {t} = useTranslation();
    const [data, setData] = useState([]);
    const [dateData, setDateData] = useState('');
    const [graphname, setGraphname] = useState('');
    const [searchText, setSearchText] = useState('');
    // Trang khác mời tạo đồ thị thì mở sẵn ô tạo.
    const [editLayer, setEditLayer] = useState(useSearchParams()[0].has('create'));
    const [viewLayer, setViewLayer] = useState(false);
    const [cloneLayer, setCloneLayer] = useState(false);
    const [selectGraph, setSelectGraph] = useState('');
    const [listType, setListType] = useState('image');
    const [refresh, setRefresh] = useState(false);
    const [pagination, setPagination] = useState({current: 1, pageSize: 11});
    const {current: page, pageSize} = pagination;
    const [loading, setLoading] = useState(false);
    const [listUnavailable, setListUnavailable] = useState(false);
    const [clearSelection, setClearSelection] = useState(null);
    const [sampleLoading, setSampleLoading] = useState('');
    const {graphspace} = useParams();
    const navigate = useNavigate();
    const pdMode = isPdEnabled();
    const graphCreateEnabled = isGraphCreateEnabled();
    const schemaCloneEnabled = isSchemaCloneEnabled();
    const graphCreateUnavailableHint = t('graph.server_upgrade_hint');
    const cloneUnavailableHint = t('graph.clone.unavailable');
    const graphDefaultMutationEnabled = isGraphDefaultMutationEnabled(pdMode);
    const {canManage} = useGraphspaceAccess(graphspace);
    const [sending, setSending] = useState(null);
    const handlePagination = useCallback(current => {
        setPagination({...pagination, current});
    }, [pagination]);

    const handleTable = useCallback(pagination => {
        setPagination(pagination);
    }, []);

    const handleListType = useCallback(type => {
        setListType(type);
        setPagination({...pagination, current: 1, pageSize: type === 'image' ? 11 : 10});
    }, [pagination]);

    const handleSearch = useCallback(val => {
        setGraphname(val);
        setRefresh(!refresh);
    }, [refresh]);

    const handleSearchTextChange = useCallback(event => {
        setSearchText(event.target.value);
    }, []);

    const handleClearFilters = useCallback(() => {
        setDateData('');
        setGraphname('');
        setSearchText('');
        setPagination(value => ({...value, current: 1}));
        setRefresh(value => !value);
    }, []);

    const showEditLayer = useCallback(() => {
        setEditLayer(true);
        setSelectGraph('');
    }, []);

    const editGraph = useCallback(graph => {
        setSelectGraph(graph);
        setEditLayer(true);
    }, []);

    const showClone = useCallback(graph => {
        setSelectGraph(graph);
        setCloneLayer(true);
    }, []);

    const clearGraph = useCallback(({name, nickname}, deletes = false) => {
        setClearSelection({graph: name, title: getResourceDisplayName(name, nickname), deletes});
    }, []);

    const handleClearSuccess = useCallback(() => {
        message.success(t(clearSelection.deletes ? 'graph.delete_confirm.success' : 'common.msg.success'));
        setClearSelection(null);
        setRefresh(value => !value);
    }, [clearSelection, t]);

    const handleClearCancel = useCallback(() => {
        setClearSelection(null);
    }, []);

    const handleClearConfirm = useCallback(() => {
        const erase = clearSelection.deletes ? api.manage.delGraph : api.manage.clearGraph;
        return erase(graphspace, clearSelection.graph);
    }, [clearSelection, graphspace]);

    const loadSample = useCallback(({name: graph, nickname}, dataset) => {
        Modal.confirm({
            title: t(`graph.sample.${dataset}_title`),
            content: t(`graph.sample.${dataset}_description`, {graph: getResourceDisplayName(graph, nickname)}),
            okText: t('graph.sample.confirm'),
            cancelText: t('common.action.cancel'),
            onOk: async () => {
                setSampleLoading(`${graph}:${dataset}`);
                try {
                    const res = await api.manage.loadSampleGraph(
                        graphspace,
                        graph,
                        dataset,
                        {suppressBusinessErrorToast: true}
                    );
                    if (res.status !== 200) {
                        throw new Error(res.message || t('graph.sample.failed'));
                    }
                    message.success(t('graph.sample.success', {
                        vertices: res.data.vertices,
                        edges: res.data.edges,
                    }));
                    setRefresh(value => !value);
                }
                catch (error) {
                    message.error(error.message || t('graph.sample.failed'));
                }
                finally {
                    setSampleLoading('');
                }
            },
        });
    }, [graphspace, t]);

    const showSchema = useCallback(graph => {
        setViewLayer(true);
        setSelectGraph(graph);
    }, []);

    const setDefault = useCallback(graph => {
        const hide = message.loading(t('graph.set_default.setting'), 0);
        return api.manage.setDefaultGraph(graphspace, graph, {
            suppressBusinessErrorToast: true,
        }).then(res => {
            hide();
            if (res.status === 200) {
                message.success(t('graph.set_default.success'));
                setRefresh(value => !value);
                return;
            }
            message.error(reasonOf(res, t('common.msg.operation_failed')));
        }).catch(error => {
            hide();
            message.error(reasonOf(error, t('common.msg.operation_failed')));
        });
    }, [graphspace, t]);

    const handleSetDefault = useCallback(({name: graph, nickname}) => {
        api.manage.getDefaultGraph(graphspace, {
            suppressBusinessErrorToast: true,
        }).then(res => {
            if (res.status !== 200) {
                message.error(reasonOf(res, t('common.msg.operation_failed')));
                return;
            }

            const value = res.data.default_graph;
            const defaults = Array.isArray(value) ? value : [value].filter(Boolean);
            if (defaults.some(defaultGraph => defaultGraph !== graph)) {
                Modal.confirm({
                    title: t('graph.set_default_confirm', {graph: getResourceDisplayName(graph, nickname)}),
                    content: t('graph.set_default_note'),
                    onOk: () => setDefault(graph),
                });

                return;
            }

            setDefault(graph);
        }).catch(error => message.error(reasonOf(error, t('common.msg.operation_failed'))));
    }, [graphspace, setDefault, t]);

    const handleBack = useCallback(() => {
        if (isPdEnabled()) {
            navigate('/graphspace');
        }
        else {
            navigate('/navigation');
        }
    }, [navigate]);

    /** Tạo xong thì làm việc luôn với đồ thị mới, khỏi phải chọn lại nó ở đầu trang. */
    const handleCreated = useCallback(name => {
        writeWorkbenchGraphContext(localStorage, {graphspace, graph: name});
        navigate(`/graphspace/${encodeURIComponent(graphspace)}/graph/${name}/detail`);
    }, [graphspace, navigate]);

    const handleHideEditLayer = useCallback(() => {
        setEditLayer(false);
    }, []);

    const handleRefresh = useCallback(() => {
        setRefresh(!refresh);
    }, [refresh]);

    const handleHideViewLayer = useCallback(() => {
        setViewLayer(false);
    }, []);

    const handleDatePickerChange = useCallback(day => setDateData(day ? day.format('YYYY-MM-DD') : ''), []);
    const hasFilters = Boolean(dateData || graphname);

    const saveNickname = useCallback(async (row, nickname) => {
        const rowGraphspace = row.graphspace || graphspace;
        const fallbackError = t('common.msg.operation_failed');
        try {
            const update = await api.manage.updateGraph(
                rowGraphspace,
                row.name,
                {nickname},
                {suppressBusinessErrorToast: true}
            );
            if (update.status !== 200) {
                throw new Error(sanitizePublicError(update.message, fallbackError));
            }

            const detail = await api.manage.getGraph(rowGraphspace, row.name, {
                suppressBusinessErrorToast: true,
            });
            if (detail.status !== 200) {
                throw new Error(sanitizePublicError(detail.message, fallbackError));
            }

            const serverNickname = detail.data?.nickname ?? '';
            setData(current => current.map(item => (
                item.name === row.name && (item.graphspace || graphspace) === rowGraphspace
                    ? {...item, ...detail.data, nickname: serverNickname}
                    : item
            )));
            return serverNickname;
        }
        catch (error) {
            const errorMessage = error?.response?.data?.message || error?.message;
            throw new Error(sanitizePublicError(errorMessage, fallbackError), {cause: error});
        }
    }, [graphspace, t]);

    const emptyState = (
        <Empty
            description={hasFilters
                ? t('graph.empty.filtered_description')
                : canManage
                    ? t('graph.empty.description')
                    : t('graph.empty.read_only_description')}
        >
            {hasFilters ? (
                <Button onClick={handleClearFilters}>
                    {t('graph.empty.clear_filters')}
                </Button>
            ) : canManage ? (
                <Space orientation='vertical' size={8}>
                    {graphCreateEnabled && (
                        <Button type='primary' onClick={showEditLayer}>
                            {t('graph.empty.create')}
                        </Button>
                    )}
                    <span className={style.empty_demo_hint}>
                        {t('graph.empty.demo_prerequisite')}
                    </span>
                </Space>
            ) : null}
        </Empty>
    );

    const columns = [
        {
            title: t('graph.col.name'),
            render: row => (
                <GraphNicknameColumn
                    canEdit={canManage}
                    onSave={saveNickname}
                    row={row}
                    t={t}
                />
            ),
        },
        {
            title: t('graph.col.create_time'),
            dataIndex: 'create_time',
            align: 'center',
            width: 140,
            render: value => writeDay(value) ?? '--',
        },
        {
            title: t('graph.col.elements'),
            dataIndex: 'statistic',
            align: 'center',
            width: 180,
            render: statistic => (statistic?.vertex != null && statistic?.edge != null
                ? t('graph.card.element_counts', {
                    vertices: formatRecordedCount(statistic.vertex, statistic),
                    edges: formatRecordedCount(statistic.edge, statistic),
                }) : '--'),
        },
        {
            title: t('graph.col.creator'),
            dataIndex: 'creator',
            align: 'center',
            width: 140,
        },
        {
            title: t('graph.col.operation'),
            width: 320,
            align: 'center',
            render: row => {
                return (
                    <Space>
                        <Link to={`/explore?${new URLSearchParams({space: graphspace, graph: row.name})}`}>
                            {t('graph.card.explore')}
                        </Link>
                        <Link to={`/graphspace/${graphspace}/graph/${row.name}/detail`}>
                            {t('graph.card.overview')}
                        </Link>
                        <Link to={`/graphspace/${graphspace}/graph/${row.name}/meta`}>
                            {t('graph.menu.schema')}
                        </Link>
                        <Dropdown menu={{items: getMenus(row)}} trigger={['click']}>
                            <Button
                                type='link'
                                size='small'
                                aria-label={t('graph.card.more_actions', {
                                    graph: getResourceDisplayName(row.name, row.nickname),
                                })}
                            >
                                {t('graph.menu.more')} <DownOutlined />
                            </Button>
                        </Dropdown>
                    </Space>
                );
            },
        },
    ];

    const getMenus = item => {
        const itemGraphspace = item.graphspace || graphspace;
        const immutable = itemGraphspace === 'neizhianli';
        const sampleDisabled = immutable || !item.access?.keep || Boolean(sampleLoading);
        return [
            graphDefaultMutationEnabled && {
                key: 'default',
                disabled: item.default || !canManage,
                label: item.default || !canManage
                    ? <span className={style.disable}>{t('graph.menu.set_default')}</span>
                    : t('graph.menu.set_default'),
                onClick: item.default || !canManage
                    ? undefined : () => handleSetDefault(item),
            },
            {
                key: 'edit',
                disabled: immutable || !canManage,
                label: immutable || !canManage
                    ? <span className={style.disable}>{t('graph.menu.rename')}</span>
                    : t('graph.menu.rename'),
                onClick: immutable || !canManage
                    ? undefined : () => editGraph(item.name),
            },
            {
                key: 'sample',
                disabled: sampleDisabled,
                label: sampleLoading?.startsWith(`${item.name}:`) ? t('graph.sample.loading') : t('graph.menu.load_sample'),
                children: ['kieu', 'phim', 'phan_mem'].map(name => ({
                    key: `sample-${name}`,
                    label: t(`graph.menu.load_${name}_sample`),
                    onClick: () => loadSample(item, name),
                })),
            },
            canManage && isKafkaEnabled() && {
                key: 'changes',
                label: t('ingest.changes.menu'),
                onClick: () => setSending(item.name),
            },
            {
                key: 'script',
                label: t('graph.menu.view_schema'),
                onClick: () => showSchema(item.name),
            },
            {
                key: 'clone',
                disabled: !canManage || !schemaCloneEnabled,
                label: !schemaCloneEnabled
                    ? <Tooltip title={cloneUnavailableHint}>{t('graph.menu.clone')}</Tooltip>
                    : t('graph.menu.clone'),
                onClick: canManage && schemaCloneEnabled ? () => showClone(item.name) : undefined,
            },
            {type: 'divider', key: 'divider'},
            {
                key: 'clear',
                danger: true,
                disabled: item.default || !canManage,
                label: item.default || !canManage
                    ? <span className={style.disable}>{t('graph.menu.clear_graph')}</span>
                    : t('graph.menu.clear_graph'),
                onClick: item.default || !canManage
                    ? undefined : () => clearGraph(item),
            },
            {
                key: 'delete',
                danger: true,
                disabled: immutable || !canManage || !graphCreateEnabled,
                label: immutable || !canManage || !graphCreateEnabled
                    ? <span className={style.disable}>{t('graph.menu.delete')}</span>
                    : t('graph.menu.delete'),
                onClick: immutable || !canManage || !graphCreateEnabled
                    ? undefined : () => clearGraph(item, true),
            },
        ].filter(Boolean);
    };

    useEffect(() => {
        setLoading(true);
        setListUnavailable(false);

        api.manage.getGraphList(graphspace, {
            create_time: dateData,
            query: graphname,
            page_no: page,
            page_size: pageSize,
        }, {suppressBusinessErrorToast: true}).then(res => {
            if (res.status === 200) {
                setData(res.data.records);
                setPagination(value => ({...value, total: res.data.total}));

                return;
            }
            setListUnavailable(true);
        }).catch(() => {
            setListUnavailable(true);
        }).finally(() => {
            setLoading(false);
        });

    }, [refresh, page, pageSize, listType, dateData, graphspace, graphname]);

    return (
        <Spin spinning={loading}>
            <PageHeader
                onBack={handleBack}
                title={t('graph.title')}
                extra={(
                    <>
                        <Segmented
                            aria-label={t('graph.view_mode')}
                            options={[
                                {label: t('common.label.view_mode'), value: 'image'},
                                {label: t('common.label.list_mode'), value: 'list'},
                            ]}
                            value={listType}
                            onChange={handleListType}
                        />
                        {canManage && graphCreateEnabled && data.length > 0
                            && <Button type='primary' icon={<PlusOutlined />} onClick={showEditLayer}>{t('graph.form.title_create')}</Button>}
                    </>
                )}
            >
                {/* Chưa có đồ thị nào thì không có gì để lọc. */}
                {(data.length > 0 || hasFilters || loading || listUnavailable) && <Row justify='space-between'>
                    <Col>
                        <DatePicker
                            placeholder={t('graph.created_on')}
                            style={{width: 190}}
                            value={dateData ? dayjs(dateData) : null}
                            onChange={handleDatePickerChange}
                        />
                    </Col>
                    <Col>
                        <Space>
                            <Input.Search
                                onSearch={handleSearch}
                                onChange={handleSearchTextChange}
                                value={searchText}
                                placeholder={t('graph.search_placeholder')}
                            />
                        </Space>
                    </Col>
                </Row>}
            </PageHeader>

            <div className='container workbench-card'>
                {listUnavailable && (
                    <Alert
                        showIcon
                        type='error'
                        title={t('graph.unavailable')}
                        action={(
                            <Button size='small' onClick={handleRefresh}>
                                {t('common.action.retry')}
                            </Button>
                        )}
                    />
                )}
                {!graphCreateEnabled && (
                    <Alert
                        showIcon
                        type='info'
                        title={graphCreateUnavailableHint}
                    />
                )}
                {listType === 'image'
                    ? (
                        <>
                            {!listUnavailable && data.length === 0 && emptyState}
                            <Row gutter={[10, 10]} justify='start'>
                                {data.map(item => {
                                    const menus = getMenus(item);

                                    return (
                                        <Col xs={24} md={12} xl={8} key={item.name}>
                                            <GraphCard
                                                item={item}
                                                menus={menus}
                                                canMutate={Boolean(item.access?.keep)}
                                            />
                                        </Col>
                                    );
                                })}
                                {graphCreateEnabled && canManage
                                    && data.length > 0 && (
                                    <Col xs={24} md={12} xl={8} key='add'>
                                        <KeyboardAction
                                            onAction={showEditLayer}
                                            aria-label={t('graph.create')}
                                        >
                                            <Card className={style.add_card}>
                                                <Space><PlusOutlined />{t('graph.create')}</Space>
                                            </Card>
                                        </KeyboardAction>
                                    </Col>
                                )}
                            </Row>
                            <br />
                            <Row justify='end'>
                                <Col>
                                    <Pagination
                                        current={pagination.current}
                                        pageSize={pagination.pageSize}
                                        total={pagination.total}
                                        onChange={handlePagination}
                                        showSizeChanger={false}
                                        hideOnSinglePage
                                    />
                                </Col>
                            </Row>
                        </>
                    )
                    : (
                        <>
                            {graphCreateEnabled && canManage && (
                                <>
                                    <Row>
                                        <Col>
                                            <Button onClick={showEditLayer} type='primary'>
                                                {t('graph.create')}
                                            </Button>
                                        </Col>
                                    </Row>
                                    <br />
                                </>
                            )}
                            <Table
                                columns={columns}
                                dataSource={data}
                                rowKey='name'
                                scroll={{x: 'max-content'}}
                                locale={{emptyText: listUnavailable ? null : emptyState}}
                                pagination={pagination}
                                onChange={handleTable}
                            />
                        </>
                    )
                }
                <EditLayer
                    visible={editLayer}
                    onCancel={handleHideEditLayer}
                    graphspace={graphspace}
                    refresh={handleRefresh}
                    graph={selectGraph}
                    onCreated={handleCreated}
                />
                <ViewLayer
                    visible={viewLayer}
                    onCancel={handleHideViewLayer}
                    graph={selectGraph}
                    graphspace={graphspace}
                />
                <CloneLayer open={cloneLayer} onCancel={() => setCloneLayer(false)}
                    refresh={handleRefresh} graphspace={graphspace} graph={selectGraph} />
                {sending && <ChangesForm space={graphspace} graph={sending} onClose={() => setSending(null)} />}
                <ClearGraphConfirmModal
                    open={Boolean(clearSelection)}
                    deletes={clearSelection?.deletes}
                    graphspace={graphspace}
                    graph={clearSelection?.graph || ''}
                    title={clearSelection?.title}
                    onCancel={handleClearCancel}
                    onSuccess={handleClearSuccess}
                    onConfirm={handleClearConfirm}
                />
            </div>
        </Spin>
    );
};

export default Graph;
