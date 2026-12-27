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

import {CaretRightOutlined, QuestionCircleOutlined} from '@ant-design/icons';
import {Button, Tooltip, Typography} from 'antd';
import classnames from 'classnames';
import {useTranslation} from 'react-i18next';
import Highlighter from 'react-highlight-words';
import c from './index.module.scss';

const AlgorithmNameHeader = ({icon, name, search, description, isRunning, isDisabled, onRun, selected}) => {
    const {t} = useTranslation();
    return (
        <div className={c.panelHeader}>
            <div className={classnames(c.panelHeaderIcon, {[c.panelHeaderIconHighlight]: selected})}>{icon}</div>
            <div className={c.panelHeaderName}>
                <Typography.Text ellipsis={{tooltip: name}}>
                    <Highlighter highlightClassName={c.highlight} searchWords={[selected ? name : search]} autoEscape textToHighlight={name} />
                </Typography.Text>
                <Tooltip placement='rightTop' title={description} trigger={['hover', 'focus']}>
                    <Button className={c.panelHeaderHelp} type='text' size='small' aria-label={description} icon={<QuestionCircleOutlined />}
                        onClick={event => event.stopPropagation()} onKeyDown={event => event.stopPropagation()} />
                </Tooltip>
            </div>
            <div className={c.panelHeaderRight}>
                <Tooltip placement='rightTop' title={isDisabled ? undefined : t('analysis.algorithm.run_shortcut')}>
                    <Button className={c.panelHeaderRunningButton} aria-label={`${t('analysis.algorithm.run')} ${name}`} type='primary' size='small'
                        loading={isRunning} disabled={isDisabled} icon={<CaretRightOutlined />} onClick={onRun} />
                </Tooltip>
            </div>
        </div>
    );
};

export default AlgorithmNameHeader;
