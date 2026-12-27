/*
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

import {useCallback, useState} from 'react';
import {useTranslation} from 'react-i18next';
import {Button, Tabs} from 'antd';
import AlgorithmSearch from '../../AlgorithmSearch';
import AlgorithmForms from '../AlgorithmForms';
import {OLAP_GROUPS, OLTP_GROUPS} from '../algorithms';
import {clearPersistedAlgorithmForms} from '../algorithmFormPersistence';
import c from './index.module.scss';

const GROUPS = {oltp: OLTP_GROUPS, olap: OLAP_GROUPS};

/**
 * Cột bên trái: chọn cách chạy, tìm thuật toán và nhập tham số.
 *
 * @param reopened lần chạy cũ vừa được mở lại: tên thuật toán có khung cần mở sẵn
 */
const AlgorithmFormHome = ({engine, onEngineChange, schema, currentAlgorithm, reopened, onRun, graphSpace, graph}) => {
    const {t} = useTranslation();
    const [search, setSearch] = useState('');
    const [formVersion, setFormVersion] = useState(0);

    const resetParameters = useCallback(() => {
        clearPersistedAlgorithmForms(graphSpace, graph);
        setFormVersion(value => value + 1);
    }, [graph, graphSpace]);

    return (
        <div className={c.algorithmSidebar}>
            <Tabs className={c.engineTabs} activeKey={engine} onChange={onEngineChange} items={Object.keys(GROUPS).map(key => ({
                key, label: t(`analysis.algorithm.${key}.tab`),
            }))} />
            <div className={c.searchBar}>
                <AlgorithmSearch onSearch={setSearch} disabled={!graphSpace || !graph} />
                <Button type='link' onClick={resetParameters}>{t('analysis.algorithm.reset_parameters')}</Button>
            </div>
            <AlgorithmForms key={`${engine}-${formVersion}`} opened={reopened} engine={engine} groups={GROUPS[engine]} search={search} schema={schema}
                current={currentAlgorithm} onRun={onRun} />
        </div>
    );
};

export default AlgorithmFormHome;
