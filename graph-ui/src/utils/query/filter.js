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

import dayjs from 'dayjs';

const NUMBERS = ['BYTE', 'INT', 'LONG', 'FLOAT', 'DOUBLE'];

/** Đưa hai vế về cùng một dạng so sánh được. Ngày chọn trên lịch kèm cả giờ hiện tại nên phải bỏ phần giờ. */
const comparable = (value, type) => {
    if (NUMBERS.includes(type)) return Number(value);
    if (type === 'DATE') return dayjs(dayjs.isDayjs(value) ? value.format('YYYY-MM-DD') : value).valueOf();
    return String(value);
};

const includes = (text, part) => text.toLocaleLowerCase().includes(part.toLocaleLowerCase());

const RULES = {
    eq: (value, [wanted]) => value === wanted,
    neq: (value, [wanted]) => value !== wanted,
    gt: (value, [wanted]) => value > wanted,
    gte: (value, [wanted]) => value >= wanted,
    lt: (value, [wanted]) => value < wanted,
    lte: (value, [wanted]) => value <= wanted,
    ltlt: (value, [from, to]) => value > from && value < to,
    ltelt: (value, [from, to]) => value >= from && value < to,
    ltlte: (value, [from, to]) => value > from && value <= to,
    ltelte: (value, [from, to]) => value >= from && value <= to,
    contains: (value, [wanted]) => includes(value, wanted),
    notcontains: (value, [wanted]) => !includes(value, wanted),
};

const NEGATIVE = ['neq', 'notcontains'];

/** Thuộc tính nhiều giá trị thì chỉ cần một giá trị khớp; với "khác" và "không chứa" thì mọi giá trị đều phải khớp. */
const checkRule = (value, wanted, rule, type) => {
    const values = [value].flat().filter(one => one !== undefined && one !== null).map(one => comparable(one, type));
    const targets = [wanted].flat().map(one => comparable(one, type));
    const check = one => RULES[rule](one, targets);
    return NEGATIVE.includes(rule) ? values.every(check) : values.some(check);
};

const read = (item, {op_type: operation, property}) => (operation === 'property' ? item.properties?.[property] : item[operation]);

const matches = (item, rules, logic) => {
    const check = rule => checkRule(read(item, rule), rule.value, rule.rule, rule.data_type);
    return rules.length === 0 || (logic === 'or' ? rules.some(check) : rules.every(check));
};

const filterData = (dataList, rules, logic) => {
    if (rules.vertex.length === 0 && rules.edge.length === 0) return dataList;
    const vertices = dataList.vertices.filter(vertex => matches(vertex, rules.vertex, logic));
    const kept = new Set(vertices.map(({id}) => id));
    const edges = dataList.edges.filter(edge => kept.has(edge.source) && kept.has(edge.target) && matches(edge, rules.edge, logic));
    if (rules.vertex.length > 0) return {vertices, edges};
    // Chỉ lọc cạnh thì những đỉnh không còn cạnh nào cũng không còn là thứ người dùng muốn xem.
    const joined = new Set(edges.flatMap(({source, target}) => [source, target]));
    return {vertices: vertices.filter(({id}) => joined.has(id)), edges};
};

const expandData = (dataList, newData) => {
    return {vertices: [...dataList.vertices, ...newData.vertices], edges: [...dataList.edges, ...newData.edges]};
};

export {filterData, expandData};
