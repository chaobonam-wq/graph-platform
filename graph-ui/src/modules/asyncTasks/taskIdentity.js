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

import {OLAP_GROUPS} from '../algorithm/algorithmsForm/algorithms';
import {matches} from '../../utils/query/search';

/** Số hiệu tác vụ viết cho người đọc: #12. Chữ khác thì giữ nguyên. */
export const displayTaskIdentity = id => {
    const value = String(id ?? '').trim();
    return /^\d+$/.test(value) ? `#${value}` : value;
};

const algorithms = OLAP_GROUPS.flatMap(({items}) => items.map(({name}) => name));
const algorithmName = (name, t) => t(`analysis.algorithm.olap.name.${name}`);

const IMPORT = 'Nhập dữ liệu: ';

/**
 * Máy chủ gọi tác vụ thuật toán bằng tên kỹ thuật, người đọc thấy tên như ở màn hình thuật toán. Tên việc nhập thì bỏ phần đầu đã có ở
 * cột loại tác vụ, để những việc nhập cạnh nhau không trông giống hệt nhau.
 */
export const displayTaskName = ({task_type: type, task_name: name}, t) => {
    if (type === 'algorithm' && algorithms.includes(name)) return algorithmName(name, t);
    return type === 'import' && name?.startsWith(IMPORT) ? name.slice(IMPORT.length) : name;
};

/** Người dùng tìm theo tên đang thấy, nên gửi kèm tên kỹ thuật của những thuật toán khớp. */
export const algorithmsCalled = (text, t) => {
    return text.trim() ? algorithms.filter(name => matches(algorithmName(name, t), text)) : [];
};
