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

import {useState, useCallback, useEffect, useContext, useRef, useId} from 'react';
import {Drawer, Button, message, Form, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import GraphAnalysisContext from '../../Context';
import * as api from '../../../api/index';
import VertexInput from '../../../components/VertexInput';
import {nameOf} from '../../../utils/graph/vertexText';
import PropertyFields from '../PropertyFields';
import {byLabel} from '../../../utils/query/search';

const AddEdgeDrawer = props => {
    const {
        open,
        onCancel,
        onOk,
        graphData,
        drawerInfo,
        isClickNew,
        isOutEdge,
        vertexMeta,
        edgeMeta,
    } =  props;

    const {t} = useTranslation();
    const formId = useId();
    const {graphSpace: currentGraphSpace, graph: currentGraph} = useContext(GraphAnalysisContext);

    const [vertexLinks, setVertexLinks] = useState(null);
    const [edgeSchema, setEdgeSchema] = useState(null);
    const [failedEdgeLabel, setFailedEdgeLabel] = useState(null);
    const {vertices} = graphData || {};
    const {vertexId, vertexLabel} = drawerInfo || {};
    const [chosenLabel, setChosenLabel] = useState();
    const knownVertex = vertices?.find(item => item.id === vertexId);
    const knownName = knownVertex ? nameOf(knownVertex, vertexMeta?.find(({name}) => name === vertexLabel)) : String(vertexId ?? '');

    const [isShowMore, setShowMore] = useState(false);

    const [addForm] = Form.useForm();
    const generation = useRef(0);
    const liveScope = useRef(null);
    liveScope.current = {currentGraph, currentGraphSpace, open, vertexId, vertexLabel, isClickNew, isOutEdge};
    const linksRequest = useRef(0);
    const propertiesRequest = useRef(0);
    const [pending, setPending] = useState(false);
    const submitting = useRef(false);
    useEffect(() => {
        generation.current += 1;
        submitting.current = false;
        setPending(false);
        setVertexLinks(null);
        setEdgeSchema(null);
        setFailedEdgeLabel(null);
        setShowMore(false);
        if (open) addForm.resetFields();
        return () => { generation.current += 1; };
    }, [addForm, currentGraph, currentGraphSpace, open, vertexId, vertexLabel, isClickNew, isOutEdge]);

    const resetStatus = useCallback(() => setShowMore(false), []);

    const finishClose = useCallback(
        ({writeCompleted = false} = {}) => {
            generation.current += 1;
            // A completed write stays locked until the owner closes/reopens
            // this drawer, even if applying it to the local canvas failed.
            if (!writeCompleted) {
                submitting.current = false;
                setPending(false);
            }
            addForm.resetFields();
            resetStatus();
            return onCancel?.();
        },
        [addForm, onCancel, resetStatus]
    );

    const onCloseDrawer = useCallback(() => {
        // Closing a drawer does not undo a submitted server write. Keep its
        // completion callback attached until success or failure is known.
        if (!submitting.current) return finishClose();
    }, [finishClose]);

    const getVertexlinks = useCallback(async label => {
        if (!open) return;
        const token = generation.current;
        const owner = liveScope.current;
        const request = ++linksRequest.current;
        setVertexLinks(null);
        if (!label) return;
        const current = () => token === generation.current && request === linksRequest.current
            && Object.keys(owner).every(key => owner[key] === liveScope.current[key]);
        try {
            const {data, status, message: errMsg} = await api.analysis.fetchVertexlinks(
                currentGraphSpace, currentGraph, label);
            if (!current()) return;
            if (status === 200 && Array.isArray(data)) {
                setVertexLinks({request, labels: data});
            } else if (!errMsg) {
                message.error(t('analysis.canvas.dynamic_add.get_edge_type_failed'));
            }
        }
        catch { if (current()) message.error(t('analysis.canvas.dynamic_add.get_edge_type_failed')); }
    }, [currentGraph, currentGraphSpace, open, t]);

    useEffect(
        () => {
            open && !isClickNew && getVertexlinks(vertexLabel);
        },
        [getVertexlinks, isClickNew, open, vertexLabel]
    );

    const getEdgeLabels = useCallback(async label => {
        if (!open) return;
        const token = generation.current;
        const owner = liveScope.current;
        const request = ++propertiesRequest.current;
        setFailedEdgeLabel(null);
        const current = () => token === generation.current && request === propertiesRequest.current
            && Object.keys(owner).every(key => owner[key] === liveScope.current[key]);
        try {
            const {data, status, message: errMsg} = await api.analysis.fetchEdgeLabels(
                currentGraphSpace, currentGraph, label);
            if (!current()) return;
            if (status === 200 && Array.isArray(data?.properties)) {
                setEdgeSchema({label, properties: data.properties, source: data.source_label, target: data.target_label});
            } else {
                setFailedEdgeLabel(label);
                if (!errMsg) message.error(t('analysis.canvas.dynamic_add.get_edge_property_failed'));
            }
        }
        catch {
            if (!current()) return;
            setFailedEdgeLabel(label);
            message.error(t('analysis.canvas.dynamic_add.get_edge_property_failed'));
        }
    }, [currentGraph, currentGraphSpace, open, t]);

    const hasCurrentEdgeLabel = useCallback(label =>
        vertexLinks?.request === linksRequest.current && vertexLinks.labels.includes(label), [vertexLinks]);

    const onChangeEdgeLabel = useCallback(
        selectedEdge => {
            if (!hasCurrentEdgeLabel(selectedEdge)) return;
            addForm.resetFields(['properties']);
            setEdgeSchema(null);
            getEdgeLabels(selectedEdge);
            setShowMore(true);
        },
        [addForm, getEdgeLabels, hasCurrentEdgeLabel]
    );

    // Đổi đỉnh đầu tiên sang loại khác thì các loại cạnh nối được cũng khác, phải chọn lại từ đầu.
    useEffect(() => {
        if (!open || !isClickNew) return;
        propertiesRequest.current += 1;
        setEdgeSchema(null);
        setFailedEdgeLabel(null);
        setShowMore(false);
        // Không đặt lại ô đỉnh đầu tiên: đặt lại là ô đó dựng lại từ đầu và quên mất vừa tìm thấy gì.
        addForm.resetFields(['label', 'properties', isOutEdge ? 'target' : 'source']);
        getVertexlinks(chosenLabel);
    }, [addForm, chosenLabel, getVertexlinks, isClickNew, isOutEdge, open]);
    const onFindVertex = useCallback(vertex => setChosenLabel(vertex?.label), []);

    // Máy chủ trả về mọi loại cạnh chạm vào loại đỉnh này, còn ở đây chỉ dùng được loại đi đúng chiều.
    const firstLabel = isClickNew ? chosenLabel : vertexLabel;
    const fits = name => {
        const meta = edgeMeta?.find(one => one.name === name);
        const end = isOutEdge ? meta?.source_label : meta?.target_label;
        return !end || end === firstLabel;
    };
    const edgeLabelOptions = (vertexLinks?.labels ?? []).filter(fits).map(value => ({value, label: value}));

    const createEdge = useCallback(
        async value => {
            if (!open || submitting.current || !hasCurrentEdgeLabel(value.label)
                || value.label !== edgeSchema?.label) return;
            const token = generation.current;
            const owner = liveScope.current;
            const current = () => token === generation.current
                && Object.keys(owner).every(key => owner[key] === liveScope.current[key]);
            submitting.current = true;
            setPending(true);
            const edgeParams = {
                label: value.label,
                source: !isClickNew && isOutEdge ? vertexId : value.source,
                target: !isClickNew && !isOutEdge ? vertexId : value.target,
                properties: value.properties ?? {},
            };
            try {
                const {data, status, message: errMsg} = await api.analysis.addEdge(
                    currentGraphSpace, currentGraph, edgeParams);
                if (!current()) return;
                if (status === 200) {
                    try {
                        const result = await onOk?.(data);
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
                    message.success(t('analysis.canvas.dynamic_add.save_success'));
                    await finishClose({writeCompleted: true});
                }
                else if (!errMsg) message.error(t('analysis.canvas.dynamic_add.save_failed'));
            }
            catch { if (current()) message.error(t('analysis.canvas.dynamic_add.save_failed')); }
            finally {
                if (current()) { submitting.current = false; setPending(false); }
            }
        }, [currentGraph, currentGraphSpace, onOk, isClickNew, isOutEdge, vertexId, t,
            finishClose, open, edgeSchema, hasCurrentEdgeLabel]
    );

    const onFormFinish = useCallback(value => createEdge(value), [createEdge]);

    const onSaveEdit = useCallback(
        () => {
            addForm.submit();
        },
        [addForm]
    );

    return (
        <Drawer
            title={isClickNew ? t('analysis.canvas.add_edge') : isOutEdge
                ? t('analysis.canvas.dynamic_add.add_out_edge')
                : t('analysis.canvas.dynamic_add.add_in_edge')}
            placement="right"
            onClose={onCloseDrawer}
            closable={{disabled: pending}}
            mask={{closable: !pending}}
            keyboard={!pending}
            open={open}
            footer={[
                <Button
                    type="primary"
                    size="medium"
                    style={{width: 60}}
                    onClick={onSaveEdit}
                    key="save"
                    disabled={pending || !edgeLabelOptions.length || (isShowMore && !edgeSchema)}
                    loading={pending}
                    aria-label={t('analysis.canvas.dynamic_add.add')}
                >
                    {t('analysis.canvas.dynamic_add.add')}
                </Button>,
                <Button
                    size="medium"
                    style={{width: 60}}
                    onClick={onCloseDrawer}
                    disabled={pending}
                    key="close"
                >
                    {t('analysis.canvas.dynamic_add.cancel')}
                </Button>,
            ]}
        >
            <Form
                name={`add-edge-${formId}`}
                form={addForm}
                disabled={pending}
                onFinish={onFormFinish}
                layout='vertical'
            >
                {!isClickNew && (
                    <Form.Item label={t(isOutEdge ? 'analysis.canvas.dynamic_add.source' : 'analysis.canvas.dynamic_add.target')}>
                        <strong>{knownName}</strong>
                    </Form.Item>
                )}
                {isClickNew && (
                    <Form.Item
                        label={t(isOutEdge ? 'analysis.canvas.dynamic_add.source' : 'analysis.canvas.dynamic_add.target')}
                        name={isOutEdge ? 'source' : 'target'}
                        rules={[{required: true, message: t('analysis.canvas.dynamic_add.required')}]}
                    >
                        <VertexInput space={currentGraphSpace} graph={currentGraph} kinds={vertexMeta} onFind={onFindVertex}
                            placeholder={t('analysis.canvas.dynamic_add.select_source')} />
                    </Form.Item>)
                }
                <Form.Item
                    label={t('analysis.canvas.dynamic_add.edge_type')}
                    name={'label'}
                    rules={[{required: true, message: t('analysis.canvas.dynamic_add.select_edge_type')}]}
                    extra={failedEdgeLabel ? (
                        <Button type='link' size='small' onClick={() => onChangeEdgeLabel(failedEdgeLabel)}>
                            {t('common.action.retry')}
                        </Button>
                    ) : vertexLinks && edgeLabelOptions.length === 0 && t(isOutEdge ? 'analysis.canvas.dynamic_add.no_edge_out' : 'analysis.canvas.dynamic_add.no_edge_in')}
                >
                    <Select
                        showSearch={byLabel}
                        placeholder={t('analysis.canvas.dynamic_add.select_edge_type')}
                        onChange={onChangeEdgeLabel}
                        options={edgeLabelOptions}
                        disabled={pending || !edgeLabelOptions.length}
                    />
                </Form.Item>
                {isShowMore && (
                    <Form.Item
                        label={t(isOutEdge ? 'analysis.canvas.dynamic_add.target' : 'analysis.canvas.dynamic_add.source')}
                        name={isOutEdge ? 'target' : 'source'}
                        rules={[{required: true, message: t('analysis.canvas.dynamic_add.required')}]}
                    >
                        <VertexInput space={currentGraphSpace} graph={currentGraph} kinds={vertexMeta} label={isOutEdge ? edgeSchema?.target : edgeSchema?.source}
                            placeholder={t('analysis.canvas.dynamic_add.select_target')} />
                    </Form.Item>
                )}
                {isShowMore && edgeSchema && <PropertyFields properties={edgeSchema.properties} base={['properties']} />}
            </Form>
        </Drawer>
    );
};

export default AddEdgeDrawer;
