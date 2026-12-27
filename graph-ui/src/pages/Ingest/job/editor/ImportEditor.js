/** Soạn một việc nhập: đọc nguồn nào, mỗi dòng thành đỉnh và cạnh gì, chạy khi nào. */

import {useCallback, useState} from 'react';
import {Alert, Button, Form, Input, message, Select, Skeleton, Space} from 'antd';
import {useTranslation} from 'react-i18next';
import {useNavigate, useSearchParams} from 'react-router-dom';
import * as api from '../../../../api';
import LoadFailed from '../../../../components/LoadFailed';
import PageHeader from '../../../../components/PageHeader';
import useLoad from '../../../../customHook/request/useLoad';
import * as rules from '../../../../utils/form/rules';
import DatasourceForm from '../../source/DatasourceForm';
import {edgeRule, readSchedule, readValues, vertexRule, writeJob} from '../mapping';
import {Reading, Schedule} from './OptionFields';
import RowsTable from '../../RowsTable';
import RuleCard from './RuleCard';
import useLabels from '../../../../customHook/graph/useLabels';
import useTarget from '../../../../customHook/graph/useTarget';
import {byLabel} from '../../../../utils/query/search';
import c from '../../index.module.scss';

const SHOWN = 5;

/** Hai quy tắc có thể cùng loại, nên mỗi quy tắc cần một số riêng để màn hình phân biệt. */
let made = 0;
const keyed = rule => ({...rule, key: ++made});

/** Chọn thêm một loại đỉnh hoặc loại cạnh để tạo quy tắc. */
const AddRule = ({title, labels, onAdd}) => (
    <Select
        showSearch={byLabel}
        value={null}
        style={{minWidth: 220}}
        aria-label={title}
        placeholder={title}
        options={labels.map(({name}) => ({value: name, label: name}))}
        onChange={name => onAdd(labels.find(label => label.name === name))}
    />
);

