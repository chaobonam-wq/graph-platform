/** Nhập nhanh từ file: tải file lên, chọn mỗi cột dùng làm gì, xem trước rồi nhập. Không cần khai báo cấu trúc trước. */

import {useCallback, useMemo, useState} from 'react';
import {Alert, AutoComplete, Button, Form, message, Select, Table, Typography} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link, useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import DropFile from '../../../components/DropFile';
import GraphPicture from '../../../components/GraphPicture';
import LoadFailed from '../../../components/LoadFailed';
import PageHeader from '../../../components/PageHeader';
import useLabels from '../../../customHook/graph/useLabels';
import useTarget from '../../../customHook/graph/useTarget';
import {colorSchemas} from '../../Meta/common/config';
import {byLabel} from '../../../utils/query/search';
import ColumnUse from './ColumnUse';
import create from './create';
import {describe} from './facts';
import {picture} from './picture';
import {hint, misfits, problems, propose, renameKind} from './plan';
import {write} from './write';
import c from '../index.module.scss';

/** Xem ngần này dòng để biết mỗi cột chứa gì; máy chủ cho tối đa ngần này. */
const LOOKED_AT = 500;

/** Giá trị đầu tiên gặp lại lần thứ hai. */
const repeated = values => values.find((value, at) => values.indexOf(value) < at);

/** Các việc đã nhập vào đồ thị này, mới nhất đứng đầu. Không đọc được thì coi như chưa nhập lần nào, vẫn làm tiếp được. */
const pastJobs = async (space, graph) => {
    const answer = await api.ingest.watchImports(space, graph, {page_size: -1});
    return answer?.status === 200 ? answer.data.records : [];
};

