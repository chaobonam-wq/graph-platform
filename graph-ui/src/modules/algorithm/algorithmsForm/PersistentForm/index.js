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

import {useCallback, useContext, useEffect} from 'react';
import {Form as AntForm} from 'antd';
import GraphAnalysisContext from '../../../Context';
import {AlgorithmPersistenceContext, algorithmFormStorageKey} from '../algorithmFormPersistence';

const readPersistedValues = key => {
    try {
        const value = JSON.parse(window.localStorage.getItem(key));
        return value && typeof value === 'object' ? value : null;
    }
    catch {
        return null;
    }
};

/** Khung nhập nhớ những gì đã gõ cho từng đồ thị và từng thuật toán, và chạy được bằng Ctrl + Enter. */
const PersistentForm = ({form, isDisabled = false, isRunning = false, ...formProps}) => {
    const {graphSpace, graph} = useContext(GraphAnalysisContext);
    const algorithm = useContext(AlgorithmPersistenceContext);
    const storageKey = algorithmFormStorageKey(graphSpace, graph, algorithm);

    useEffect(() => {
        form.resetFields();
        const values = readPersistedValues(storageKey);
        if (values) form.setFieldsValue(values);
    }, [form, storageKey]);

    const handleValuesChange = useCallback((changed, values) => {
        try {
            window.localStorage.setItem(storageKey, JSON.stringify(values));
        }
        catch {
            // Trình duyệt không cho lưu thì vẫn nhập được bình thường.
        }
    }, [storageKey]);

    const handleKeyDown = useCallback(event => {
        if (event.key !== 'Enter' || !event.metaKey && !event.ctrlKey || event.altKey || event.shiftKey
            || event.nativeEvent?.isComposing || event.repeat || isDisabled || isRunning) {
            return;
        }
        event.preventDefault();
        form.submit();
    }, [form, isDisabled, isRunning]);

    return <AntForm {...formProps} form={form} onKeyDown={handleKeyDown} onValuesChange={handleValuesChange} />;
};

PersistentForm.Item = AntForm.Item;
PersistentForm.List = AntForm.List;
PersistentForm.useForm = AntForm.useForm;

export default PersistentForm;
