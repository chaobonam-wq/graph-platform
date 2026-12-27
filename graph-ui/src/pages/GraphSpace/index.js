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
    Alert,
    Card,
    Table,
    Space,
    Row,
    Col,
    Button,
    Input,
    Segmented,
    DatePicker,
    Empty,
    message,
    Modal,
    Pagination,
    Spin,
} from 'antd';
import {PlusOutlined} from '@ant-design/icons';
import {useState, useEffect, useCallback, useRef} from 'react';
import {useTranslation} from 'react-i18next';
import {EditLayer} from './EditLayer';
import {Link} from 'react-router-dom';
import GraphSpaceCard from './Card';
import style from './index.module.scss';
import * as api from '../../api/index';
import {useAuthContext} from '../../auth/AuthContext';
import {getSpaceDisplayName} from '../../utils/format/displayName';
import {reasonOf} from '../../utils/form/publicError';

const PAGE_ERROR_CONFIG = {suppressBusinessErrorToast: true};

const GraphSpaceRowAction = ({onAction, value, children}) => {
    const handleClick = useCallback(() => onAction(value), [onAction, value]);

    return <Button type='link' onClick={handleClick}>{children}</Button>;
};

const GraphSpace = () => {
    const [data, setData] = useState([]);
    const [detail, setDetail] = useState({});
    const [editLayer, setEditLayer] = useState(false);
    const [listType, setListType] = useState('image');
    const [refresh, setRefresh] = useState('false');
    const [dateData, setDateData] = useState('');
    const [graphspacename, setGraphspacename] = useState('');
    const [pagination, setPagination] = useState({total: 0, current: 1, pageSize: 11});
    const [loading, setLoading] = useState(false);
    const [listError, setListError] = useState(false);
    const listRequest = useRef(null);
    const {t} = useTranslation();
    const {context} = useAuthContext();
    const graphspaceActions = context?.actions?.graphspaces ?? [];
    const canCreateGraphspace = graphspaceActions.includes('create');
    const canUpdateGraphspace = graphspaceActions.includes('update');
    const canDeleteGraphspace = graphspaceActions.includes('delete');

    const handleCreate = useCallback(() => {
        setEditLayer(true);
        setDetail({});
    }, []);

    const handleCreateKeyDown = useCallback(event => {
        if (event.key === 'Enter' || event.key === ' ') {
            event.preventDefault();
            handleCreate();
        }
    }, [handleCreate]);

    const editGraphspace = useCallback(detail => {
        setDetail(detail);
        setEditLayer(true);
    }, []);

    const handleListType = useCallback(type => {
        setListType(type);
        setPagination(value => ({
            ...value,
            current: 1,
            pageSize: 11,
        }));
    }, []);

    const deleteGraphspace = useCallback(({name, nickname}) => {
        let deleting = false;
        const confirmation = Modal.confirm({
            title: t('graphspace.delete_confirm', {name: getSpaceDisplayName(name, nickname, t)}),
            content: t('graphspace.delete_content'),
            okText: t('common.action.delete'),
            okButtonProps: {danger: true},
            onOk: close => {
                if (deleting) {
                    return;
                }
                deleting = true;
                confirmation.update({
                    okButtonProps: {danger: true, loading: true, disabled: true},
                    cancelButtonProps: {disabled: true},
                    keyboard: false,
                });
                // The close callback keeps the dialog open without rejecting a
                // promise from Ant Design's click handler on an API failure.
                api.manage.delGraphSpace(name, PAGE_ERROR_CONFIG).then(res => {
                    if (res.status !== 200) {
                        message.error(reasonOf(res, t('common.msg.operation_failed')));
                        return;
                    }
                    message.success(t('common.msg.delete_success'));
                    setRefresh(value => !value);
                    close();
                }).catch(error => {
                    message.error(reasonOf(error, t('common.msg.operation_failed')));
                }).finally(() => {
                    deleting = false;
                    confirmation.update({
                        okButtonProps: {loading: false, disabled: false},
                        cancelButtonProps: {disabled: false},
                        keyboard: true,
                    });
                });
            },
        });
    }, [t]);

    const handlePage = useCallback(current => {
        setPagination(value => ({...value, current}));
    }, []);

    const handleTable = useCallback(pagination => {
        setPagination(pagination);
    }, []);

    const handleSearch = useCallback(value => {
        setGraphspacename(value);
        setPagination(value => ({...value, current: 1}));
        setRefresh(value => !value);
    }, []);

    const handleDatePickerChange = useCallback(day => {
        setDateData(day ? day.format('YYYY-MM-DD') : '');
        setPagination(value => ({...value, current: 1}));
        setRefresh(value => !value);
    }, []);

    const handleRefresh = useCallback(() => setRefresh(value => !value), []);

    const hideEditLayer = useCallback(() => {
        setEditLayer(false);
    }, []);

    const columns = [
        {
            title: t('graphspace.col.name'),
            render: row => (
                <>
                    <Link to={`/graphspace/${row.name}`}>
                        {getSpaceDisplayName(row.name, row.nickname, t)}
                    </Link>
                    {row.default && <span className={style.default}>{t('common.label.default')}</span>}
                </>
            ),
        },
        {
            title: t('graphspace.col.auth'),
            dataIndex: 'auth',
            width: 120,
            align: 'center',
            render: val => t(val ? 'graphspace.auth_yes' : 'graphspace.auth_no'),
        },
        {
            title: t('graphspace.col.description'),
            dataIndex: 'description',
            ellipsis: true,
            render: val => val == null || val === '' ? '--' : val,
        },
        {
            title: t('graphspace.form.max_graph'),
            dataIndex: 'max_graph_number',
            width: 150,
            align: 'center',
        },
        {
            title: t('graphspace.col.operation'),
            width: 280,
            align: 'center',
            render: row => {
                return (
                    <Space wrap>
                        {(canUpdateGraphspace || row.admin) && (
                            <GraphSpaceRowAction onAction={editGraphspace} value={row}>
                                {t('common.action.edit')}
                            </GraphSpaceRowAction>
                        )}
                        {!canDeleteGraphspace ? null : (row.default)
                            ? <span className={style.disable}>{t('common.action.delete')}</span>
                            : (
                                <GraphSpaceRowAction
                                    onAction={deleteGraphspace}
                                    value={row}
                                >
                                    {t('common.action.delete')}
                                </GraphSpaceRowAction>
                            )
                        }
                        <Link to={`/graphspace/${row.name}/schema`}>
                            {t('common.action.schema_manage')}
                        </Link>
                    </Space>
                );
            },
        },
    ];

    const {current, pageSize} = pagination;

    const loadGraphspaces = useCallback(async () => {
        const token = Symbol('graphspace-list');
        listRequest.current = token;
        setLoading(true);
        setListError(false);
        setData([]);
        try {
            const res = await api.manage.getGraphSpaceList({
                create_time: dateData,
                query: graphspacename,
                page_no: current,
                page_size: pageSize,
            }, PAGE_ERROR_CONFIG);
            if (listRequest.current !== token) {
                return;
            }
            if (res.status === 200) {
                const lastPage = Math.max(1, Math.ceil(res.data.total / pageSize));
                if (current > lastPage) {
                    setPagination(value => ({...value, total: res.data.total, current: lastPage}));
                    return;
                }
                setData(res.data.records);
                setPagination(value => ({...value, total: res.data.total}));
                return;
            }
            setListError(true);
        }
        catch {
            if (listRequest.current === token) {
                setListError(true);
            }
        }
        finally {
            if (listRequest.current === token) {
                setLoading(false);
            }
        }
    }, [current, dateData, graphspacename, pageSize]);

    useEffect(() => {
        loadGraphspaces();
        return () => {
            listRequest.current = null;
        };
    }, [refresh, listType, loadGraphspaces]);

    return (
        <>
            <PageHeader
                onBack={false}
                title={
                    <span data-testid='graphspace-page-title'>
                        {t('graphspace.title')}
                    </span>
                }
            >
                <p className={style.about}>{t('graphspace.about')}</p>
                <Row justify='space-between'>
                    <Col>
                        <Space>
                            {listType === 'list' && canCreateGraphspace
                                && !loading && !listError && (
                                <Button
                                    type='primary'
                                    icon={<PlusOutlined />}
                                    onClick={handleCreate}
                                    aria-label={t('graphspace.create')}
                                >
                                    {t('graphspace.create')}
                                </Button>
                            )}
                            <DatePicker placeholder={t('graph.created_on')} style={{width: 190}} onChange={handleDatePickerChange} />
                        </Space>
                    </Col>
                    <Col>
                        <Space>
                            <Segmented
                                aria-label={t('graphspace.view_mode')}
                                options={[
                                    {label: t('common.label.view_mode'), value: 'image'},
                                    {label: t('common.label.list_mode'), value: 'list'},
                                ]}
                                value={listType}
                                onChange={handleListType}
                            />
                            <Input.Search
                                placeholder={t('graphspace.search_placeholder')}
                                onSearch={handleSearch}
                                allowClear
                            />
                        </Space>
                    </Col>
                </Row>
            </PageHeader>

            <div className='container workbench-card'>
                {listError && (
                    <Alert
                        type='error'
                        showIcon
                        title={t('graphspace.load.unavailable')}
                        action={(
                            <Button size='small' onClick={loadGraphspaces}>
                                {t('graphspace.load.retry')}
                            </Button>
                        )}
                    />
                )}
                <Spin spinning={loading}>
                    {listType === 'image'
                        ? (
                            <>
                                <Row gutter={[10, 10]} justify='start'>
                                    {!loading && !listError && data.length === 0 && (
                                        <Col span={canCreateGraphspace ? 16 : 24}>
                                            <Empty
                                                description={t(graphspacename || dateData
                                                    ? 'graphspace.no_matches'
                                                    : 'graphspace.empty')}
                                            />
                                        </Col>
                                    )}
                                    {data.map(item => {
                                        return (
                                            <Col xs={24} lg={12} xxl={8} key={item.name}>
                                                <GraphSpaceCard
                                                    item={item}
                                                    deleteGraphspace={deleteGraphspace}
                                                    editGraphspace={editGraphspace}
                                                    canUpdate={canUpdateGraphspace}
                                                    canDelete={canDeleteGraphspace}
                                                />
                                            </Col>
                                        );
                                    })}
                                    {!loading && !listError && canCreateGraphspace && (
                                        <Col xs={24} lg={12} xxl={8} key='add'>
                                            <Card
                                                className={style.add_card}
                                                onClick={handleCreate}
                                                role='button'
                                                aria-label={t('graphspace.create')}
                                                tabIndex={0}
                                                onKeyDown={handleCreateKeyDown}
                                            >
                                                <Space>
                                                    <PlusOutlined />
                                                    {t('graphspace.create')}
                                                </Space>
                                            </Card>
                                        </Col>
                                    )}
                                </Row>
                                <br />
                                <Row justify='end'>
                                    <Col>
                                        <Pagination
                                            onChange={handlePage}
                                            total={pagination.total}
                                            pageSize={pagination.pageSize}
                                            current={pagination.current}
                                            showSizeChanger={false}
                                            hideOnSinglePage
                                        />
                                    </Col>
                                </Row>
                            </>
                        ) : (
                            <>
                                <Table
                                    columns={columns}
                                    dataSource={data}
                                    rowKey='name'
                                    pagination={pagination}
                                    onChange={handleTable}
                                    locale={{emptyText: loading || listError ? null : (
                                        <Empty description={t(graphspacename || dateData
                                            ? 'graphspace.no_matches' : 'graphspace.empty')}
                                        />
                                    )}}
                                />
                            </>
                        )
                    }
                </Spin>
                <EditLayer
                    visible={editLayer}
                    onCancel={hideEditLayer}
                    detail={detail}
                    refresh={handleRefresh}
                />
            </div>
        </>
    );
};

export default GraphSpace;
