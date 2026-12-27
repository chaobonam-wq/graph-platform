/** Các bản sao lưu của một không gian. Việc sao lưu và khôi phục chạy ở nền, màn hình này theo dõi tới khi xong. */

import {useCallback, useState} from 'react';
import {Alert, Button, message, Modal, Space, Table, Tag, Upload} from 'antd';
import {CalendarOutlined, SaveOutlined, UploadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import {useAuthContext} from '../../../auth/AuthContext';
import GraphSelect from '../../../components/GraphSelect';
import LoadFailed from '../../../components/LoadFailed';
import SpaceSelect from '../../../components/SpaceSelect';
import useLoad from '../../../customHook/request/useLoad';
import PlanForm from './PlanForm';
import RestoreForm from './RestoreForm';
import Watching from '../Watching';
import {describePlan} from './plan';
import {size} from '../../../utils/format/units';
import {writeTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

const Backups = () => {
    const {t, i18n: {language}} = useTranslation();
    const {hasCapability} = useAuthContext();
    const [space, setSpace] = useState('');
    const [graph, setGraph] = useState();
    const [graphName, setGraphName] = useState('');
    const [page, setPage] = useState(1);
    const [works, setWorks] = useState([]);
    const [planning, setPlanning] = useState(false);
    const [restoring, setRestoring] = useState(null);
    const [uploading, setUploading] = useState(false);
    const load = useCallback(() => (space ? api.operations.getBackups(space, {graph, page_no: page, page_size: 10}) : null), [graph, page, space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const loadPlan = useCallback(() => (space && graph ? api.operations.getPlan(space, graph) : null), [graph, space]);
    const {data: plan, reload: reloadPlan} = useLoad(loadPlan);

    const choose = useCallback(next => {
        setSpace(next);
        setGraph(undefined);
        setPage(1);
        setWorks([]);
    }, []);
    const start = async () => {
        const answer = await api.operations.createBackup(space, graph);
        if (answer?.status === 200) setWorks(old => [...old, answer.data]);
    };
    const upload = async file => {
        setUploading(true);
        try {
            const answer = await api.operations.uploadBackup(space, file);
            if (answer?.status !== 200) return;
            message.success(t('common.msg.success'));
            reload();
        }
        finally {
            setUploading(false);
        }
    };
    const remove = backup => Modal.confirm({
        title: t('admin.backup.delete_title', {name: backup.nickname, time: writeTime(backup.created_at)}),
        content: t('admin.backup.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.operations.deleteBackup(space, backup.id);
            if (answer?.status === 200) reload();
        },
    });

    return (
        <>
            <div className={c.bar}>
                <SpaceSelect value={space} onChange={choose} />
                <GraphSelect
                    allowClear
                    space={space}
                    placeholder={t('admin.backup.every_graph')}
                    value={graph}
                    onChange={(next, option) => {
                        setGraph(next);
                        setGraphName(option?.label ?? '');
                        setPage(1);
                    }}
                />
                <Button type='primary' icon={<SaveOutlined />} disabled={!graph} onClick={start}>{t('admin.backup.create')}</Button>
                <Button icon={<CalendarOutlined />} disabled={!graph} onClick={() => setPlanning(true)}>{t('admin.backup.plan')}</Button>
                {hasCapability('operations_read') && (
                    <Upload
                        accept='.zip'
                        showUploadList={false}
                        beforeUpload={file => {
                            upload(file);
                            return false;
                        }}
                    >
                        <Button icon={<UploadOutlined />} loading={uploading} disabled={!space}>{t('admin.backup.upload')}</Button>
                    </Upload>
                )}
            </div>
            <p className={c.note}>{graph ? describePlan(plan, t) : t('admin.backup.choose')}</p>
            {graph && plan?.last?.status === 'FAILED' && <Alert type='error' showIcon title={t('admin.plan.last_failed', {time: writeTime(plan.last.updated_at)})} description={plan.last.error} style={{marginBottom: 16}} />}
            {works.map(work => <Watching key={work.task_id} space={space} work={work} opens={work.opens} onDone={reload} />)}
            <LoadFailed load={list} />
            <Table
                rowKey='id'
                loading={loading}
                dataSource={data?.records}
                pagination={{current: page, pageSize: 10, total: data?.total, onChange: setPage, hideOnSinglePage: true}}
                locale={{emptyText: t('admin.backup.empty')}}
                columns={[
                    {title: t('admin.role.graph'), render: (_, row) => <>{row.nickname} {!row.graph_exists && <Tag color='warning'>{t('admin.backup.graph_deleted')}</Tag>}</>},
                    {title: t('admin.created_at'), dataIndex: 'created_at', width: 180, render: writeTime},
                    {title: t('admin.graph.size'), dataIndex: 'size', width: 110, align: 'right', render: value => size(value, language)},
                    {title: t('admin.backup.by'), width: 170, render: (_, row) => (row.automatic ? t('admin.backup.automatic') : row.creator)},
                    {
                        title: t('admin.action'),
                        width: 250,
                        render: (_, row) => (
                            <Space>
                                <Button type='link' size='small' onClick={() => setRestoring(row)}>{t('admin.backup.restore')}</Button>
                                <Button type='link' size='small' href={api.operations.backupFile(space, row.id)}>{t('admin.backup.download')}</Button>
                                <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>
                            </Space>
                        ),
                    },
                ]}
            />
            {planning && (
                <PlanForm
                    space={space}
                    graph={graph}
                    title={graphName}
                    onClose={saved => {
                        setPlanning(false);
                        if (saved) reloadPlan();
                    }}
                />
            )}
            {restoring && (
                <RestoreForm
                    space={space}
                    backup={restoring}
                    onClose={work => {
                        setRestoring(null);
                        if (work) setWorks(old => [...old, {...work, opens: true}]);
                    }}
                />
            )}
        </>
    );
};

export default Backups;
