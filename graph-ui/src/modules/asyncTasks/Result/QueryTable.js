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

import {useState} from 'react';
import {Alert, Button} from 'antd';
import {useTranslation} from 'react-i18next';
import JsonViewer from '../../../components/JsonViewer';
import {GRAPH_STATUS} from '../../../utils/config/constants';
import TableView from '../../analysis/QueryResult/TableView';

const isRow = item => item !== null && typeof item === 'object' && !Array.isArray(item);
const isElement = item => 'id' in item && 'label' in item && 'properties' in item;

/** Câu trả lời của máy chủ thành bảng: mỗi mục một dòng. Mục là bảng tra thì mỗi khóa một cột. */
export const toTable = (items, title) => {
    if (items.length && items.every(item => isRow(item) && !isElement(item))) {
        return {header: [...new Set(items.flatMap(Object.keys))], rows: items};
    }
    return {header: [title], rows: items.map(item => ({[title]: item}))};
};

const QueryTable = ({answer}) => {
    const {t} = useTranslation();
    const [raw, setRaw] = useState(false);

    return (
        <>
            {answer.truncated && (
                <Alert showIcon type='warning' title={t('analysis.async_task.truncated', {count: answer.count})} />
            )}
            <Button type='link' size='small' style={{padding: 0}} onClick={() => setRaw(!raw)}>
                {t(raw ? 'analysis.async_task.as_table' : 'analysis.async_task.as_json')}
            </Button>
            {raw ? <JsonViewer value={answer} /> : (
                <TableView isQueryMode queryStatus={GRAPH_STATUS.SUCCESS}
                    queryResultTable={toTable(answer.data, t('analysis.async_task.answer'))} />
            )}
        </>
    );
};

export default QueryTable;
