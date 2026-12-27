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

import {useCallback, useContext} from 'react';
import {useTranslation} from 'react-i18next';
import {Button, Card, Drawer, Form, Radio} from 'antd';
import GraphAnalysisContext from '../../../Context';
import useLabels from '../../../../customHook/graph/useLabels';
import Condition from './Condition';
import {readRules} from './config';
import style from './index.module.scss';

const EMPTY = {type: 'vertex', rule: 'eq'};

const Filter = ({open, onCancel, onChange}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const {graphSpace, graph} = useContext(GraphAnalysisContext);
    const {data: labels} = useLabels(graphSpace, graph);
    const apply = useCallback(values => onChange(readRules(values, labels)), [labels, onChange]);
    const clear = useCallback(() => {
        form.resetFields();
        onChange(readRules({conditions: []}));
    }, [form, onChange]);

    return (
        <Drawer
            title={t('analysis.canvas.filter_drawer.heading')}
            open={open}
            onClose={onCancel}
            footer={(
                <div className={style.buttons}>
                    <Button onClick={clear}>{t('analysis.canvas.filter_drawer.clear')}</Button>
                    <Button type='primary' onClick={form.submit}>{t('analysis.canvas.filter')}</Button>
                </div>
            )}
        >
            <Form form={form} layout='vertical' onFinish={apply} initialValues={{logic: 'and', conditions: [EMPTY]}}>
                <Form.Item name='logic'>
                    <Radio.Group options={['and', 'or'].map(value => ({value, label: t(`analysis.canvas.filter_drawer.logic_${value}`)}))} />
                </Form.Item>
                <Form.List name='conditions'>
                    {(fields, {add, remove}) => (
                        <>
                            {fields.map(({key, name}) => (
                                <Card key={key} size='small' className={style.card}>
                                    <Condition name={name} labels={labels} onRemove={() => remove(name)} />
                                </Card>
                            ))}
                            <Button type='dashed' block onClick={() => add(EMPTY)}>{t('analysis.canvas.filter_drawer.add_expression')}</Button>
                        </>
                    )}
                </Form.List>
            </Form>
        </Drawer>
    );
};

export default Filter;
