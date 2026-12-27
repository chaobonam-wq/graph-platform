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

import i18n from '../../i18n';
import * as rules from './rules';

const check = (rule, value) => rule.validator(null, value).then(() => 'ok', error => error.message ?? error);
const text = key => i18n.t(`common.validation.${key}`);

describe.each(['vi-VN', 'en-US'])('form rules in %s', language => {
    beforeEach(() => i18n.changeLanguage(language));

    it('explain themselves in the current language', async () => {
        expect(rules.required().message).toBe(text('required'));
        expect(rules.required('riêng').message).toBe('riêng');
        expect(await check(rules.isIP(), 'x')).toBe(text('invalid_ip'));
        expect(await check(rules.isPort(), 'x')).toBe(text('invalid_port'));
        expect(await check(rules.isCron(), 'x')).toBe(text('invalid_cron'));
        expect(await check(rules.isName(), 'A b')).toBe(text('name_rule'));
        expect(await check(rules.isJDBC(), 'x')).toBe(text('jdbc_rule'));
        expect(await check(rules.isUUID(), 'x')).toBe(text('invalid_data_format'));
        expect(await check(rules.isInt(), 'x')).toBe(text('invalid_data_format'));
    });
});

// The server rejects the same names (rule SCH-1).
it.each(['tên', 'Ngày sinh', 'đạo_diễn', 'a-b', 'a.b', '2026'])('accepts the schema name %s', async name => {
    expect(await check(rules.isPropertyName(), name)).toBe('ok');
});

it.each(['a/b', 'a\\b', '50%', 'a;b', 'a,b', ' a', 'a ', '~a', 'a\nb'])(
    'rejects the schema name %j', async name => {
        expect(await check(rules.isPropertyName(), name)).toBe(text('property_name_rule'));
    }
);

it.each([
    ['isNoramlName', 'normal_name_rule'],
    ['isAccountName', 'account_name_rule'],
    ['isFavoriteName', 'favorite_name_rule'],
])('%s takes any text of 1 to 48 characters without outer spaces', async (rule, key) => {
    expect(await check(rules[rule](), 'Nguyễn Văn An (2)')).toBe('ok');
    expect(await check(rules[rule](), 'a'.repeat(48))).toBe('ok');
    for (const value of ['', ' a', 'a ', 'a'.repeat(49), null, undefined]) {
        expect(await check(rules[rule](), value)).toBe(text(key));
    }
});
