/** Dựng đồ thị từ cả bộ file: thả mọi file vào một lượt, máy tự tìm khóa và chỗ nối giữa các file, sửa rồi dựng. */

import {useCallback, useState} from 'react';
import {Alert, Button, Form, Input, Table} from 'antd';
import {useTranslation} from 'react-i18next';
import {useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import {useGraphAccess} from '../../../auth/graphspaceAccess';
import DropFile from '../../../components/DropFile';
import PageHeader from '../../../components/PageHeader';
import useLoad from '../../../customHook/request/useLoad';
import useSend from '../../../customHook/request/useSend';
import useTarget from '../../../customHook/graph/useTarget';
import {getResourceDisplayName} from '../../../utils/format/displayName';
import {size as sizeOf} from '../../../utils/format/units';
import page from '../index.module.scss';
import BuildResult from './BuildResult';
import PlanReview from './review/PlanReview';
import Step from './Step';
import useFiles from './useFiles';
import c from './index.module.scss';

const LONGEST_NAME = 20;

const FilesImport = () => {
    const {t, i18n: {language}} = useTranslation();
    const navigate = useNavigate();
    const {space, graph, query: target} = useTarget();
    const {keep, asking} = useGraphAccess(space, graph);
    const [plan, setPlan] = useState(null);
    const [name, setName] = useState('');
    /** Tên bảng → các cột khóa người dùng tự chọn. */
    const [keys, setKeys] = useState({});
    /** Người dùng đã đồng ý dùng hết các mối nối mà máy gợi ý. Đổi khóa thì vẫn giữ ý ấy. */
    const [accepted, setAccepted] = useState(false);
    const {busy, problem, send} = useSend();
    /** Các việc nhập vừa lập. */
    const [started, setStarted] = useState(null);
    const {tables, uploading, failed, add, remove} = useFiles(space, () => setPlan(null));
    const {data: about} = useLoad(useCallback(() => (graph ? api.manage.getGraph(space, graph, {suppressBusinessErrorToast: true}) : null), [space, graph]));

    const files = () => tables.map(({file, file_name, format}) => ({file, file_name, format}));
    const propose = (chosenKeys, accept) => {
        const asked = {files: files(), keys: chosenKeys, accept_suggestions: accept};
        return send('propose', () => api.ingest.proposeFiles(space, graph, asked), found => {
            setKeys(chosenKeys);
            setAccepted(accept);
            setPlan(found);
        });
    };
    // Cả bộ nằm trong một file thì gọi theo tên file. Nhiều file thì gọi theo đồ thị, vì tên của một file dễ làm người đọc hiểu nhầm.
    const oneFile = new Set(tables.map(({from}) => from)).size === 1;
    const suggested = oneFile ? tables[0].from.replace(/\.[^.]*$/, '') : getResourceDisplayName(graph, about?.nickname);
    const called = (name || suggested).trim().slice(0, LONGEST_NAME).trim();
    const build = () => send('build', () => api.ingest.buildFiles(space, graph, {name: called, files: files(), keys, plan}), ({jobs}) => setStarted(jobs));

    if (started) {
        return (
            <>
                <PageHeader title={t('ingest.files.title')} />
                <div className={page.page}><BuildResult space={space} graph={graph} target={target} jobs={started} /></div>
            </>
        );
    }
    return (
        <>
            <PageHeader title={t('ingest.files.title')} onBack={() => navigate(`/task${target}`)} />
            <div className={page.page}>
                <p className={page.note}>{t('ingest.files.note')}</p>
                {!keep && !asking && <Alert type='info' showIcon title={t('ingest.files.keeper_only')} />}
                {keep && (
                    <section className={page.section}>
                        <h3>{t('ingest.files.step_files')}</h3>
                        <DropFile multiple title={t('ingest.files.drop')} note={t('ingest.files.drop_note')} percent={uploading?.percent} onPick={add} />
                        {failed.map(({file, reason}) => <Alert key={file} type='error' showIcon className={c.go} title={`${file}: ${reason}`} />)}
                        {tables.length === 0 && !uploading && (
                            <p className={page.below}>
                                {t('ingest.files.no_files')} <a href='/huong-dan/file-mau/con-nguoi-360.xlsx' download>{t('ingest.files.sample')}</a>
                            </p>
                        )}
                        {tables.length > 0 && (
                            <>
                                <Table
                                    size='small'
                                    className={c.files}
                                    rowKey='file_name'
                                    dataSource={tables}
                                    pagination={false}
                                    scroll={{y: 320}}
                                    columns={[
                                        {title: t('ingest.source.table'), dataIndex: 'file_name', render: (_, {title}) => <strong>{title}</strong>},
                                        {title: t('ingest.files.from'), dataIndex: 'from', ellipsis: true},
                                        {title: t('ingest.files.size'), width: 110, align: 'right', render: (_, {size}) => sizeOf(size, language)},
                                        {width: 80, render: (_, table) => <Button type='link' size='small' danger onClick={() => remove(table)}>{t('ingest.files.leave_out')}</Button>},
                                    ]}
                                />
                                <Form layout='vertical' component='div' className={c.name}>
                                    <Form.Item label={t('ingest.files.name')} extra={t('ingest.files.name_note')} htmlFor='files-name'>
                                        <Input id='files-name' maxLength={LONGEST_NAME} placeholder={called} value={name} onChange={event => setName(event.target.value)} />
                                    </Form.Item>
                                </Form>
                                <Button type={plan ? 'default' : 'primary'} loading={busy === 'propose'} disabled={Boolean(uploading)} onClick={() => propose({}, false)}>
                                    {t('ingest.database.propose')}
                                </Button>
                            </>
                        )}
                    </section>
                )}
                {busy === 'propose' && !plan && <Step title={t('ingest.files.step_plan')}><p className={page.note}>{t('ingest.files.reading')}</p></Step>}
                {plan && (
                    <PlanReview
                        plan={plan}
                        titles={{plan: t('ingest.files.step_plan'), look: t('ingest.files.step_look')}}
                        busy={busy}
                        onChange={setPlan}
                        onKey={(table, columns) => propose({...keys, [table.table]: columns}, accepted)}
                        onAccept={() => propose(keys, true)}
                        onBuild={build}
                    />
                )}
                {problem && <Alert type='error' showIcon className={c.go} title={problem} />}
            </div>
        </>
    );
};

export default FilesImport;
