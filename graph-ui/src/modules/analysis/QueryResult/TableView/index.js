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

import React, {useCallback, useMemo} from 'react';
import {useTranslation} from 'react-i18next';
import {Alert, Table} from 'antd';
import GraphStatusView from '../../../component/GraphStatusView';
import TaskNavigateView from '../../../component/TaskNavigateView';
import {GRAPH_STATUS} from '../../../../utils/config/constants';
import _ from 'lodash';
import c from './index.module.scss';
import {getQueryResultStandbyMessage} from '../Home/utils';
import Cell from './Cell';
import {isElement, renderTableCell} from './cellText';

const {
    STANDBY,
    LOADING,
    SUCCESS,
    FAILED,
    UPLOAD_FAILED,
} = GRAPH_STATUS;

// One vertex can appear in many rows, so its id cannot identify a row. The position can: rows never change place.
export function tableRowKeys(rows) {
    return new Map((rows ?? []).map((row, index) => [row, index]));
}

export const LARGE_TABLE_RESULT_THRESHOLD = 200;

export function isLargeTableResult(rows) {
    return Array.isArray(rows) && rows.length >= LARGE_TABLE_RESULT_THRESHOLD;
}

// A query that returns whole vertices in its only column becomes one column for each property,
// the same table that Gremlin gives. JSON in a cell is for programs, not for readers.
export const spreadElements = table => {
    const {header, rows} = table ?? {};
    if (header?.length !== 1 || !rows?.length || !rows.every(row => isElement(row[header[0]]))) {
        return table;
    }
    const elements = rows.map(row => row[header[0]]);
    const own = elements.some(item => 'source' in item) ? ['id', 'label', 'source', 'target'] : ['id', 'label'];
    const names = [...new Set(elements.flatMap(item => Object.keys(item.properties)))]
        .filter(name => !own.includes(name));
    return {...table, header: [...own, ...names],
        rows: elements.map(item => ({...item.properties, ...Object.fromEntries(own.map(name => [name, item[name]]))}))};
};

/** Một dòng mà nhiều cột hơn thế này thì phải kéo ngang mới xem hết, dựng dọc lại thì đọc một mạch. */
const WIDEST_ROW = 6;
const ITEM = '~item';
const VALUE = '~value';

export const standUp = table => {
    const {header, rows} = table ?? {};
    if (rows?.length !== 1 || !(header?.length > WIDEST_ROW)) {
        return table;
    }
    return {...table, header: [ITEM, VALUE], rows: header.map(name => ({[ITEM]: name, [VALUE]: rows[0][name]}))};
};

const compareCells = (first, second) => {
    if (typeof first === 'number' && typeof second === 'number') {
        return first - second;
    }
    return renderTableCell(first).localeCompare(renderTableCell(second), 'vi', {numeric: true});
};

const TableView = props => {
    const {t} = useTranslation();
    const {
        queryResultTable: sourceTable,
        queryStatus,
        isQueryMode,
        queryMessage,
        asyncTaskId,
        vertexLabels,
    } = props;

    const wideTable = useMemo(() => spreadElements(sourceTable), [sourceTable]);
    const queryResultTable = useMemo(() => standUp(wideTable), [wideTable]);
    const rowKeys = useMemo(() => tableRowKeys(queryResultTable?.rows), [queryResultTable?.rows]);
    const getRowKey = useCallback(row => rowKeys.get(row), [rowKeys]);
    // Rows of whole vertices or edges start with these two; a property may have the same name elsewhere.
    const elements = wideTable.header?.[0] === 'id' && wideTable.header[1] === 'label';
    const elementTitles = elements ? {
        id: 'ID',
        label: t('analysis.query_result.type_column'),
        source: t('analysis.query_result.from_column'),
        target: t('analysis.query_result.to_column'),
    } : {};
    // Global algorithms store their results in properties such as ~pagerank.
    const titleOf = name => elementTitles[name] || (name.startsWith('~')
        ? t(`analysis.algorithm.olap.name.${name.slice(1)}`, name) : name);
    const upright = queryResultTable !== wideTable;
    const tableColums = upright ? [
        {title: t('analysis.query_result.item_column'), dataIndex: ITEM, width: 240, render: titleOf,
            sorter: (first, second) => compareCells(titleOf(first[ITEM]), titleOf(second[ITEM]))},
        {title: t('analysis.query_result.value_column'), dataIndex: VALUE,
            sorter: (first, second) => compareCells(first[VALUE], second[VALUE]),
            render: (value, row) => <Cell name={row[ITEM]} value={value} labels={vertexLabels} />},
    ] : queryResultTable.header?.map(title => ({
        title: titleOf(title),
        dataIndex: title,
        sorter: (first, second) => compareCells(first[title], second[title]),
        render: value => <Cell name={title} value={value} labels={vertexLabels} />,
    }));

    const statusMessage = useMemo(
        () => ({
            [STANDBY]: getQueryResultStandbyMessage(t, isQueryMode),
            [LOADING]: isQueryMode
                ? t('analysis.query_result.loading')
                : t('analysis.query_result.submitting_task'),
            [FAILED]: queryMessage || t('analysis.query_result.submit_failed'),
            [UPLOAD_FAILED]: queryMessage || t('analysis.query_result.import_failed'),
        }),
        [isQueryMode, queryMessage, t]
    );

    const renderSuccessView = () => {
        if (isQueryMode) {
            if (_.isNull(queryResultTable?.rows)) {
                return (
                    <GraphStatusView status={SUCCESS} message={t('analysis.query_result.no_table_result')} />
                );
            }
            return (
                <div className={c.tableWrapper}>
                    {isLargeTableResult(queryResultTable?.rows) && (
                        <Alert
                            className={c.largeResultNotice}
                            showIcon
                            type="info"
                            title={t('analysis.query_result.large_table_title', {
                                count: queryResultTable.rows.length,
                            })}
                            description={t('analysis.query_result.large_table_description')}
                        />
                    )}
                    <Table
                        rowKey={getRowKey}
                        dataSource={queryResultTable?.rows || []}
                        columns={tableColums}
                        // Otherwise a property named "children" would be taken for nested rows.
                        expandable={{childrenColumnName: '~children'}}
                        pagination={{
                            position: ['bottomCenter'],
                            showTotal: total => t('analysis.query_result.total_rows', {total}),
                        }}
                        scroll={{
                            x: 'max-content',
                            y: 'calc(var(--analysis-result-height, 100vh) - 120px)',
                        }}
                    />
                </div>
            );

        }
        return <TaskNavigateView message={t('analysis.query_result.submit_success')} taskId={asyncTaskId} />;
    };

    const renderJsonView = () => {
        if (queryStatus === SUCCESS) {
            return renderSuccessView();
        }
        return <GraphStatusView status={queryStatus} message={statusMessage[queryStatus]} />;
    };


    return (
        renderJsonView()
    );
};

export default React.memo(TableView);
