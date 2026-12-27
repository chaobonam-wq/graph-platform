/** Dạng câu nào chiếm nhiều thời gian của máy chủ nhất, để biết nên sửa câu nào trước. */

import {useCallback, useState} from 'react';
import {Button, Input, Select, Table, Tag, Tooltip} from 'antd';
import {ReloadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import {readRun} from '../../../modules/algorithm/algorithmsForm/runText';
import {matches} from '../../../utils/query/search';
import {writeTime} from '../../../utils/format/moment';
import {number, percent, took} from '../../../utils/format/units';
import c from '../index.module.scss';

const PERIODS = [1, 24, 24 * 7, 24 * 30];
const LANGUAGES = {CYPHER: 'Cypher', GREMLIN: 'Gremlin'};

const by = field => (first, second) => first[field] - second[field];

/** Thuật toán được ghi dưới dạng JSON, người đọc chỉ cần tên của nó. */
const algorithm = (shape, t) => {
    const run = readRun(shape);
    return run ? t(`analysis.algorithm.${run.engine}.name.${run.algorithm.name}`) : shape;
};

const Costly = () => {
    const {t, i18n: {language}} = useTranslation();
    const [hours, setHours] = useState(24);
    const [filter, setFilter] = useState('');
    const all = useLoad(useCallback(() => api.operations.getCostlyQueries(hours), [hours]));
    const {data, loading, reload} = all;
    const time = value => took(value, t, language);
    const rows = (data ?? []).filter(row => matches(`${row.place} ${row.shape}`, filter));

    return (
        <>
            <p className={c.note}>{t('admin.costly.note')}</p>
            <div className={c.bar}>
                <Select
                    value={hours}
                    onChange={setHours}
                    style={{width: 180}}
                    aria-label={t('admin.costly.period')}
                    options={PERIODS.map(value => ({value, label: t(`admin.costly.last_${value}`)}))}
                />
                <Input.Search allowClear value={filter} onChange={event => setFilter(event.target.value)} placeholder={t('admin.costly.search')} style={{width: 280}} />
                <Button className={c.push} icon={<ReloadOutlined />} onClick={reload}>{t('admin.refresh')}</Button>
            </div>
            <LoadFailed load={all} style={{marginBottom: 16}} />
            <Table
                size='small'
                rowKey={row => `${row.space}/${row.graph}/${row.language}/${row.shape}`}
                loading={loading}
                dataSource={rows}
                pagination={{pageSize: 20, hideOnSinglePage: true, showSizeChanger: false}}
                locale={{emptyText: t('admin.costly.empty')}}
                scroll={{x: 960}}
                columns={[
                    {title: t('admin.costly.query'), dataIndex: 'shape', render: (shape, row) => (
                        <>
                            <span className={c.code}>{row.language === 'ALGORITHM' ? algorithm(shape, t) : shape}</span>
                            <small className={c.under}>
                                <Tag>{LANGUAGES[row.language] ?? t('admin.costly.algorithm')}</Tag>{row.place} · {t('admin.costly.last_run', {time: writeTime(row.last_run)})}
                            </small>
                        </>
                    )},
                    {title: <Tooltip title={t('admin.costly.share_note')}>{t('admin.costly.share')}</Tooltip>, dataIndex: 'share', width: 145, sorter: by('total'), render: (share, row) => (
                        <div className={c.share}>
                            <span>{time(row.total)} <small>({percent(share, language)})</small></span>
                            <i style={{width: `${Math.max(2, share * 100)}%`}} />
                        </div>
                    )},
                    {title: t('admin.costly.times'), dataIndex: 'times', width: 85, align: 'right', sorter: by('times'), render: value => number(value, language)},
                    {title: t('admin.costly.average'), dataIndex: 'average', width: 110, align: 'right', sorter: by('average'), render: time},
                    {title: t('admin.costly.longest'), dataIndex: 'longest', width: 110, align: 'right', sorter: by('longest'), render: time},
                    {title: <Tooltip title={t('admin.costly.reads_note')}>{t('admin.costly.reads')}</Tooltip>, dataIndex: 'reads', width: 125, align: 'right', sorter: by('reads'),
                        render: value => (value > 0 ? number(value, language) : '—')},
                    {title: t('admin.costly.failed'), dataIndex: 'failed', width: 80, align: 'right', sorter: by('failed'), render: value => (value > 0 ? <Tag color='error'>{number(value, language)}</Tag> : 0)},
                    {title: t('admin.action'), width: 105, render: (_, row) => LANGUAGES[row.language] && (
                        <Link
                            to={`/gremlin/${row.space}/${row.graph}?language=${row.language.toLowerCase()}`}
                            state={{query: row.sample, explain: row.language === 'CYPHER'}}
                        >
                            {t(row.language === 'CYPHER' ? 'admin.costly.why' : 'admin.running.see')}
                        </Link>
                    )},
                ]}
            />
        </>
    );
};

export default Costly;
