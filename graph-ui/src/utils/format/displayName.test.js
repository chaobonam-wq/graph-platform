/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with this
 * work for additional information regarding copyright ownership. The ASF
 * licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations
 * under the License.
 */

import {getResourceDisplayName, getSpaceDisplayName} from './displayName';

test.each([
    [undefined, 'graph'],
    [null, 'graph'],
    ['', 'graph'],
    ['graph', 'graph'],
    ['Graph alias', 'Graph alias'],
])('uses the stable name unless nickname %p is a real alias', (nickname, expected) => {
    expect(getResourceDisplayName('graph', nickname)).toBe(expected);
});

test.each([
    ['DEFAULT', undefined, 'graphspace.default_name'],
    ['DEFAULT', 'Mặc định', 'graphspace.default_name'],
    ['DEFAULT', 'Phòng kinh doanh', 'Phòng kinh doanh'],
    ['nhan_su', 'Nhân sự', 'Nhân sự'],
    ['nhan_su', '', 'nhan_su'],
])('không gian %s, tên gọi %p thì hiện %s', (name, nickname, expected) => {
    expect(getSpaceDisplayName(name, nickname, key => key)).toBe(expected);
});
