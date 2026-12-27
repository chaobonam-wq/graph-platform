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

import {useCallback, useEffect, useState, useContext, useRef, useId} from 'react';
import {Drawer, Select, Input, Button, message, Form} from 'antd';
import {useTranslation} from 'react-i18next';
import GraphAnalysisContext from '../../Context';
import * as rules from '../../../utils/form/rules';
import _ from 'lodash';
import PropertyFields from '../PropertyFields';
import * as api from '../../../api';
import {byLabel} from '../../../utils/query/search';

const DynamicAddNode = props => {
    const {
        open,
        onCancel,
        onOK,
        drawerInfo: vertexLists = [],
    } = props;

    const {t} = useTranslation();
    const formId = useId();
    const {graphSpace: currentGraphSpace, graph: currentGraph} = useContext(GraphAnalysisContext);
    const [form] = Form.useForm();
    const generation = useRef(0);
    const liveScope = useRef(null);
    liveScope.current = {currentGraph, currentGraphSpace, open};
    const [pending, setPending] = useState(false);
    const submitting = useRef(false);
    useEffect(() => {
        generation.current += 1;
        submitting.current = false;
        setPending(false);
        setSelectedVertexLabel(undefined);
        if (open) form.resetFields();
        return () => { generation.current += 1; };
    }, [currentGraph, currentGraphSpace, open, form]);

    const [selectedVertexLabel, setSelectedVertexLabel] = useState();

    const shouldRevealId = selectedVertexLabel
    && selectedVertexLabel.id_strategy !== 'PRIMARY_KEY'
    && selectedVertexLabel.id_strategy !== 'AUTOMATIC';

    const finishClose = useCallback(
        ({writeCompleted = false} = {}) => {
            generation.current += 1;
            // A completed write stays locked until the owner closes/reopens
            // this drawer, even if applying it to the local canvas failed.
            if (!writeCompleted) {
                submitting.current = false;
                setPending(false);
            }
            setSelectedVertexLabel();
            form.resetFields();
            return onCancel?.();
        },
        [form, onCancel]
    );

    const onDrawerClose = useCallback(() => {
        // Closing a drawer does not undo a submitted server write. Keep its
        // completion callback attached until success or failure is known.
        if (!submitting.current) return finishClose();
    }, [finishClose]);

    const onAddNode = useCallback(async () => {
        if (!open || submitting.current) return;
        const token = generation.current;
        const owner = liveScope.current;
        const current = () => token === generation.current
            && Object.keys(owner).every(key => owner[key] === liveScope.current[key]);
        submitting.current = true;
        setPending(true);
        try {
            const values = await form.validateFields();
            if (!current()) return;
            const params = {properties: values.properties || {}, ...values};
            const response = await api.analysis.addGraphNode(currentGraphSpace, currentGraph, params);
            if (!current()) return;
            if (response.status === 200) {
                try {
                    const result = await onOK?.(response.data);
                    if (result && typeof result === 'object' && 'status' in result && result.status !== 'applied') {
                        throw new Error('Canvas update was not applied');
                    }
                }
                catch {
                    if (current()) {
                        message.warning(t('analysis.canvas.dynamic_add.sync_failed'));
                        await finishClose({writeCompleted: true});
                    }
                    return;
                }
                if (!current()) return;
                message.success(t('analysis.canvas.dynamic_add.add_success'));
                await finishClose({writeCompleted: true});
            }
            else if (!response.message) message.error(t('analysis.canvas.dynamic_add.save_failed'));
        }
        catch (error) {
            if (current() && !error?.errorFields) message.error(t('analysis.canvas.dynamic_add.save_failed'));
        }
        finally {
            if (current()) { submitting.current = false; setPending(false); }
        }
    }, [currentGraph, currentGraphSpace, form, finishClose, onOK, open, t]);

    const onVertexTypeChange = useCallback(
        value => {
            const selectedVertexLabel = _.find(vertexLists, item => {
                return item.name === value;
            });
            setSelectedVertexLabel({...selectedVertexLabel});
            form.resetFields();
            form.setFieldValue('label', value);
        },
        [form, vertexLists]
    );

    const validateIdField = useCallback(
        idStrategy => {
            let idRules;
            switch (idStrategy) {
                case 'CUSTOMIZE_NUMBER':
                    idRules = [rules.required(t('analysis.canvas.dynamic_add.required')), rules.isInt()];
                    break;
                case 'CUSTOMIZE_UUID':
                    idRules = [rules.required(t('analysis.canvas.dynamic_add.required')), rules.isUUID()];
                    break;
                case 'CUSTOMIZE_STRING':
                    idRules = [rules.required(t('analysis.canvas.dynamic_add.required'))];
                    break;
            }
            return idRules;
        },
        [t]
    );

    const names = selectedVertexLabel?.primary_keys?.join(' + ');
    const idNote = {
        PRIMARY_KEY: t('analysis.canvas.dynamic_add.id_from', {names}),
        AUTOMATIC: t('analysis.canvas.dynamic_add.id_automatic'),
    }[selectedVertexLabel?.id_strategy];

    return (
        <Drawer
            title={t('analysis.canvas.dynamic_add.add_vertex')}
            onClose={onDrawerClose}
            closable={{disabled: pending}}
            mask={{closable: !pending}}
            keyboard={!pending}
            open={open}
            footer={[
                <Button
                    type="primary"
                    size="medium"
                    onClick={onAddNode}
                    loading={pending}
                    disabled={pending}
                    aria-label={t('analysis.canvas.dynamic_add.add')}
                    key="add"
                >
                    {t('analysis.canvas.dynamic_add.add')}
                </Button>,
                <Button
                    size="medium"
                    onClick={onDrawerClose}
                    disabled={pending}
                    key="close"
                >
                    {t('analysis.canvas.dynamic_add.cancel')}
                </Button>,
            ]}
        >
            <Form
                name={`add-vertex-${formId}`}
                form={form}
                disabled={pending}
                layout='vertical'
            >
                <Form.Item
                    name='label'
                    label={t('analysis.canvas.dynamic_add.vertex_type')}
                    extra={idNote}
                    rules={[rules.required(t('analysis.canvas.dynamic_add.required'))]}
                >
                    <Select
                        showSearch={byLabel}
                        size="medium"
                        trigger="click"
                        placeholder={t('analysis.canvas.dynamic_add.select_vertex_type')}
                        options={vertexLists.map(
                            ({name}) => {
                                return {
                                    label: name,
                                    value: name,
                                };
                            }
                        )}
                        onChange={onVertexTypeChange}
                    />
                </Form.Item>
                {selectedVertexLabel && (
                    <>
                        {shouldRevealId && (
                            <Form.Item
                                label={t('analysis.canvas.dynamic_add.id_value')}
                                name='id'
                                rules={validateIdField(selectedVertexLabel.id_strategy)}
                            >
                                <Input placeholder={t('analysis.canvas.dynamic_add.id_placeholder')} />
                            </Form.Item>
                        )}
                        <PropertyFields properties={selectedVertexLabel.properties ?? []} base={['properties']} />
                    </>
                )
                }
            </Form>
        </Drawer>
    );
};

export default DynamicAddNode;
