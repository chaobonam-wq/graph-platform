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

import {schemaTemplateBusinessError, validateSchemaTemplateFields} from './EditLayer';

jest.mock('../../components/CodeEditor', () => () => null);

const t = (key, values) => ({key, values});


test('uses an input-oriented fallback for other business failures', () => {
    expect(schemaTemplateBusinessError({message: ''}, t, 'create', 'new')).toEqual({
        key: 'schema_template.create_failed',
        values: undefined,
    });
    expect(schemaTemplateBusinessError({}, t, 'update', 'existing')).toEqual({
        key: 'schema_template.update_failed',
        values: undefined,
    });
});

test('handles only Ant Design field-validation rejections', async () => {
    const validationError = {
        errorFields: [{name: ['name'], errors: ['Required']}],
        values: {name: ''},
    };
    const form = {validateFields: jest.fn().mockRejectedValue(validationError)};

    await expect(validateSchemaTemplateFields(form)).resolves.toBeNull();
});

test('does not swallow unexpected validation or application failures', async () => {
    const error = new Error('unexpected');
    const form = {validateFields: jest.fn().mockRejectedValue(error)};

    await expect(validateSchemaTemplateFields(form)).rejects.toBe(error);
});

