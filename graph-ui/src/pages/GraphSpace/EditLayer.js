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

import {
    Modal,
    Form,
    Input,
    message,
    InputNumber,
} from 'antd';
import {useState, useEffect, useMemo, useCallback, useRef} from 'react';
import {useTranslation} from 'react-i18next';
import * as api from '../../api/index';
import FormHelpLabel from '../../components/FormHelpLabel';
import {getResourceAlias} from '../../utils/format/displayName';
import technicalName from '../../utils/format/technicalName';
import styles from './EditLayer.module.scss';

const PAGE_ERROR_CONFIG = {suppressBusinessErrorToast: true};
const EditLayer = ({visible, detail, onCancel, refresh}) => {
    const [form] = Form.useForm();
    const [loading, setLoading] = useState(false);
    const [loadedSpace, setLoadedSpace] = useState(null);
    const detailRequest = useRef(null);
    const submitRequest = useRef(null);
    const ownName = useRef(false);
    const {t} = useTranslation();
    const defaultValues = {
        description: '',
        max_graph_number: 100,
    };

    const isDisabled = useMemo(() => {
        if (Object.keys(detail).length !== 0) {
            return true;
        }
        return false;
    }, [detail]);

    const onFinish = useCallback(async () => {
        if (submitRequest.current
            || (detail.name && loadedSpace !== detail.name)) {
            return;
        }
        const token = Symbol('graphspace-save');
        const editor = detailRequest.current;
        submitRequest.current = token;
        const isCurrent = () => submitRequest.current === token && detailRequest.current === editor;
        try {
            const values = await form.validateFields();
            if (!isCurrent()) {
                return;
            }
            setLoading(true);
            const res = isDisabled
                ? await api.manage.updateGraphSpace(detail.name, values, PAGE_ERROR_CONFIG)
                : await api.manage.addGraphSpace(values, PAGE_ERROR_CONFIG);
            if (!isCurrent()) {
                return;
            }
            if (res?.status === 200) {
                message.success(t('common.msg.success'));
                refresh();
                onCancel();
            }
        } catch (error) {
            if (isCurrent() && !error?.errorFields) {
                message.error(error?.response?.data?.message || t('common.msg.operation_failed'));
            }
        } finally {
            if (submitRequest.current === token) {
                submitRequest.current = null;
                if (detailRequest.current === editor) {
                    setLoading(false);
                }
            }
        }
    }, [detail.name, loadedSpace, isDisabled, onCancel, refresh, form, t]);

    const serviceValidator = (_, value) => {
        if (value === 'DEFAULT') {
            return Promise.resolve();
        }
        let res = /^[a-z][a-z0-9_]{0,47}$/.test(value);
        if (!res) {
            return Promise.reject(t('graphspace.form.id_rule'));
        }

        return Promise.resolve();
    };

    const nicknameValidator = (_, value) => {
        if (!value) {
            return Promise.resolve();
        }
        return value.trim().length <= 48
            ? Promise.resolve()
            : Promise.reject(t('graphspace.form.name_rule'));
    };

    useEffect(() => {
        if (!visible) {
            return;
        }
        form.resetFields();
        ownName.current = false;
        setLoadedSpace(null);
        setLoading(false);
        submitRequest.current = null;
        const token = Symbol('graphspace-detail');
        detailRequest.current = token;

        if (detail.name) {
            api.manage.getGraphSpace(detail.name, PAGE_ERROR_CONFIG).then(res => {
                if (detailRequest.current !== token) {
                    return;
                }
                if (res.status === 200) {
                    form.setFieldsValue({
                        ...res.data,
                        nickname: getResourceAlias(res.data.name, res.data.nickname),
                    });
                    setLoadedSpace(detail.name);
                    return;
                }
                message.error(t('common.msg.load_failed'));
            }).catch(() => {
                if (detailRequest.current === token) {
                    message.error(t('common.msg.load_failed'));
                }
            });
        }
        return () => {
            detailRequest.current = null;
            submitRequest.current = null;
        };
    }, [visible, form, detail.name, t]);

    return (
        <Modal
            title={t(isDisabled ? 'graphspace.form.title_edit' : 'graphspace.form.title_create')}
            open={visible}
            onCancel={onCancel}
            okText={t(Object.keys(detail).length === 0
                ? 'common.action.create'
                : 'common.action.save')}
            confirmLoading={loading}
            cancelButtonProps={{disabled: loading}}
            closable={!loading}
            keyboard={!loading}
            onOk={onFinish}
            okButtonProps={{disabled: isDisabled && loadedSpace !== detail.name}}
            width={680}
            destroyOnHidden
            mask={{closable: false}}
            // forceRender
        >
            <Form
                className={`graphspace-edit-form ${styles.form}`}
                labelCol={{flex: '200px'}}
                wrapperCol={{flex: '1 1 0'}}
                labelWrap
                form={form}
                disabled={loading || Boolean(detail.name && loadedSpace !== detail.name)}
                name="control-hooks"
                // onFinish={onFinish}
                // preserve={false}
                initialValues={defaultValues}
                onValuesChange={changed => {
                    if (isDisabled) return;
                    if ('name' in changed) ownName.current = Boolean(changed.name);
                    if ('nickname' in changed && !ownName.current) form.setFieldValue('name', technicalName(changed.nickname));
                }}
            >

                <Form.Item
                    name="nickname"
                    label={<FormHelpLabel
                        label={t('graphspace.form.name')}
                        help={t('graphspace.form.name_help')}
                    />}
                    rules={[
                        {max: 48, message: t('common.form.max_48')},
                        {validator: nicknameValidator},
                    ]}
                >
                    <Input placeholder={t('graphspace.form.name_placeholder')} />
                </Form.Item>

                <Form.Item
                    name="name"
                    label={<FormHelpLabel
                        label={t('graphspace.form.id')}
                        help={t('graphspace.form.id_help')}
                    />}
                    rules={[
                        {required: true, message: t('common.form.required')},
                        {max: 48, message: t('common.form.max_48')},
                        {validator: serviceValidator},
                    ]}
                >
                    <Input
                        disabled={isDisabled}
                        placeholder={t('graphspace.form.id_placeholder')}
                    />
                </Form.Item>

                <Form.Item
                    name="max_graph_number"
                    label={<FormHelpLabel
                        label={t('graphspace.form.max_graph')}
                        help={t('graphspace.form.max_graph_help')}
                    />}
                >
                    <InputNumber
                        precision={0}
                        min={1}
                        placeholder={t('graphspace.form.max_graph_placeholder')}
                    />
                </Form.Item>

                <Form.Item
                    name="description"
                    label={t('graphspace.form.description')}
                    rules={
                        [
                            {max: 128, message: t('common.form.max_128')},
                        ]
                    }
                >
                    <Input.TextArea placeholder={t('graphspace.form.description_placeholder')} />
                </Form.Item>
            </Form>
        </Modal>
    );
};

export {EditLayer};
