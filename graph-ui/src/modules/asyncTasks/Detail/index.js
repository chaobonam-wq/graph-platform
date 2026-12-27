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

import {useState, useCallback, useContext, useEffect} from 'react';
import {Link} from 'react-router-dom';
import {Table, Tag, Spin, message, Button, Typography, Modal} from 'antd';
import GraphAnalysisContext from '../../Context';
import {CloseOutlined} from '@ant-design/icons';
import * as api from '../../../api/index';
import {took} from '../../../utils/format/units';
import {
    Async_Task_Type,
    Async_Taskt_Status,
    Filter_Task_Status,
    Status_Color,
    getTranslatedAsyncTaskConstants,
} from '../../../utils/config/constants';
import {intersection, size} from 'lodash';
import {format} from 'date-fns';
import {useTranslation} from 'react-i18next';
import {AsyncTaskResultContent} from '../Result';
import {displayTaskIdentity, displayTaskName} from '../taskIdentity';
import {writeExactTime} from '../../../utils/format/moment';
import c from './index.module.scss';
const {Paragraph} = Typography;

const {FAILED, SUCCESS, DELETING, CANCELLING} = Async_Taskt_Status;

const TaskAction = ({onAction, args, children, ...buttonProps}) => {
    const handleClick = useCallback(() => onAction(...args), [args, onAction]);

    return (
        <Button
            type='link'
            className={c.action}
            onClick={handleClick}
            {...buttonProps}
        >
            {children}
        </Button>
    );
};

/** Kết quả của những việc này nằm ở màn hình khác. */
const RESULT_PAGES = {
    import: () => '/task',
    document: () => '/documents',
    extract: () => '/proposals',
    backup: () => '/operations/backups',
    algorithm: (graphSpace, graph, id) => `/algorithms/${graphSpace}/${graph}?engine=olap&task=${id}`,
};

/** Kết quả của những việc này là câu trả lời, xem được ngay trong bảng. */
const QUERY_TYPES = ['gremlin', 'cypher'];

