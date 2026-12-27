import {useCallback} from 'react';
import {Alert, Button, Progress, Space} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link, useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import useRepeat from '../../../customHook/request/useRepeat';
import {number} from '../../../utils/format/units';
import {running} from '../job/mapping';
import RunStatus from '../job/run/RunStatus';
import page from '../index.module.scss';
import Step from './Step';
import c from './index.module.scss';

/** Máy chủ dựng tối đa ngần này bảng một lượt, và các việc mới lập luôn đứng đầu danh sách. */
const MOST = 100;

const total = (runs, count) => runs.reduce((sum, run) => sum + count(run), 0);

/** Tiến độ của cả loạt việc nhập vừa lập, khỏi phải tự cộng từng dòng của danh sách. */
const BuildResult = ({space, graph, target, jobs}) => {
    const {t, i18n: {language}} = useTranslation();
    const navigate = useNavigate();
    const load = useLoad(useCallback(() => api.ingest.watchImports(space, graph, {page_no: 1, page_size: MOST}), [graph, space]));
    const mine = (load.data?.records ?? []).filter(({id}) => jobs.some(job => job.id === id));
    const done = mine.filter(({last_run: run}) => run && !running(run));
    const finished = mine.length > 0 && done.length === mine.length;
    useRepeat(!finished, load.reload);
    const runs = mine.map(({last_run: run}) => run).filter(Boolean);
    const rows = number(total(runs, run => run.rows_read), language);
    const failed = total(runs, run => run.rows_failed);
    const wrong = done.filter(({last_run: run}) => run.status !== 'SUCCESS' || run.rows_failed > 0);
    return (
        <Step title={t(finished ? 'ingest.result.finished' : 'ingest.result.running')}>
            <LoadFailed load={load} />
            <Progress className={c.progress} percent={Math.round(done.length / jobs.length * 100)} status={finished ? wrong.length > 0 ? 'normal' : 'success' : 'active'} />
            <p>{t('ingest.result.sofar', {done: done.length, count: jobs.length, rows})}</p>
            {!finished && <p className={page.note}>{t('ingest.result.may_leave')}</p>}
            {wrong.length > 0 && (
                <Alert
                    type='warning'
                    showIcon
                    title={t('ingest.result.wrong', {count: wrong.length, rows: number(failed, language)})}
                    description={wrong.map(({id, name, last_run: run}) => <div key={id}><Link to={`/task/detail/${id}${target}`}>{name}</Link> <RunStatus run={run} /></div>)}
                />
            )}
            <Space wrap className={c.go}>
                <Button type='primary' size='large' disabled={!finished} onClick={() => navigate(`/explore${target}`)}>{t('ingest.result.look')}</Button>
                <Button size='large' onClick={() => navigate(`/task${target}`)}>{t('ingest.result.jobs')}</Button>
            </Space>
        </Step>
    );
};

export default BuildResult;
