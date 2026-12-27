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

import {useContext} from 'react';
import {useTranslation} from 'react-i18next';
import {Button, Tooltip, Dropdown} from 'antd';
import {DownloadOutlined} from '@ant-design/icons';
import GraphAnalysisContext from '../../Context';

const TRIGGER = ['click'];

/** Tải thứ đang hiện trên hình về máy. File tự có tên theo đồ thị và ngày, không phải hỏi. */
const ExportData = ({buttonEnable, onExportJsonChange, onExportPngChange, tooltip}) => {
    const {t} = useTranslation();
    const {graph} = useContext(GraphAnalysisContext) ?? {};
    // Tiếng Thụy Điển viết ngày theo dạng 2026-12-31, xếp theo tên là đúng thứ tự.
    const fileName = () => `${graph ?? 'graph'} ${new Date().toLocaleDateString('sv')}`;
    const items = [
        {key: 'png', label: t('analysis.canvas.export_png'), onClick: () => onExportPngChange(fileName())},
        {key: 'json', label: t('analysis.canvas.export_json'), onClick: () => onExportJsonChange(fileName())},
    ];
    return (
        <Dropdown menu={{items}} placement='bottomLeft' trigger={TRIGGER} disabled={!buttonEnable}>
            <Tooltip placement='bottom' title={buttonEnable ? '' : tooltip}>
                <Button type='text' icon={<DownloadOutlined />} disabled={!buttonEnable}>{t('analysis.canvas.export')}</Button>
            </Tooltip>
        </Dropdown>
    );
};

export default ExportData;
