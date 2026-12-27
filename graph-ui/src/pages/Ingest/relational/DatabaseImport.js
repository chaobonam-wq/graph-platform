/** Dựng đồ thị từ một cơ sở dữ liệu có sẵn: nối tới, chọn bảng, xem máy đề xuất gì, sửa rồi dựng. */

import {useState} from 'react';
import {Alert, Button, Checkbox, Form, Input} from 'antd';
import {CheckCircleFilled, SearchOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import {useGraphspaceAccess} from '../../../auth/graphspaceAccess';
import PageHeader from '../../../components/PageHeader';
import useSend from '../../../customHook/request/useSend';
import useTarget from '../../../customHook/graph/useTarget';
import {matches} from '../../../utils/query/search';
import {ConnectionFields} from '../source/SourceFields';
import page from '../index.module.scss';
import {nameOf} from './plan';
import BuildResult from './BuildResult';
import PlanReview from './review/PlanReview';
import Step from './Step';
import c from './index.module.scss';

/** Máy chủ nhận tối đa ngần này bảng một lần. */
const MOST = 100;
const LONGEST_NAME = 20;

const Tables = ({tables, chosen, onChange, busy, onNext}) => {
    const {t} = useTranslation();
    const [text, setText] = useState('');
    const shown = tables.filter(table => matches(nameOf(table), text));
    const several = new Set(tables.map(({schema}) => schema)).size > 1;
    const toggle = (names, on) => onChange(on ? [...new Set([...chosen, ...names])] : chosen.filter(name => !names.includes(name)));
    const all = shown.map(nameOf);
    const picked = all.filter(name => chosen.includes(name)).length;
    return (
        <>
            <div className={c.bar}>
                <Input allowClear prefix={<SearchOutlined />} placeholder={t('ingest.database.find')} value={text} onChange={event => setText(event.target.value)} />
                <Checkbox checked={picked > 0 && picked === all.length} indeterminate={picked > 0 && picked < all.length} onChange={event => toggle(all, event.target.checked)}>
                    {t('ingest.database.choose_all')}
                </Checkbox>
                <span className={page.hint}>{t('ingest.database.chosen', {chosen: chosen.length, count: tables.length})}</span>
            </div>
            <div className={c.tables}>
                {shown.map(table => {
                    const name = nameOf(table);
                    return <Checkbox key={name} checked={chosen.includes(name)} onChange={event => toggle([name], event.target.checked)}>{several ? name : table.table}</Checkbox>;
                })}
            </div>
            {chosen.length > MOST && <Alert type='warning' showIcon className={c.go} title={t('ingest.database.too_many', {most: MOST})} />}
            <Button className={c.go} type='primary' loading={busy} disabled={chosen.length === 0 || chosen.length > MOST} onClick={onNext}>{t('ingest.database.propose')}</Button>
        </>
    );
};

const DatabaseImport = () => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const {space, graph, query: target} = useTarget();
    const {canManage} = useGraphspaceAccess(space);
    const [form] = Form.useForm();
    const {busy, problem, send} = useSend();
    /** Các việc nhập vừa lập. */
    const [started, setStarted] = useState(null);
    const [tables, setTables] = useState(null);
    const [chosen, setChosen] = useState([]);
    const [plan, setPlan] = useState(null);
    /** Đã nối được thì thu các ô lại thành một dòng, người dùng muốn sửa thì mở ra. */
    const [connected, setConnected] = useState(null);

    const read = () => {
        const {config, password} = form.getFieldsValue(true);
        return {config, password: password || null};
    };
    const connect = () => send('connect', () => api.ingest.getTables(space, undefined, {name: 'x', type: 'DATABASE', ...read()}), found => {
        setTables(found);
        setConnected(form.getFieldValue('config'));
        setChosen(found.length <= MOST ? found.map(nameOf) : []);
        setPlan(null);
    });
    const propose = () => send('propose', () => api.ingest.proposeDatabase(space, graph, {...read(), tables: tables.filter(table => chosen.includes(nameOf(table)))}), setPlan);
    const build = () => {
        const name = (form.getFieldValue('name') || form.getFieldValue(['config', 'database'])).trim().slice(0, LONGEST_NAME);
        return send('build', () => api.ingest.buildDatabase(space, graph, {...read(), name, plan}), ({jobs}) => setStarted(jobs));
    };

    if (started) {
        return (
            <>
                <PageHeader title={t('ingest.database.title')} />
                <div className={page.page}><BuildResult space={space} graph={graph} target={target} jobs={started} /></div>
            </>
        );
    }
    return (
        <>
            <PageHeader title={t('ingest.database.title')} onBack={() => navigate(`/task${target}`)} />
            <div className={page.page}>
                <p className={page.note}>{t('ingest.database.note')}</p>
                {!canManage && <Alert type='info' showIcon title={t('ingest.source.admin_only')} />}
                {canManage && (
                    <section className={page.section}>
                        <h3>{t('ingest.database.step_connect')}</h3>
                        {connected && (
                            <p>
                                <CheckCircleFilled className={c.done} /> {t('ingest.database.connected', {database: connected.database, host: connected.host})}
                                <Button type='link' onClick={() => setConnected(null)}>{t('ingest.database.change')}</Button>
                            </p>
                        )}
                        <Form
                            form={form}
                            layout='vertical'
                            autoComplete='off'
                            className={c.connect}
                            hidden={Boolean(connected)}
                            onFinish={connect}
                            onValuesChange={changed => {
                                // Đổi nơi nối tới thì danh sách bảng đang hiện không còn đúng.
                                if (!changed.config && changed.password === undefined) return;
                                setTables(null);
                                setPlan(null);
                            }}
                        >
                            <ConnectionFields />
                            <Form.Item name='name' label={t('ingest.database.name')} extra={t('ingest.database.name_note')}><Input maxLength={LONGEST_NAME} /></Form.Item>
                            <Button type={tables ? 'default' : 'primary'} htmlType='submit' loading={busy === 'connect'}>{t('ingest.source.list_tables')}</Button>
                        </Form>
                    </section>
                )}
                {tables && (
                    <Step title={t('ingest.database.step_tables')}>
                        {tables.length === 0 ? <Alert type='info' showIcon title={t('ingest.database.no_tables')} /> : (
                            <Tables
                                tables={tables}
                                chosen={chosen}
                                busy={busy === 'propose'}
                                onNext={propose}
                                onChange={names => {
                                    setChosen(names);
                                    setPlan(null);
                                }}
                            />
                        )}
                    </Step>
                )}
                {plan && (
                    <PlanReview
                        plan={plan}
                        titles={{plan: t('ingest.database.step_plan'), look: t('ingest.database.step_look')}}
                        busy={busy}
                        onChange={setPlan}
                        onBuild={build}
                    />
                )}
                {problem && <Alert type='error' showIcon className={c.go} title={problem} />}
            </div>
        </>
    );
};

export default DatabaseImport;
