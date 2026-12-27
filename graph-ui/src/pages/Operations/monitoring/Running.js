/** Những câu truy vấn và tác vụ đang chạy trên cả máy chủ. */

import {useEffect} from 'react';
import {Button, message, Modal, Progress, Table, Tag} from 'antd';
import {ReloadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import {number, span} from '../../../utils/format/units';
import {writeTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

const EVERY = 3_000;

const loadAll = async () => {
    const answers = await Promise.all([api.operations.getRunning(), api.operations.getTasks(), api.operations.getFailedTasks()]);
    const wrong = answers.find(answer => answer?.status !== 200);
    if (answers.some(answer => answer?.status !== 200)) return wrong;
    const [queries, tasks, failed] = answers.map(answer => answer.data);
    return {status: 200, data: {queries, tasks, failed}};
};

const Running = () => {
    const {t, i18n: {language}} = useTranslation();
    const all = useLoad(loadAll);
    const {data, loading, reload} = all;

    useEffect(() => {
        const timer = window.setInterval(() => document.visibilityState === 'visible' && reload(), EVERY);
        return () => window.clearInterval(timer);
    }, [reload]);

    const stop = (title, work) => Modal.confirm({
        title,
        content: t('admin.running.stop_note'),
        okText: t('admin.running.stop'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await work();
            if (answer?.status === 200) message.success(t('admin.running.stopped'));
            reload();
        },
    });

    return (
        <>
            <div className={c.bar}>
                <h3 style={{margin: 0}}>{t('admin.running.queries')}</h3>
                <Button className={c.push} icon={<ReloadOutlined />} onClick={reload}>{t('admin.refresh')}</Button>
            </div>
            <LoadFailed load={all} style={{marginBottom: 16}} />
            <Table
                size='small'
                rowKey='id'
                loading={loading && !data}
                dataSource={data?.queries}
                pagination={{hideOnSinglePage: true}}
                locale={{emptyText: t('admin.running.no_query')}}
                columns={[
                    {title: t('admin.audit.username'), dataIndex: 'username', width: 130},
                    {title: t('admin.audit.place'), dataIndex: 'place', width: 200},
                    {title: t('admin.running.content'), dataIndex: 'content', render: (text, row) => <span className={c.code}>{row.background && <Tag>{t('admin.running.background')}</Tag>}{text}</span>},
                    {title: t('admin.running.time'), dataIndex: 'milliseconds', width: 130, render: value => span(value, t)},
                    {title: t('admin.running.reads'), dataIndex: 'reads', width: 120, align: 'right', render: value => number(value, language)},
                    {title: t('admin.action'), width: 90, render: (_, row) => <Button type='link' size='small' danger onClick={() => stop(t('admin.running.stop_query'), () => api.operations.stopQuery(row.id))}>{t('admin.running.stop')}</Button>},
                ]}
            />
            <h3 style={{marginTop: 24}}>{t('admin.running.tasks')}</h3>
            <Table
                size='small'
                rowKey='id'
                loading={loading && !data}
                dataSource={data?.tasks}
                pagination={{hideOnSinglePage: true}}
                locale={{emptyText: t('admin.running.no_task')}}
                columns={[
                    {title: '#', dataIndex: 'id', width: 80},
                    {title: t('admin.audit.username'), dataIndex: 'creator', width: 130},
                    {title: t('admin.audit.place'), dataIndex: 'place', width: 200},
                    {title: t('admin.running.task'), dataIndex: 'name'},
                    {title: t('admin.running.progress'), width: 160, render: (_, row) => (row.status === 'NEW' ? <Tag>{t('admin.running.waiting')}</Tag> : <Progress size='small' percent={row.progress} />)},
                    {title: t('admin.created_at'), dataIndex: 'created_at', width: 170, render: writeTime},
                    {title: t('admin.action'), width: 90, render: (_, row) => !row.system && <Button type='link' size='small' danger onClick={() => stop(t('admin.running.stop_task'), () => api.operations.cancelTask(row.space, row.graph, row.id))}>{t('admin.running.stop')}</Button>},
                ]}
            />
            <h3 style={{marginTop: 24}}>{t('admin.running.failed')}</h3>
            <Table
                size='small'
                rowKey='id'
                loading={loading && !data}
                dataSource={data?.failed}
                pagination={{hideOnSinglePage: true}}
                locale={{emptyText: t('admin.running.no_failed')}}
                columns={[
                    {title: '#', dataIndex: 'id', width: 80},
                    {title: t('admin.audit.username'), dataIndex: 'creator', width: 130},
                    {title: t('admin.audit.place'), dataIndex: 'place', width: 200},
                    {title: t('admin.running.task'), dataIndex: 'name', width: 260},
                    {title: t('admin.running.problem'), dataIndex: 'problem'},
                    {title: t('admin.running.failed_at'), dataIndex: 'updated_at', width: 170, render: writeTime},
                    {title: t('admin.action'), width: 90, render: (_, row) => <Link to={`/asyncTasks/${row.space}/${row.graph}?taskId=${row.id}`}>{t('admin.running.see')}</Link>},
                ]}
            />
        </>
    );
};

export default Running;
