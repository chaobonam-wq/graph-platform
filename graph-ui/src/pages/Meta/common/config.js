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

import SelectedSolidArrowIcon from '../../../assets/icons/ic_arrow_selected.svg';
import NoSelectedSolidArrowIcon from '../../../assets/icons/ic_arrow.svg';
import SelectedSolidStraightIcon from '../../../assets/icons/ic_straight_selected.svg';
import NoSelectedSolidStraightIcon from '../../../assets/icons/ic_straight.svg';
import i18n from '../../../i18n';
import {KIND_COLORS as colorSchemas} from '../../../styles/palette';


const vertexSizeSchemas = [
    {label: i18n.t('schema.options.size_tiny'), value: 'TINY'},
    {label: i18n.t('schema.options.size_small'), value: 'SMALL'},
    {label: i18n.t('schema.options.size_normal'), value: 'NORMAL'},
    {label: i18n.t('schema.options.size_big'), value: 'BIG'},
    {label: i18n.t('schema.options.size_huge'), value: 'HUGE'},
];

const edgeSizeSchemas = [
    {label: i18n.t('schema.options.line_thick'), value: 'THICK'},
    {label: i18n.t('schema.options.size_normal'), value: 'NORMAL'},
    {label: i18n.t('schema.options.line_fine'), value: 'FINE'},
];

const idOptions = [
    {label: i18n.t('schema.options.id_primary'), value: 'PRIMARY_KEY'},
    {label: i18n.t('schema.options.id_auto'), value: 'AUTOMATIC'},
    {label: i18n.t('schema.options.id_string'), value: 'CUSTOMIZE_STRING'},
    {label: i18n.t('schema.options.id_number'), value: 'CUSTOMIZE_NUMBER'},
    {label: i18n.t('schema.options.id_uuid'), value: 'CUSTOMIZE_UUID'},
];

const dataTypeOptions = [
    'string',
    'boolean',
    'byte',
    'int',
    'long',
    'float',
    'double',
    'date',
    'uuid',
    'blob',
].map(item => ({label: i18n.t(`schema.options.type_${item}`), value: item === 'string' ? 'TEXT' : item.toUpperCase()}));

const cardinalityOptions = ['single', 'list', 'set'].map(item => ({label: i18n.t(`schema.options.many_${item}`), value: item.toUpperCase()}));

/** Chữ hiện trong bảng cho một kiểu dữ liệu hay một cách chứa giá trị. */
const optionLabel = (options, value) => options.find(option => option.value === value)?.label ?? value;

const edgeShapeSchemas = [
    {
        blackicon: NoSelectedSolidArrowIcon,
        blueicon: SelectedSolidArrowIcon,
        flag: true,
        shape: 'solid',
    },
    {
        blackicon: NoSelectedSolidStraightIcon,
        blueicon: SelectedSolidStraightIcon,
        flag: false,
        shape: 'solid',
    },
];

const attrOptions = [
    {label: i18n.t('schema.options.required'), value: false},
    {label: i18n.t('schema.options.nullable'), value: true},
];

const indexTypeOptions = [
    {label: i18n.t('schema.options.index_secondary'), value: 'SECONDARY'},
    {label: i18n.t('schema.options.index_range'), value: 'RANGE'},
    {label: i18n.t('schema.options.index_search'), value: 'SEARCH'},
    {label: 'SHARD', value: 'SHARD'},
    {label: i18n.t('schema.options.index_unique'), value: 'UNIQUE'},
];

export {
    colorSchemas,
    indexTypeOptions,
    edgeSizeSchemas,
    idOptions,
    vertexSizeSchemas,
    dataTypeOptions,
    cardinalityOptions,
    optionLabel,
    edgeShapeSchemas,
    attrOptions,
};
