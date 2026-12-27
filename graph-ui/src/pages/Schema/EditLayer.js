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

import {Modal, Form, Input, Select, message} from 'antd';
import {useState, useEffect, useCallback} from 'react';
import {useTranslation} from 'react-i18next';
import * as api from '../../api/index';
import * as rules from '../../utils/form/rules';
import technicalName from '../../utils/format/technicalName';
import FormHelpLabel from '../../components/FormHelpLabel';
import CodeEditor from '../../components/CodeEditor';
import {BUILTIN_SCHEMA_TEMPLATES} from './builtinSchemaTemplates';
import {byLabel} from '../../utils/query/search';
import {reasonOf} from '../../utils/form/publicError';

const PAGE_ERROR_CONFIG = {suppressBusinessErrorToast: true};
/** Đứng trước tên đồ thị trong danh sách chọn, để phân biệt với mẫu có sẵn. */
const FROM_GRAPH = 'graph:';

export {BUILTIN_SCHEMA_TEMPLATES};

export const schemaTemplateBusinessError = (res, t, action, name) => {
    if (action === 'create' && res?.status === 409) {
        return t('schema_template.create_duplicate', {name});
    }

    return reasonOf(res, t(`schema_template.${action}_failed`));
};

export const validateSchemaTemplateFields = async form => {
    try {
        return await form.validateFields();
    }
    catch (error) {
        if (Array.isArray(error?.errorFields)) {
            return null;
        }
        throw error;
    }
};

const EditLayer = ({
    visible,
    onCancel,
    graphspace,
    refresh,
    mode,
    detail,
    validateForm = validateSchemaTemplateFields,
}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [loading, setLoading] = useState(false);
    const schemaDraft = Form.useWatch('schema', form);
    const detailName = detail.name;
    const detailSchema = detail.schema;

    const [graphs, setGraphs] = useState([]);
    const [filled, setFilled] = useState('');
    // Người dùng đã sửa nội dung thì không cho chọn lại nữa, kẻo mất phần vừa sửa.
    const touched = Boolean(schemaDraft) && schemaDraft !== filled;

    useEffect(() => {
        if (!visible || mode !== 'create') {
            return;
        }
        setFilled('');
        api.manage.getGraphList(graphspace, {page_size: -1}, PAGE_ERROR_CONFIG)
            .then(res => setGraphs(res.data?.records ?? []))
            .catch(() => setGraphs([]));
    }, [graphspace, mode, visible]);

    const start = useCallback((name, schema) => {
        setFilled(schema);
        form.setFieldsValue({name, schema});
    }, [form]);

    const chooseStart = useCallback(value => {
        const key = value.slice(FROM_GRAPH.length);
        if (!value.startsWith(FROM_GRAPH)) {
            start(value, BUILTIN_SCHEMA_TEMPLATES[value]);
            return;
        }
        api.manage.getGraphSchema(graphspace, key).then(res => {
            if (res.status !== 200) {
                return;
            }
            if (res.data.schema) {
                start(key, res.data.schema);
            }
            else {
                message.warning(t('schema_template.form.graph_empty'));
            }
        }).catch(() => message.error(t('common.msg.operation_failed')));
    }, [graphspace, start, t]);

    const nameAgain = useCallback(event => {
        form.setFieldValue('name', technicalName(event.target.value));
        form.validateFields(['name']).catch(() => {});
    }, [form]);

    const updateSchema = useCallback((name, data) => {
        api.manage.updateSchema(graphspace, name, data, PAGE_ERROR_CONFIG).then(res => {
            setLoading(false);
            if (res.status === 200) {
                message.success(t('schema_template.update_success'));
                onCancel();
                refresh();

                return;
            }

            message.error(schemaTemplateBusinessError(res, t, 'update', name));
        }).catch(error => {
            setLoading(false);
            message.error(reasonOf(error, t('common.msg.operation_failed')));
        });
    }, [graphspace, onCancel, refresh, t]);

    const addSchema = useCallback(data => {
        api.manage.addSchema(graphspace, data, PAGE_ERROR_CONFIG).then(res => {
            setLoading(false);
            if (res.status === 200) {
                message.success(t('schema_template.create_success'));
                onCancel();
                refresh();

                return;
            }

            message.error(schemaTemplateBusinessError(res, t, 'create', data.name));
        }).catch(error => {
            setLoading(false);
            message.error(reasonOf(error, t('common.msg.operation_failed')));
        });
    }, [graphspace, onCancel, refresh, t]);

    const onFinish = useCallback(async () => {
        let values;
        try {
            values = await validateForm(form);
        }
        catch {
            message.error(t('common.msg.operation_failed'));
            return;
        }
        if (!values) {
            return;
        }
        setLoading(true);
        if (mode === 'create') {
            addSchema(values);
            return;
        }

        updateSchema(detailName, values);
    }, [addSchema, detailName, form, mode, t, updateSchema, validateForm]);

    useEffect(() => {
        if (!visible) {
            return;
        }

        if (mode === 'create') {
            form.resetFields();
        }
        form.setFieldsValue({
            name: detailName || '',
            schema: detailSchema || '',
        });
    }, [detailName, detailSchema, form, mode, visible]);

    return (
        <Modal
            open={visible}
            onCancel={onCancel}
            title={mode === 'edit'
                ? t('schema_template.action.edit_named', {name: detailName})
                : t('schema_template.action.create')}
            width={960}
            onOk={onFinish}
            okText={t('common.action.save')}
            confirmLoading={loading}
            destroyOnHidden
        >
            <Form
                form={form}
                labelCol={{span: 6}}
                validateTrigger='onBlur'
                preserve={false}
            >
                {mode === 'create' && (
                    <Form.Item
                        label={(
                            <FormHelpLabel
                                label={t('schema_template.form.starting_point')}
                                help={t('schema_template.form.starting_point_help')}
                            />
                        )}
                        extra={t('schema_template.form.starting_point_help')}
                    >
                        <Select
                            showSearch={byLabel}
                            disabled={touched}
                            placeholder={t('schema_template.form.starting_point_placeholder')}
                            onSelect={chooseStart}
                            options={[
                                {
                                    label: t('schema_template.form.from_graph'),
                                    options: graphs.map(({name, nickname}) => ({value: `${FROM_GRAPH}${name}`, label: nickname || name})),
                                },
                                {
                                    label: t('schema_template.builtin_section.title'),
                                    options: Object.keys(BUILTIN_SCHEMA_TEMPLATES).map(key => ({value: key, label: t(`schema_template.builtin.${key}`)})),
                                },
                            ]}
                        />
                    </Form.Item>
                )}
                <Form.Item
                    label={(
                        <FormHelpLabel
                            label={t('schema_template.form.name')}
                            help={t('schema_template.form.name_help')}
                        />
                    )}
                    rules={[rules.required(), rules.isName, {type: 'string', max: 48}]}
                    name='name'
                >
                    <Input
                        placeholder={t('schema_template.form.name_placeholder')}
                        onBlur={nameAgain}
                        disabled={mode === 'edit'}
                    />
                </Form.Item>
                <Form.Item
                    label={(
                        <FormHelpLabel
                            label={t('schema_template.form.schema')}
                            help={t('schema_template.form.schema_help')}
                        />
                    )}
                    extra={t('schema_template.form.schema_help')}
                    rules={[rules.required()]}
                    name='schema'
                >
                    <CodeEditor
                        lang='groovy'
                        minHeight={360}
                        ariaLabel={t('schema_template.form.schema')}
                        placeholder={t('schema_template.form.schema_placeholder')}
                    />
                </Form.Item>
            </Form>
        </Modal>
    );
};

export default EditLayer;
