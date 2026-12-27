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

import {Button, Form, Select, Input, Space} from 'antd';
import {useTranslation} from 'react-i18next';
import {FormListAdd, FormListRemove} from '../../../components/FormListAction';
import * as rules from '../../../utils/form/rules';
import {indexTypeOptions} from './config';
import {byLabel} from '../../../utils/query/search';

const SEVERAL_FIELDS = ['SECONDARY', 'SHARD', 'UNIQUE'];

const fits = (type, dataType) => {
    if (type === 'RANGE') {
        return !['TEXT', 'BOOLEAN', 'UUID', 'BLOB'].includes(dataType);
    }
    if (type === 'SEARCH') {
        return dataType === 'TEXT';
    }
    return Boolean(type);
};

// Form.Item supplies value and onChange.
const FieldsSelect = ({type, onChange, ...props}) => (
    <Select
        showSearch={byLabel}
        {...props}
        mode='multiple'
        onChange={fields => onChange(SEVERAL_FIELDS.includes(type) ? fields : fields.slice(-1))}
    />
);

const RelatePropertyIndex = ({selectedPropertyList, propertyList, exist, isEdit}) => {
    const {t} = useTranslation();
    const form = Form.useFormInstance();
    const listName = isEdit ? 'append_property_indexes' : 'property_indexes';
    const rows = Form.useWatch(listName, form) ?? [];
    const removed = Form.useWatch('remove_property_indexes', form) ?? [];
    const kept = isEdit ? exist.filter(item => !removed.includes(item.name)) : [];
    const dataTypes = Object.fromEntries(propertyList.map(item => [item.value, item.data_type]));

    const checkDuplicate = {
        validator(_, value = []) {
            const names = [...kept, ...value].map(item => item?.name).filter(Boolean);
            return new Set(names).size === names.length
                ? Promise.resolve()
                : Promise.reject(new Error(t('schema.validation.duplicate_index')));
        },
    };

    return (
        <>
            {kept.map(item => (
                <Space key={item.name} align='baseline'>
                    <Form.Item className='form_attr_select'>
                        <Input value={item.name} disabled />
                    </Form.Item>
                    <Form.Item className='form_attr_select'>
                        <Select options={indexTypeOptions} value={item.type} disabled />
                    </Form.Item>
                    <Form.Item className='form_attr_select'>
                        <Select value={item.fields} mode='multiple' disabled />
                    </Form.Item>
                    <Button
                        type='link'
                        onClick={() => form.setFieldValue('remove_property_indexes', [...removed, item.name])}
                    >
                        {t('common.action.delete')}
                    </Button>
                </Space>
            ))}
            <Form.List name={listName} rules={[checkDuplicate]}>
                {(fields, {add, remove}, {errors}) => (
                    <>
                        {fields.map((field, index) => {
                            const type = rows[index]?.type;
                            return (
                                <Space key={field.key} align='baseline'>
                                    <Form.Item
                                        className='form_attr_select'
                                        name={[field.name, 'name']}
                                        rules={[rules.required()]}
                                    >
                                        <Input placeholder={t('schema.index.col.name')} />
                                    </Form.Item>
                                    <Form.Item
                                        className='form_attr_select'
                                        name={[field.name, 'type']}
                                        rules={[rules.required()]}
                                    >
                                        <Select
                                            placeholder={t('schema.index.col.type')}
                                            options={indexTypeOptions}
                                            onChange={() => form.setFieldValue([listName, field.name, 'fields'], [])}
                                        />
                                    </Form.Item>
                                    <Form.Item
                                        className='form_attr_select'
                                        name={[field.name, 'fields']}
                                        rules={[rules.required()]}
                                    >
                                        <FieldsSelect
                                            type={type}
                                            placeholder={t('schema.index.col.fields')}
                                            options={selectedPropertyList.filter(
                                                item => fits(type, dataTypes[item.value]))}
                                        />
                                    </Form.Item>
                                    <FormListRemove remove={remove} index={index}>
                                        {t('common.action.delete')}
                                    </FormListRemove>
                                </Space>
                            );
                        })}
                        <Form.ErrorList errors={errors} />
                        <FormListAdd add={add}>
                            +{t('common.action.add')}
                        </FormListAdd>
                    </>
                )}
            </Form.List>
            <Form.Item name='remove_property_indexes' hidden>
                <Input />
            </Form.Item>
        </>
    );
};

export default RelatePropertyIndex;
