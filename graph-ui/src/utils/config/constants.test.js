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

import {Async_Task_Manipulations, Async_Task_Type, Async_Taskt_Status_Name, Filter_Task_Status, getTranslatedAsyncTaskConstants} from './constants';
import enAnalysis from '../../i18n/resources/en-US/modules/analysis.json';
import zhAnalysis from '../../i18n/resources/vi-VN/modules/analysis.json';

const t = key => key.split('.').reduce((value, part) => value && value[part], enAnalysis);
const zhT = key => key.split('.').reduce((value, part) => value && value[part], zhAnalysis);
const asyncTaskMaps = [
    Async_Task_Type,
    Async_Taskt_Status_Name,
    Filter_Task_Status,
    Async_Task_Manipulations,
];

describe('async task constants i18n keys', () => {
    it('keeps async task display maps as i18n keys instead of hard-coded text', () => {
        const values = asyncTaskMaps.flatMap(map => Object.values(map));

        values.forEach(value => {
            expect(value).toMatch(/^analysis\.async_task\./);
            expect(value).not.toMatch(/[\u4E00-\u9FFF]/);
        });
    });


    it('translates async task display constants through shared resources', () => {
        const enConstants = getTranslatedAsyncTaskConstants(t);
        const zhConstants = getTranslatedAsyncTaskConstants(zhT);

        expect(enConstants.taskTypeNames.gremlin).toBe('Gremlin Task');
        expect(enConstants.taskStatusNames.queued).toBe('Queued');
        expect(enConstants.taskManipulations.check_result).toBe('View Result');

        expect(zhConstants.taskTypeNames.gremlin).toBe('Truy vấn Gremlin');
        expect(zhConstants.taskStatusNames.queued).toBe('Đang chờ');
        expect(zhConstants.taskManipulations.check_result).toBe('Xem kết quả');
    });
});
