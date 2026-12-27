/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import {displayTaskIdentity, displayTaskName} from './taskIdentity';

it('names a task the way its screen does', () => {
    const t = key => key;
    expect(displayTaskName({task_type: 'algorithm', task_name: 'pagerank'}, t)).toBe('analysis.algorithm.olap.name.pagerank');
    expect(displayTaskName({task_type: 'import', task_name: 'Nhập dữ liệu: khách hàng'}, t)).toBe('khách hàng');
    expect(displayTaskName({task_type: 'cypher', task_name: 'Nhập dữ liệu: x'}, t)).toBe('Nhập dữ liệu: x');
});

it.each([
    ['0', '#0'], [' 80001 ', '#80001'], ['abc', 'abc'], [' #7 ', '#7'],
    ['9007199254740993', '#9007199254740993'],
])('formats canonical task ID %s without changing other searches', (input, expected) => {
    expect(displayTaskIdentity(input)).toBe(expected);
});
