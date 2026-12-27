/** Một việc nhập: đang chạy tới đâu, những lần chạy trước, và các dòng hỏng. */

import {useCallback, useState} from 'react';
import {Alert, Button, Descriptions, Modal, Skeleton, Space, Table} from 'antd';
import {useTranslation} from 'react-i18next';
import {useNavigate, useParams} from 'react-router-dom';
import * as api from '../../../../api';
import LoadFailed from '../../../../components/LoadFailed';
import PageHeader from '../../../../components/PageHeader';
import useLoad from '../../../../customHook/request/useLoad';
import useRepeat from '../../../../customHook/request/useRepeat';
import {number} from '../../../../utils/format/units';
import {resumable, running} from '../mapping';
import RowsTable from '../../RowsTable';
import RunStatus from './RunStatus';
import ScheduleText from './ScheduleText';
import useRun from './useRun';
import useTarget from '../../../../customHook/graph/useTarget';
import {writeExactTime, writeTime} from '../../../../utils/format/moment';
import c from '../../index.module.scss';

const Errors = ({space, graph, job, run, onClose}) => {
    const {t} = useTranslation();
    const load = useCallback(() => api.ingest.getErrors(space, graph, job.id, run.id), [graph, job, run, space]);
    const {data, loading} = useLoad(load);
    const columns = [...new Set((data ?? []).flatMap(row => Object.keys(row.cells)))].filter(column => !column.startsWith('~'));
    return (
        <Modal
            open
            width={960}
            title={t('ingest.run.errors')}
            loading={loading && !data}
            onCancel={onClose}
            footer={<Button type='primary' href={api.ingest.errorFile(space, graph, job.id, run.id)}>{t('ingest.run.download_errors')}</Button>}
        >
            <p className={c.note}>{t('ingest.run.errors_note')}</p>
            {data && <RowsTable showProblem columns={columns} rows={data.map(row => ({...row, place: row.cells['~dòng'] ?? row.place, problem: row.cells['~lỗi'] ?? row.problem}))} />}
        </Modal>
    );
};

const ImportDetail = () => {
    const {t, i18n: {language}} = useTranslation();
    const {taskid: id} = useParams();
    const navigate = useNavigate();
    const {space, graph, query: target} = useTarget();
    const [page, setPage] = useState(1);
    const [looking, setLooking] = useState(null);
    const loadJob = useCallback(() => (space && graph ? api.ingest.getImport(space, graph, id) : null), [graph, id, space]);
    const found = useLoad(loadJob);
    const {data: job, failed, reload: reloadJob} = found;
    const loadRuns = useCallback(() => (space && graph ? api.ingest.getRuns(space, graph, id, {page_no: page, page_size: 10}) : null), [graph, id, page, space]);
    const {data: runs, reload: reloadRuns} = useLoad(loadRuns);
    const reload = useCallback(() => {
        reloadJob();
        reloadRuns();
    }, [reloadJob, reloadRuns]);
    const run = useRun(space, graph, reload);
    const last = job?.last_run;
    const active = running(last);
    useRepeat(active, reload);
    const count = value => number(value, language);

    return (
        <>
            <PageHeader
                title={job?.name ?? t('ingest.job.title')}
                onBack={() => navigate(`/task${target}`)}
                extra={job && (
                    <Space wrap>
                        {last?.vertices > 0 && <Button type='primary' onClick={() => navigate(`/explore${target}`)}>{t('ingest.job.look')}</Button>}
                        {active ? <Button onClick={() => run.stop(job)}>{t('ingest.run.stop')}</Button> : <Button type={last?.vertices > 0 ? 'default' : 'primary'} onClick={() => run.start(job)}>{t('ingest.run.start')}</Button>}
                        {resumable(last) && <Button onClick={() => run.start(job, true)}>{t('ingest.run.resume')}</Button>}
                        {job.editable && <Button disabled={active} onClick={() => navigate(`/task/edit${target}&id=${id}`)}>{t('common.action.edit')}</Button>}
                        {job.editable && <Button danger disabled={active} onClick={() => run.remove(job, () => navigate(`/task${target}`))}>{t('common.action.delete')}</Button>}
                    </Space>
                )}
            />
            <div className={c.page}>
                <LoadFailed load={found} />
                {!job && !failed && <Skeleton active />}
                {job && (
                    <Descriptions
                        size='small'
                        column={{xs: 1, md: 2, xl: 3}}
                        style={{marginBottom: 20}}
                        styles={{content: {wordBreak: 'normal', overflowWrap: 'normal'}}}
                        items={[
                            {key: 'source', label: t('ingest.job.source'), children: `${job.datasource_name} (${t(`ingest.source.types.${job.datasource_type}`)})`},
                            {key: 'schedule', label: t('ingest.schedule.title'), children: <ScheduleText job={job} />},
                            {key: 'next', label: t('ingest.schedule.next'), children: writeTime(job.next_at) ?? '–'},
                            {key: 'new', label: t('ingest.schedule.only_new'), children: t(job.only_new ? 'ingest.yes' : 'ingest.no')},
                            {key: 'creator', label: t('ingest.creator'), children: job.creator},
                            {key: 'labels', span: 'filled', label: t('ingest.job.writes'), children: [...new Set([...job.mapping.vertices, ...job.mapping.edges].map(rule => rule.label))].join(', ')},
                        ]}
                    />
                )}
                {last?.message && !active && <Alert type={last.status === 'FAILED' ? 'error' : 'info'} showIcon title={last.message} style={{marginBottom: 16}} />}
                <Table
                    rowKey='id'
                    size='small'
                    dataSource={runs?.records}
                    pagination={{current: page, pageSize: 10, total: runs?.total, onChange: setPage, hideOnSinglePage: true}}
                    locale={{emptyText: t('ingest.run.none')}}
                    columns={[
                        {title: t('ingest.run.started_at'), dataIndex: 'started_at', width: 180, render: writeExactTime},
                        {title: t('ingest.run.state'), render: (_, row) => <RunStatus run={row} />},
                        {title: t('ingest.run.rows_read'), dataIndex: 'rows_read', align: 'right', render: count},
                        {title: t('ingest.run.vertices'), dataIndex: 'vertices', align: 'right', render: count},
                        {title: t('ingest.run.edges'), dataIndex: 'edges', align: 'right', render: count},
                        {
                            title: t('ingest.run.rows_failed'),
                            align: 'right',
                            render: (_, row) => (row.rows_failed > 0 ? <Button type='link' size='small' danger onClick={() => setLooking(row)}>{count(row.rows_failed)}</Button> : 0),
                        },
                        {title: t('ingest.run.by'), dataIndex: 'creator', width: 130},
                        {title: t('ingest.run.updated_at'), dataIndex: 'updated_at', width: 180, render: writeExactTime},
                    ]}
                />
            </div>
            {looking && <Errors space={space} graph={graph} job={job} run={looking} onClose={() => setLooking(null)} />}
        </>
    );
};

export default ImportDetail;
