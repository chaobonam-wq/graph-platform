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

import {Link} from 'react-router-dom';
import {useTranslation} from 'react-i18next';
import {isDataImportEnabled} from '../../utils/config/config';
import style from './index.module.scss';

const ITEMS = [{key: 'task', label: 'data_preparation.import', to: '/task'}, {key: 'datasource', label: 'data_preparation.datasource', to: '/source'}];

/** Chuyển giữa các lượt nhập và các nguồn dữ liệu. */
const DataPreparationNav = ({active}) => {
    const {t} = useTranslation();
    if (!isDataImportEnabled()) return null;
    return (
        <nav className={style.journeyNav} aria-label={t('data_preparation.journey')}>
            <ol className={style.steps}>
                {ITEMS.map(({key, label, to}) => (
                    <li key={key} className={style.step}>
                        <Link className={key === active ? style.active : undefined} to={to} aria-current={key === active ? 'page' : undefined}>{t(label)}</Link>
                    </li>
                ))}
            </ol>
        </nav>
    );
};

export default DataPreparationNav;
