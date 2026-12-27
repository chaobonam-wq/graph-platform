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

import {InfoCircleOutlined, EllipsisOutlined} from '@ant-design/icons';
import {Typography, Button, Dropdown, Space, Card, Tooltip} from 'antd';
import {Link, useNavigate} from 'react-router-dom';
import style from './index.module.scss';
import {useCallback} from 'react';
import {useTranslation} from 'react-i18next';
import {getSpaceDisplayName} from '../../utils/format/displayName';
import {isKnownCount} from '../../utils/graph/graphStatistics';
import {writeDay} from '../../utils/format/moment';

const TitleField = ({item, onKeyDown}) => {
    const {t} = useTranslation();
    const displayName = getSpaceDisplayName(item.name, item.nickname, t);

    return (
        <div className={style.card_title}>
            <Typography.Text
                className={style.card_title_text}
                ellipsis={{tooltip: displayName}}
                title={`${displayName}`}
                aria-label={displayName}
                onKeyDown={onKeyDown}
                role='button'
                tabIndex={0}
            >{displayName}
            </Typography.Text>
            <div className={style.subtitle}>
                {item.default && item.name !== 'DEFAULT' && (
                    <span className={style.default}>{t('graphspace.card.set_default')}</span>
                )}
                {t('graphspace.card.created')} {writeDay(item.create_time) ?? '--'}
            </div>
        </div>
    );
};

const GraphSpaceCard = ({
    item,
    editGraphspace,
    deleteGraphspace,
    canUpdate = true,
    canDelete = true,
}) => {
    const navigate = useNavigate();
    const {t} = useTranslation();

    const handleGotoGraph = useCallback(() => {
        navigate(`/graphspace/${item.name}`);
    }, [item, navigate]);

    const handleCardClick = useCallback(event => {
        // Portal contents still bubble through the card's React tree, including
        // tooltip arrows outside their semantic content. They do not navigate.
        if (!event.currentTarget.contains(event.target)
            || event.target.closest('a, button, [role="menu"], [role="menuitem"]')) {
            return;
        }
        handleGotoGraph();
    }, [handleGotoGraph]);

    const handleEnterClick = useCallback(event => {
        // Preserve the anchor's native modified/middle-click behavior while
        // ordinary activation uses the client router without a full reload.
        if (event.defaultPrevented || event.button !== 0
            || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
            return;
        }
        event.preventDefault();
        handleGotoGraph();
    }, [handleGotoGraph]);

    const handleEdit = useCallback(() => {
        editGraphspace(item);
    }, [item, editGraphspace]);

    const handleDelete = useCallback(() => {
        deleteGraphspace(item);
    }, [deleteGraphspace, item]);

    const handleGotoGraphKeyDown = useCallback(event => {
        if (event.key === 'Enter' || event.key === ' ') {
            event.preventDefault();
            handleGotoGraph();
        }
    }, [handleGotoGraph]);

    const getMenu = item => {
        const schema = {
            key: 'schema',
            label: (
                <Link to={`/graphspace/${item.name}/schema`}>
                    {t('common.action.schema_manage')}
                </Link>
            ),
        };
        return {
            items: [
                schema,
                ...(canUpdate || item.admin ? [{
                    key: 'edit',
                    label: t('common.action.edit'),
                    onClick: handleEdit,
                }] : []),
                ...(canDelete ? [{
                    key: 'delete',
                    disabled: item.default,
                    label: (item.default)
                        ? <span className={style.disable}>{t('common.action.delete')}</span>
                        : t('common.action.delete'),
                    onClick: item.default ? undefined : handleDelete,
                }] : []),
            ],
        };
    };

    const statisticDate = item.statistic?.date;
    const hasStatistics = isKnownCount(item.statistic?.vertex) && isKnownCount(item.statistic?.edge);

    return (
        <Card styles={{header: {
                backgroundImage: 'linear-gradient(180deg, '
                    + 'rgba(11,110,117,0.10) 0%, rgba(11,110,117,0.00) 100%)',
                borderBottom: 0,
                minHeight: 93,
                paddingLeft: 20,
            }, body: {
                padding: '0 24px 24px 20px',
            }}}
            className={style.card}
            onClick={handleCardClick}
            title={(
                <TitleField
                    item={item}
                    onKeyDown={handleGotoGraphKeyDown}
                />
            )}


            extra={(
                <Space.Compact>
                    <Button href={`/graphspace/${item.name}`} onClick={handleEnterClick}>
                        {t('graphspace.card.enter')}
                    </Button>
                    <Dropdown menu={getMenu(item)} trigger={['click']}>
                        <Button icon={<EllipsisOutlined />} aria-label={t('common.action.more')} />
                    </Dropdown>
                </Space.Compact>
            )}
            actions={hasStatistics ? [
                    <Space key="1" size={8} wrap>
                        <span>{t('graphspace.card.vertex')}: {item.statistic.vertex}</span>
                        <span>{t('graphspace.card.edge')}: {item.statistic.edge}</span>
                        <Typography.Text type='secondary'>
                            {statisticDate
                                ? t('graphspace.card.daily_snapshot', {date: statisticDate})
                                : t('graphspace.card.daily_update')}
                        </Typography.Text>
                        <Tooltip title={(
                            <>
                                <div>{t('graphspace.card.daily_update')}</div>
                                {statisticDate && (
                                    <div>{t('graphspace.card.last_update', {
                                        date: statisticDate,
                                    })}
                                    </div>
                                )}
                            </>
                        )}
                            trigger={['hover', 'focus', 'click']}
                        >
                            <Button
                                type='text'
                                size='small'
                                aria-label={t('graphspace.card.statistic_help')}
                                icon={<InfoCircleOutlined />}
                            />
                        </Tooltip>
                    </Space>,
                ] : undefined}
        >
            <div
                className={style.card_content}
                onKeyDown={handleGotoGraphKeyDown}
                role='button'
                tabIndex={0}
            >
                <ul className={style.list}>
                    <li>{t('graphspace.card.graph_id', {name: item.name})}</li>
                    <li>
                        {t('graphspace.card.max_graph')}
                        {item.max_graph_number}
                    </li>
                </ul>
            </div>
        </Card>
    );
};

export default GraphSpaceCard;