const QuickImport = () => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const {space, graph, query: target} = useTarget();
    const [upload, setUpload] = useState(null);
    const [file, setFile] = useState(null);
    const [plan, setPlan] = useState(null);
    const [step, setStep] = useState('');
    const [failed, setFailed] = useState('');
    const schema = useLabels(space, graph);
    const {data: labels} = schema;

    const choose = useCallback(async picked => {
        setFailed('');
        setUpload({percent: 0});
        try {
            const sent = await api.ingest.uploadFile(space, picked, percent => setUpload({percent}));
            if (sent?.status !== 200) throw new Error(sent?.message);
            const config = {file: sent.data.file, file_name: sent.data.file_name, format: sent.data.format};
            const seen = await api.ingest.tryDatasource(space, undefined, {name: picked.name, type: 'FILE', config, password: null}, LOOKED_AT);
            if (seen?.status !== 200) throw new Error(seen?.message);
            const facts = describe(seen.data, config.format.delimiter);
            if (facts.rows === 0) throw new Error([t('ingest.quick.no_rows'), seen.data.rows[0]?.problem].filter(Boolean).join(' '));
            setFile({config, facts, rows: seen.data.rows, name: picked.name, sheet: sent.data.sheet});
            setPlan(propose(picked.name, facts, labels, await pastJobs(space, graph)));
            setUpload({name: picked.name});
        }
        catch (error) {
            setUpload(null);
            setFile(null);
            setFailed(error?.response?.data?.message || error?.message || t('ingest.quick.failed'));
        }
    }, [graph, labels, space, t]);

    const change = more => setPlan(old => ({...old, ...more}));
    const changeColumn = (name, more) => setPlan(old => ({...old, columns: {...old.columns, [name]: {...old.columns[name], ...more}}}));
    const wrong = useMemo(() => (plan && file ? problems(plan, file.facts, labels) : []), [file, labels, plan]);
    const odd = useMemo(() => (plan && file ? misfits(plan, file.facts) : []), [file, plan]);
    const drawn = useMemo(() => (plan && file ? picture(plan, file.facts, file.rows) : null), [file, plan]);

    const start = async () => {
        setFailed('');
        try {
            const properties = await api.manage.getMetaPropertyList(space, graph, {page_size: -1});
            const work = write(plan, file.facts, labels, properties.data.records);
            const id = await create({space, graph, file, work, onStep: name => setStep(t(`ingest.quick.steps.${name}`))});
            message.success(t('ingest.quick.started'));
            navigate(`/task/detail/${id}${target}`);
        }
        catch (error) {
            // Những gì đã khai báo thì vẫn còn, lần bấm sau đọc lại cấu trúc rồi làm tiếp phần còn thiếu.
            setFailed(error?.response?.data?.message || error?.message || t('ingest.quick.failed'));
            schema.reload();
        }
        finally {
            setStep('');
        }
    };

    const kinds = (labels?.vertices ?? []).map(({name}) => ({value: name}));
    const keyFacts = file?.facts.columns.find(({name}) => name === plan?.key);
    const doubled = keyFacts ? keyFacts.filled - keyFacts.distinct : 0;
    const unnamed = keyFacts ? file.facts.rows - keyFacts.filled : 0;
    const others = file?.sheet?.skipped.join(', ');
    const broken = file?.rows.filter(({problem}) => problem) ?? [];
    const options = file?.facts.columns.map(({name}) => ({value: name, label: name}));
    const lone = file?.facts.columns.length === 1;
    const columnChoice = column => (
        <ColumnUse
            column={column}
            plan={plan}
            rows={file.rows}
            kinds={kinds}
            hint={hint(plan, file.facts, labels, column)}
            onChange={more => changeColumn(column, more)}
        />
    );

    return (
        <>
            <PageHeader title={t('ingest.quick.title')} onBack={() => navigate(`/task${target}`)} />
            <div className={c.page}>
                <p className={c.note}>{t('ingest.quick.note')}</p>
                <LoadFailed load={schema} />
                {labels && (
                    <section className={c.section}>
                        <h3>{t('ingest.quick.step_file')}</h3>
                        <DropFile
                            title={upload?.name}
                            note={t(upload?.name ? 'ingest.quick.drop_other' : 'ingest.quick.drop_note')}
                            percent={upload?.percent}
                            disabled={upload?.percent !== undefined}
                            onPick={choose}
                        />
                        {!file && !upload && (
                            <p className={c.below}>
                                {t('ingest.quick.no_file')} <a href='/huong-dan/file-mau/nhan-vien.csv' download>{t('ingest.quick.sample_file')}</a>
                            </p>
                        )}
                    </section>
                )}
                {file && plan && (
                    <>
                        {others && <Alert type='info' showIcon className={c.rule} title={t('ingest.quick.one_sheet', {sheet: file.sheet.sheet, skipped: others})} action={<Link to={`/task/files${target}`}>{t('ingest.files.title')}</Link>} />}
                        {broken.length > 0 && <Alert type='warning' showIcon className={c.rule} title={t('ingest.quick.broken', {rows: broken.length, place: broken[0].place, problem: broken[0].problem})} />}
                        {unnamed > 0 && <Alert type='warning' showIcon className={c.rule} title={t('ingest.quick.unnamed', {rows: unnamed, column: plan.key})} />}
                        {lone && <Alert type='warning' showIcon className={c.rule} title={t('ingest.quick.one_column')} />}
                        <section className={c.section}>
                            <h3>{t('ingest.quick.step_row')}</h3>
                            <Form layout='vertical' component='div' className={c.fields}>
                                <Form.Item label={t('ingest.quick.kind')} extra={t('ingest.quick.kind_note')} htmlFor='quick-kind'>
                                    <AutoComplete id='quick-kind' value={plan.kind} options={kinds} onChange={kind => setPlan(old => renameKind(old, kind))} />
                                </Form.Item>
                                <Form.Item label={t('ingest.quick.key')} extra={doubled ? t('ingest.quick.key_doubled', {rows: doubled, sample: repeated(keyFacts.values)}) : t('ingest.quick.key_note')} htmlFor='quick-key'
                                    validateStatus={doubled ? 'warning' : undefined}
                                >
                                    <Select showSearch={byLabel} id='quick-key' placeholder={t('ingest.quick.key_choose')} value={plan.key} options={options} onChange={key => change({key})} />
                                </Form.Item>
                                <Form.Item label={t('ingest.quick.display')} extra={t('ingest.quick.display_note')} htmlFor='quick-display'>
                                    <Select showSearch={byLabel} id='quick-display' value={plan.display} options={options} onChange={display => change({display})} />
                                </Form.Item>
                            </Form>
                        </section>
                        <section className={c.section}>
                            <h3>{t('ingest.quick.step_columns')}</h3>
                            <p className={c.note}>{t('ingest.quick.columns_note')}</p>
                            <Table
                                size='small'
                                rowKey='name'
                                pagination={false}
                                dataSource={file.facts.columns}
                                scroll={{x: 820}}
                                columns={[
                                    {title: t('ingest.quick.column'), dataIndex: 'name', width: 140, render: name => <strong>{name}</strong>},
                                    {title: t('ingest.quick.sample'), dataIndex: 'sample', width: 180, render: sample => <Typography.Text type='secondary' style={{maxWidth: 160}} ellipsis={{tooltip: true}}>{sample.join(', ')}</Typography.Text>},
                                    {title: t('ingest.quick.used_as'), render: (_, {name}) => columnChoice(name)},
                                ]}
                            />
                        </section>
                        <section className={c.section}>
                            <h3>{t('ingest.quick.step_look')}</h3>
                            <p className={c.note}>{t('ingest.quick.look_note')}</p>
                            <GraphPicture
                                id={JSON.stringify(plan)}
                                graph={drawn.graph}
                                labels={{vertices: drawn.kinds.map((name, at) => ({name, style: {color: colorSchemas[at % colorSchemas.length], display_fields: ['tên']}})), edges: drawn.relations.map(name => ({name, style: {with_arrow: true}}))}}
                            />
                        </section>
                        {odd.map(({type, ...values}) => <Alert key={values.column} type='warning' showIcon className={c.rule} title={t('ingest.quick.misfit', {...values, type: t(`ingest.quick.types.${type}`)})} />)}
                        {wrong.map(({code, ...values}) => <Alert key={`${code} ${JSON.stringify(values)}`} type='warning' showIcon className={c.rule} title={t(`ingest.quick.problems.${code}`, values)} />)}
                    </>
                )}
                {failed && <Alert type='error' showIcon className={c.rule} title={failed} />}
                {file && plan && (
                    <div className={c.actions}>
                        <Button type='primary' size='large' loading={Boolean(step)} disabled={wrong.length > 0} onClick={start}>{step || t('ingest.quick.start')}</Button>
                    </div>
                )}
            </div>
        </>
    );
};

export default QuickImport;
