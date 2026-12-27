/** Các việc nhập dữ liệu của một đồ thị. */

import {useCallback, useState} from 'react';
import {Button, Input, Modal, Space, Table} from 'antd';
import {DownloadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link, useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import Choices from '../../../components/Choices';
import DataPreparationNav from '../../../components/DataPreparationNav';
import LoadFailed from '../../../components/LoadFailed';
import PageHeader from '../../../components/PageHeader';
import SelectedRows from '../../../components/SelectedRows';
import useChosen from '../../../customHook/ui/useChosen';
import useLoad from '../../../customHook/request/useLoad';
import usePages from '../../../customHook/request/usePages';
import useRepeat from '../../../customHook/request/useRepeat';
import {number} from '../../../utils/format/units';
import AddData from './transfer/AddData';
import ExportForm from './transfer/ExportForm';
import {resumable, running} from './mapping';
import RunStatus from './run/RunStatus';
import ScheduleText from './run/ScheduleText';
import useRun from './run/useRun';
import useWays from './transfer/useWays';
import useTarget from '../../../customHook/graph/useTarget';
import c from '../index.module.scss';

const Imports = () => {
    const {t, i18n: {language}} = useTranslation();
    const {space, graph, query: target} = useTarget();
    const ways = useWays(space, graph);
    const navigate = useNavigate();
    const [query, setQuery] = useState('');
    const pages = usePages();
    const {page, size, first} = pages;
    const [exporting, setExporting] = useState(false);
    const load = useCallback(() => (space && graph ? api.ingest.watchImports(space, graph, {query, page_no: page, page_size: size}) : null), [graph, page, query, size, space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const run = useRun(space, graph, reload);
    const removed = () => {
        first();
        reload();
    };
    const chosen = useChosen(job => job.editable, removed);
    // Việc tạo trước thường là việc ghi đỉnh, phải chạy trước việc ghi cạnh nối các đỉnh đó.
    const runChosen = () => chosen.each(job => api.ingest.runImport(space, graph, job.id, false, true));
    const removeChosen = () => Modal.confirm({
        title: t('ingest.job.delete_chosen', {count: chosen.rows.length}),
        content: t('ingest.job.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: () => chosen.each(job => api.ingest.deleteImport(space, graph, job.id, true)),
    });
    const active = (data?.records ?? []).some(job => running(job.last_run));
    useRepeat(active, reload);
    const edit = id => navigate(`/task/edit${target}${id ? `&id=${id}` : ''}`);

    if (data?.total === 0 && !query) {
        return (
            <>
                <PageHeader title={t('ingest.job.title')}><DataPreparationNav active='task' /></PageHeader>
                <div className={c.page}>
                    <div className={c.section}><h3>{t('ingest.job.start')}</h3></div>
                    <Choices label={t('ingest.job.start')} items={ways} />
                    <p className={c.below}>
                        {t('ingest.export.instead')}
                        <Button type='link' onClick={() => setExporting(true)}>{t('ingest.export.title')}</Button>
                    </p>
                </div>
                {exporting && <ExportForm space={space} graph={graph} onClose={() => setExporting(false)} />}
            </>
        );
    }
    return (
        <>
            <PageHeader title={t('ingest.job.title')}><DataPreparationNav active='task' /></PageHeader>
            <div className={c.page}>
                <div className={c.bar}>
                    <Input.Search
                        allowClear
                        className={c.search}
                        placeholder={t('ingest.search')}
                        onSearch={text => {
                            setQuery(text);
                            first();
                        }}
                    />
                    <AddData space={space} graph={graph} />
                    <Button icon={<DownloadOutlined />} onClick={() => setExporting(true)}>{t('ingest.export.title')}</Button>
                </div>
                <LoadFailed load={list} />
                <SelectedRows chosen={chosen}>
                    <Button onClick={runChosen}>{t('ingest.run.start')}</Button>
                    <Button danger onClick={removeChosen}>{t('common.action.delete')}</Button>
                </SelectedRows>
                <Table
                    rowKey='id'
                    loading={loading && !active}
                    dataSource={data?.records}
                    rowSelection={chosen.table}
                    pagination={pages.of(data?.total)}
                    scroll={{x: 930}}
                    locale={{emptyText: t(query ? 'ingest.job.not_found' : 'ingest.job.empty')}}
                    columns={[
                        {title: t('ingest.job.name'), render: (_, row) => <Link to={`/task/detail/${row.id}${target}`}>{row.name}</Link>},
                        {title: t('ingest.job.source'), width: 100, render: (_, row) => <>{row.datasource_name !== row.name && row.datasource_name} <small className={c.type}>{t(`ingest.source.short.${row.datasource_type}`)}</small></>},
                        {title: t('ingest.schedule.title'), width: 110, render: (_, row) => <ScheduleText job={row} />},
                        {title: t('ingest.run.last'), width: 160, render: (_, row) => <RunStatus run={row.last_run} />},
                        {title: t('ingest.run.rows_read'), width: 85, align: 'right', render: (_, row) => row.last_run && number(row.last_run.rows_read, language)},
                        {title: t('ingest.run.rows_failed'), width: 80, align: 'right', render: (_, row) => row.last_run && number(row.last_run.rows_failed, language)},
                        {
                            title: t('admin.action'),
                            width: 170,
                            render: (_, row) => (
                                <Space size={0}>
                                    {running(row.last_run)
                                        ? <Button type='link' size='small' onClick={() => run.stop(row)}>{t('ingest.run.stop')}</Button>
                                        : <Button type='link' size='small' onClick={() => run.start(row)}>{t('ingest.run.start')}</Button>}
                                    {resumable(row.last_run) && <Button type='link' size='small' onClick={() => run.start(row, true)}>{t('ingest.run.resume')}</Button>}
                                    {row.editable && !running(row.last_run) && <Button type='link' size='small' onClick={() => edit(row.id)}>{t('common.action.edit')}</Button>}
                                    {row.editable && !running(row.last_run) && <Button type='link' size='small' danger onClick={() => run.remove(row, removed)}>{t('common.action.delete')}</Button>}
                                </Space>
                            ),
                        },
                    ]}
                />
            </div>
            {exporting && <ExportForm space={space} graph={graph} onClose={() => setExporting(false)} />}
        </>
    );
};

export default Imports;
