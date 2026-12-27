/*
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
    isLargeTableResult,
    LARGE_TABLE_RESULT_THRESHOLD,
    spreadElements,
    standUp,
    tableRowKeys,
} from './index';
import {renderTableCell} from './cellText';
import JSONbig from 'json-bigint';

it('tells apart rows that show the same vertex', () => {
    const rows = [{id: 7}, {id: 7}, {name: 'alice'}];
    const keys = tableRowKeys(rows);
    expect(rows.map(row => keys.get(row))).toEqual([0, 1, 2]);
    expect(tableRowKeys(null).size).toBe(0);
});

it('marks only large materialized result sets for a pagination notice', () => {
    expect(isLargeTableResult(new Array(LARGE_TABLE_RESULT_THRESHOLD - 1))).toBe(false);
    expect(isLargeTableResult(new Array(LARGE_TABLE_RESULT_THRESHOLD))).toBe(true);
    expect(isLargeTableResult(null)).toBe(false);
});

const an = {id: '1:An', label: 'người', properties: {tên: 'An', tuổi: 41}};
const mai = {id: '2:Mai', label: 'công_ty', properties: {tên: 'Sao Mai', ngành: 'phần mềm'}};
const works = {id: 'S1>1>2', label: 'làm_ở', source: '1:An', target: '2:Mai', properties: {từ_năm: 2024}};

it('gives whole vertices and edges one column for each property', () => {
    const table = spreadElements({header: ['n'], rows: [{n: an}, {n: mai}]});
    expect(table.header).toEqual(['id', 'label', 'tên', 'tuổi', 'ngành']);
    expect(table.rows[1]).toEqual({id: '2:Mai', label: 'công_ty', tên: 'Sao Mai', ngành: 'phần mềm'});
    expect(spreadElements({header: ['r'], rows: [{r: works}]}).header)
        .toEqual(['id', 'label', 'source', 'target', 'từ_năm']);
    const mixed = {header: ['n', 'c'], rows: [{n: an, c: 1}]};
    expect(spreadElements(mixed)).toBe(mixed);
    expect(spreadElements({header: null, rows: null})).toEqual({header: null, rows: null});
});

it('stands a single wide row up, so that nobody has to scroll sideways', () => {
    const header = ['a', 'b', 'c', 'd', 'e', 'f', 'g'];
    const row = Object.fromEntries(header.map((name, order) => [name, order]));
    const table = standUp({header, rows: [row]});
    expect(table.header).toEqual(['~item', '~value']);
    expect(table.rows).toHaveLength(7);
    expect(table.rows[1]).toEqual({'~item': 'b', '~value': 1});
    const narrow = {header: header.slice(1), rows: [row]};
    expect(standUp(narrow)).toBe(narrow);
    const many = {header, rows: [row, row]};
    expect(standUp(many)).toBe(many);
    expect(standUp({header: null, rows: null})).toEqual({header: null, rows: null});
});

it('writes vertices, paths and lists as text', () => {
    expect(renderTableCell(an)).toBe('người (tên: An, tuổi: 41)');
    expect(renderTableCell(['An', 'Bình', 3])).toBe('An, Bình, 3');
    expect(renderTableCell([an, works, {...mai, properties: {}}]))
        .toBe('người (tên: An, tuổi: 41) → làm_ở (từ_năm: 2024) → công_ty');
});

it('renders scalar cells readably and structured cells as JSON', () => {
    expect(renderTableCell('vertex-1')).toBe('vertex-1');
    expect(renderTableCell(42)).toBe('42');
    expect(renderTableCell(false)).toBe('false');
    expect(renderTableCell(9007199254740993n)).toBe('9007199254740993');
    expect(renderTableCell(null)).toBe('null');
    expect(renderTableCell({name: 'alice'})).toBe('{"name":"alice"}');
    expect(renderTableCell({id: 9007199254740993n}))
        .toBe('{"id":"9007199254740993"}');
    expect(renderTableCell(JSONbig.parse('9007199254740993')))
        .toBe('9007199254740993');
    const circular = {name: 'loop'};
    circular.self = circular;
    expect(renderTableCell(circular))
        .toBe('{"name":"loop","self":"[Circular]"}');
});