const AsyncTaskDetail = props => {
    const {t, i18n} = useTranslation();
    const {
        page,
        pageSize,
        onPageChange,
        getAsynTaskList,
        asyncManageTaskData,
        loading,
    } = props;

    const {graphSpace: currentGraphSpace, graph: currentGraph} = useContext(GraphAnalysisContext);
    const {records: asyncManageTaskDataRecords, total: asyncManageTaskDataTotal} = asyncManageTaskData || {};
    const [selectedRowKeys, setSelectedRowKeys] = useState([]);
    const [expandedTaskId, setExpandedTaskId] = useState();
    const {
        taskTypeNames,
        taskStatusNames,
        taskManipulations,
    } = getTranslatedAsyncTaskConstants(t);

    const onSelectChange = (rowKey, _selectedRows) => {
        setSelectedRowKeys(rowKey);
    };

    const rowSelection = {
        selectedRowKeys,
        onChange: onSelectChange,
        getCheckboxProps: record => {
            const checkboxProps = ['new', 'scheduling', 'scheduled', 'queued', 'running', 'restoring', 'deleting'];
            return {
                disabled: checkboxProps.includes(record.task_status),
                task_status: record.task_status,
            };

        },
    };

    const currentSelectedRowKeys = intersection(
        selectedRowKeys,
        asyncManageTaskDataRecords?.map(({id}) => id)
    );

    const onRefresh = useCallback(() => {
        getAsynTaskList();
    }, [getAsynTaskList]);

    const renderTaskTypeFilters = () => {
        const res = [];
        const keys = Object.keys(Async_Task_Type);
        for (let i = 0; i < keys.length; i++) {
            const item = keys[i];
            const text = taskTypeNames[item] || item;
            res.push({text, value: item});
        }
        return res;
    };

    const renderTaskStatusFilters = () => {
        const res = [];
        const keys = Object.keys(Filter_Task_Status);
        for (let i = 0; i < keys.length; i++) {
            const item = keys[i];
            res.push({text: taskStatusNames[item] || item, value: item});
        }
        return res;
    };

    const toggleResult = useCallback(taskId => {
        setExpandedTaskId(current => (
            current === taskId ? undefined : taskId
        ));
    }, []);

    useEffect(() => {
        setExpandedTaskId(undefined);
    }, [currentGraph, currentGraphSpace, page, pageSize]);

    useEffect(() => {
        if (expandedTaskId === undefined) {
            return;
        }
        const stillVisible = asyncManageTaskDataRecords?.some(
            task => task.id === expandedTaskId
        );
        if (!stillVisible) {
            setExpandedTaskId(undefined);
        }
    }, [asyncManageTaskDataRecords, expandedTaskId]);

    const deleteTaskByIds = useCallback(
        taskIdArr => {
            const parmas  = {ids: taskIdArr};
            api.analysis.deleteAsyncTask(currentGraphSpace, currentGraph, parmas)
                .then(res => {
                    const {status, message: errMsg} = res;
                    if (status === 200) {
                        onRefresh();
                    }
                    else {
                        !errMsg && message.error(t('analysis.async_task.delete_failed'));
                    }
                });
        }, [currentGraph, currentGraphSpace, onRefresh, t]);

    const abortAsyncTaskById = useCallback(
        async taskId => {
            const response  = await api.analysis.abortAsyncTask(currentGraphSpace, currentGraph, taskId);
            const {status, message: abortAsyncTaskMessage} = response || {};
            if (status === 200) {
                onRefresh();
            }
            else {
                !abortAsyncTaskMessage && message.error(t('analysis.async_task.abort_failed'));
            }
        }, [currentGraphSpace, currentGraph, onRefresh, t]);

    const onAbortTaskHandler = useCallback(taskId => {
        abortAsyncTaskById(taskId);
    }, [abortAsyncTaskById]);

    const onDeleteConfirm = useCallback(id => {
        Modal.confirm({
            title: t('analysis.async_task.delete_confirm_title'),
            content: t('analysis.async_task.delete_confirm_content'),
            okText: t('analysis.async_task.action.delete'),
            okButtonProps: {danger: true},
            cancelText: t('common.action.cancel'),
            onOk: () => deleteTaskByIds([id]),
        });
    }, [deleteTaskByIds, t]);

    const onMassDeleteConfirm = useCallback(() => {
        Modal.confirm({
            title: t('analysis.async_task.batch_delete_title'),
            content: t('analysis.async_task.batch_delete_content'),
            okText: t('analysis.async_task.action.delete'),
            okButtonProps: {danger: true},
            cancelText: t('common.action.cancel'),
            onOk: () => deleteTaskByIds(currentSelectedRowKeys),
        });
    }, [currentSelectedRowKeys, deleteTaskByIds, t]);

    const clearSelectedRowKeys = useCallback(() => {
        setSelectedRowKeys([]);
    }, []);

    const columns = [
        {
            title: t('analysis.async_task.column.task_id'),
            dataIndex: 'id',
            fixed: 'left',
            width: 95,
            render: id => displayTaskIdentity(id),
        },
        {
            title: t('analysis.async_task.column.task_name'),
            dataIndex: 'task_name',
            render: (_name, rowData) => {
                const name = displayTaskName(rowData, t);
                return (
                    <Paragraph className={c.taskName} ellipsis={{rows: 2, tooltip: name}}>
                        {name}
                    </Paragraph>
                );
            },
        },
        {
            title: t('analysis.async_task.column.task_type'),
            dataIndex: 'task_type',
            width: 150,
            filters: renderTaskTypeFilters(),
            filterMultiple: false,
            render: (task_type, _rowData, _index) => {
                return (<>{taskTypeNames[task_type] || task_type}</>);
            },
        },
        {
            title: t('analysis.async_task.column.create_time'),
            dataIndex: 'task_create',
            width: 165,
            render: (task_create, _rowData, _index) => {
                return task_create ? writeExactTime(format(new Date(task_create), 'yyyy-MM-dd HH:mm:ss')) : '--';
            },
        },
        {
            title: t('analysis.async_task.column.duration'),
            dataIndex: 'task_progress',
            width: 95,
            render: (task_progress, rowData, _index) => {
                const {task_update, task_create} = rowData;
                return <div style={{whiteSpace: 'nowrap'}}>{took(task_update - task_create, t, i18n.language)}</div>;
            },
        },
        {
            title: t('analysis.async_task.column.status'),
            dataIndex: 'task_status',
            width: 115,
            filterMultiple: false,
            filters: renderTaskStatusFilters(),
            render: (task_status, _rowData, _index) => {
                return (
                    <Tag color={Status_Color[task_status]}>
                        {taskStatusNames[task_status] || task_status}
                    </Tag>
                );
            },
        },
        {
            title: t('analysis.async_task.column.action'),
            dataIndex: 'manipulation',
            width: 155,
            fixed: 'right',
            render: (result, rowData, _index) => {
                const {'task_status': status, 'task_type': type, id: taskId}  = rowData;
                const isAllowCheckRes = status === SUCCESS && QUERY_TYPES.includes(type);
                const isResultExpanded = expandedTaskId === taskId;
                const allowAbortStatusArr = ['new', 'scheduling', 'scheduled', 'queued', 'running', 'restoring'];
                const isAllowAbort = allowAbortStatusArr.includes(status);
                const {
                    'check_reason': reason,
                    'check_result': resultText,
                    'delete': delText,
                    abort,
                    aborting,
                } = taskManipulations;
                return (
                    <div style={{whiteSpace: 'nowrap'}}>
                        {status === FAILED && (
                            <TaskAction
                                onAction={toggleResult}
                                args={[taskId]}
                                aria-expanded={isResultExpanded}
                                aria-controls={`async-task-result-${taskId}`}
                            >
                                {reason}
                            </TaskAction>

                        )}
                        {status === SUCCESS && RESULT_PAGES[type] && (
                            <Link className={c.resultLink}
                                to={RESULT_PAGES[type](currentGraphSpace, currentGraph, taskId)}
                            >
                                {resultText}
                            </Link>
                        )}
                        {isAllowCheckRes && (
                            <TaskAction
                                onAction={toggleResult}
                                args={[taskId]}
                                aria-expanded={isResultExpanded}
                                aria-controls={`async-task-result-${taskId}`}
                            >
                                {isResultExpanded
                                    ? t('analysis.async_task.action.collapse_result')
                                    : resultText}
                            </TaskAction>
                        )}
                        {!isAllowAbort && (
                            status === DELETING
                                ? <Spin type="strong" />
                                : (
                                    <TaskAction onAction={onDeleteConfirm} args={[taskId]}>
                                        {delText}
                                    </TaskAction>
                                )
                        )}
                        {isAllowAbort && (
                            <TaskAction onAction={onAbortTaskHandler} args={[taskId]}>
                                {abort}
                            </TaskAction>
                        )}
                        {status === CANCELLING && (
                            <div><span style={{margin: '10px'}}>{aborting}</span></div>
                        )}
                    </div>
                );
            },
        },
    ];

    return (
        <div className={c.gremlinAsyncTaskDetail}>
            {size(currentSelectedRowKeys) !== 0 && (
                <div className={c.massDelete}>
                    <div className={c.left}>
                        <span style={{marginRight: '12px'}}>
                            {t('analysis.async_task.selected_count', {count: size(currentSelectedRowKeys)})}
                        </span>
                        <Button onClick={onMassDeleteConfirm}>
                            {t('analysis.async_task.batch_delete')}
                        </Button>
                    </div>
                    <Button
                        type='text'
                        className={c.clearSelection}
                        aria-label={t('analysis.async_task.clear_selection')}
                        title={t('analysis.async_task.clear_selection')}
                        icon={<CloseOutlined />}
                        onClick={clearSelectedRowKeys}
                    />
                </div>
            )}
            <Table
                rowKey='id'
                scroll={{x: 1000}}
                rowSelection={rowSelection}
                columns={columns}
                dataSource={asyncManageTaskDataRecords}
                onChange={onPageChange}
                expandable={{
                    expandedRowKeys: expandedTaskId === undefined
                        ? [] : [expandedTaskId],
                    onExpand: (expanded, rowData) => {
                        setExpandedTaskId(expanded ? rowData.id : undefined);
                    },
                    rowExpandable: rowData => {
                        return rowData.task_status === FAILED
                               || (rowData.task_status === SUCCESS
                                   && QUERY_TYPES.includes(rowData.task_type));
                    },
                    expandedRowRender: rowData => (
                        <div
                            id={`async-task-result-${rowData.id}`}
                            className={c.inlineResult}
                        >
                            <div className={c.inlineResultHeader}>
                                <strong>
                                    {t(rowData.task_status === FAILED
                                        ? 'analysis.async_task.result_failure_title'
                                        : 'analysis.async_task.result_title')}
                                </strong>
                                <Link to={`/asyncTasks/result/${currentGraphSpace}/${currentGraph}/${rowData.id}`}>
                                    {t(rowData.task_status === FAILED
                                        ? 'analysis.async_task.result_open_error'
                                        : 'analysis.async_task.result_open_full')}
                                </Link>
                            </div>
                            <AsyncTaskResultContent
                                compact
                                graphspace={currentGraphSpace}
                                graph={currentGraph}
                                taskId={rowData.id}
                            />
                        </div>
                    ),
                }}
                pagination={{
                    position: ['bottomRight'],
                    total: asyncManageTaskDataTotal,
                    showSizeChanger: asyncManageTaskDataTotal > 10,
                    current: page,
                    pageSize: pageSize,
                }}
                loading={loading}
            />
        </div>
    );
};

export default AsyncTaskDetail;
