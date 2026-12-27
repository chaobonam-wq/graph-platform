import {useEffect, useState} from 'react';
import {Alert, Progress} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../api';

const EVERY = 1_000;

/**
 * Theo dõi một việc chạy nền và báo khi nó xong.
 *
 * @param opens xong thì mời mở đồ thị, dành cho việc làm ra một đồ thị để xem
 */
const Watching = ({space, work, opens = false, onDone}) => {
    const {t} = useTranslation();
    const [task, setTask] = useState(null);

    useEffect(() => {
        let alive = true;
        let timer;
        const look = async () => {
            try {
                const answer = await api.operations.getTask(space, work.graph, work.task_id);
                if (!alive) return;
                if (answer?.status === 200) setTask(answer.data);
                if (['success', 'failed', 'cancelled'].includes(answer?.data?.task_status)) {
                    onDone();
                    return;
                }
            }
            catch {
                // Lần này không hỏi được thì lần sau hỏi lại.
            }
            if (alive) timer = window.setTimeout(look, EVERY);
        };
        look();
        return () => {
            alive = false;
            window.clearTimeout(timer);
        };
    }, [onDone, space, work]);

    const status = task?.task_status;
    if (status === 'success') return <Alert type='success' showIcon closable title={t('admin.backup.done', {name: task.task_name})} action={opens && <Link to={`/graphspace/${space}/graph/${work.graph}/detail`}>{t('admin.backup.open')}</Link>} style={{marginBottom: 16}} />;
    if (status === 'failed') return <Alert type='error' showIcon closable title={t('admin.backup.failed', {name: task.task_name})} description={task.task_result} style={{marginBottom: 16}} />;
    if (status === 'cancelled') return <Alert type='warning' showIcon closable title={t('admin.backup.cancelled')} style={{marginBottom: 16}} />;
    return <Alert type='info' showIcon title={task?.task_name ?? t('admin.backup.starting')} description={<Progress size='small' percent={task?.task_progress ?? 0} />} style={{marginBottom: 16}} />;
};

export default Watching;