const Editor = ({space, graph, job, labels, target}) => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const [form] = Form.useForm();
    const [mapping, setMapping] = useState(() => ({
        vertices: (job?.mapping.vertices ?? []).map(keyed), edges: (job?.mapping.edges ?? []).map(keyed),
    }));
    const [creating, setCreating] = useState(false);
    const [saving, setSaving] = useState('');
    const sourceId = Form.useWatch('datasource_id', form) ?? job?.datasource_id;

    const loadSources = useCallback(() => api.ingest.getDatasources(space, {page_size: -1}), [space]);
    const {data: sources, reload: reloadSources} = useLoad(loadSources);
    const loadRows = useCallback(() => (sourceId ? api.ingest.preview(space, sourceId) : null), [sourceId, space]);
    const {data: seen, loading: looking} = useLoad(loadRows);
    const columns = seen?.columns ?? [];
    const source = sources?.records.find(one => one.id === sourceId);

    const setRules = (kind, change) => setMapping(old => ({...old, [kind]: change(old[kind])}));
    const add = (kind, rule) => setRules(kind, list => [...list, keyed(rule)]);

    const save = start => async () => {
        let values;
        try {
            await form.validateFields();
            values = form.getFieldsValue(true);
        }
        catch {
            message.warning(t('ingest.job.incomplete'));
            return;
        }
        setSaving(start ? 'start' : 'save');
        try {
            const answer = await api.ingest.saveImport(space, graph, job?.id, writeJob(mapping, values));
            if (answer?.status !== 200) return;
            if (start) await api.ingest.runImport(space, graph, answer.data.id, false);
            navigate(`/task/detail/${answer.data.id}${target}`);
        }
        finally {
            setSaving('');
        }
    };

    const cards = kind => mapping[kind].map(rule => {
        const label = labels[kind].find(one => one.name === rule.label);
        const remove = () => setRules(kind, list => list.filter(one => one.key !== rule.key));
        const change = next => setRules(kind, list => list.map(one => (one.key === rule.key ? next : one)));
        if (!label) {
            return <Alert key={rule.key} type='warning' showIcon className={c.rule} title={t('ingest.rule.label_lost', {name: rule.label})} action={<Button size='small' onClick={remove}>{t('ingest.rule.remove')}</Button>} />;
        }
        const ends = kind === 'edges' ? {
            source: labels.vertices.find(one => one.name === label.source_label), target: labels.vertices.find(one => one.name === label.target_label),
        } : undefined;
        return <RuleCard key={rule.key} rule={rule} label={label} ends={ends} columns={columns} onChange={change} onRemove={remove} />;
    });

    return (
        <Form
            form={form}
            layout='vertical'
            initialValues={{
                name: job?.name, datasource_id: job?.datasource_id, list_separator: job?.mapping.list_separator ?? ',', max_errors: job?.mapping.max_errors ?? 500,
                date_format: job?.mapping.date_format, decimal_comma: job?.mapping.decimal_comma, null_values: job?.mapping.null_values ?? [],
                values: readValues(job?.mapping.values), ...readSchedule(job),
            }}
        >
            <section className={c.section}>
                <h3>{t('ingest.job.step_source')}</h3>
                <div className={c.fields}>
                    <Form.Item name='name' label={t('ingest.job.name')} rules={[rules.required()]}><Input /></Form.Item>
                    <Form.Item label={t('ingest.job.source')} required>
                        <Space.Compact block>
                            <Form.Item noStyle name='datasource_id' rules={[rules.required()]}>
                                <Select
                                    style={{flex: 1, minWidth: 0}}
                                    showSearch={byLabel}
                                    placeholder={t('ingest.job.choose_source')}
                                    options={sources?.records.map(({id, name, type}) => ({value: id, label: `${name} · ${t(`ingest.source.types.${type}`)}`}))}
                                />
                            </Form.Item>
                            <Button onClick={() => setCreating(true)}>{t('ingest.source.create')}</Button>
                        </Space.Compact>
                    </Form.Item>
                </div>
                {looking && sourceId && <Skeleton active />}
                {!looking && seen && <RowsTable columns={columns} rows={seen.rows.slice(0, SHOWN)} />}
            </section>
            <section className={c.section}>
                <h3>{t('ingest.job.step_mapping')}</h3>
                <p className={c.note}>{t(columns.length > 0 ? 'ingest.rule.note' : 'ingest.rule.choose_source_first')}</p>
                {cards('vertices')}
                {cards('edges')}
                {columns.length > 0 && (
                    <Space wrap>
                        <AddRule title={t('ingest.rule.add_vertex')} labels={labels.vertices} onAdd={label => add('vertices', vertexRule(label, columns))} />
                        <AddRule title={t('ingest.rule.add_edge')} labels={labels.edges} onAdd={label => add('edges', edgeRule(label, columns, labels.vertices))} />
                    </Space>
                )}
            </section>
            <section className={c.section}>
                <h3>{t('ingest.job.step_reading')}</h3>
                <Reading columns={columns} />
            </section>
            <section className={c.section}>
                <h3>{t('ingest.job.step_schedule')}</h3>
                <Schedule type={source?.type ?? job?.datasource_type} />
            </section>
            <div className={c.actions}>
                <Button type='primary' loading={saving === 'start'} onClick={save(true)}>{t('ingest.job.save_and_run')}</Button>
                <Button loading={saving === 'save'} onClick={save(false)}>{t('common.action.save')}</Button>
                <Button onClick={() => navigate(`/task${target}`)}>{t('common.action.cancel')}</Button>
            </div>
            {creating && (
                <DatasourceForm
                    space={space}
                    source={null}
                    onClose={saved => {
                        setCreating(false);
                        if (!saved) return;
                        reloadSources();
                        form.setFieldValue('datasource_id', saved.id);
                    }}
                />
            )}
        </Form>
    );
};

const ImportEditor = () => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const {space, graph, query: target} = useTarget();
    const [params] = useSearchParams();
    const id = params.get('id');
    const loadJob = useCallback(() => (id ? api.ingest.getImport(space, graph, id) : null), [graph, id, space]);
    const found = useLoad(loadJob);
    const schema = useLabels(space, graph);
    const {data: job} = found;
    const {data: labels} = schema;
    const ready = labels && (!id || job);

    return (
        <>
            <PageHeader title={id ? t('ingest.job.edit') : t('ingest.job.create')} onBack={() => navigate(`/task${target}`)} />
            <div className={c.page}>
                <LoadFailed load={found.failed ? found : schema} />
                {ready && labels.vertices.length === 0 && <Alert type='warning' showIcon title={t('ingest.job.no_schema')}
                        action={<Button size='small' type='primary' onClick={() => navigate(`/task/quick${target}`)}>{t('ingest.quick.title')}</Button>}
                    />}
                {ready && labels.vertices.length > 0 && <Editor key={id ?? 'new'} space={space} graph={graph} job={job} labels={labels} target={target} />}
                {!ready && !found.failed && !schema.failed && <Skeleton active />}
            </div>
        </>
    );
};

export default ImportEditor;
