import {useCallback, useState} from 'react';
import {Alert, Button, Checkbox, Drawer, Form, Input, message, Select, Space} from 'antd';
import {DeleteOutlined, PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import * as rules from '../../../utils/form/rules';
import useLoad from '../../../customHook/request/useLoad';
import {changeGraph, EVERY, newGrant, nextGraph, prefixOf, toGrant, toRow} from './grants';
import {byLabel} from '../../../utils/query/search';
import c from '../index.module.scss';

/** Chọn những loại đỉnh hoặc loại cạnh được đụng tới. Không giới hạn thì giá trị là null. */
const Labels = ({kind, value, options, onChange}) => {
    const {t} = useTranslation();
    return (
        <div className={c.labels}>
            <Checkbox checked={value !== null} onChange={event => onChange(event.target.checked ? [] : null)}>{t(`admin.role.only_${kind}`)}</Checkbox>
            {value !== null && (
                <Select
                    showSearch={byLabel}
                    mode='multiple'
                    style={{width: '100%', marginTop: 6}}
                    placeholder={t('admin.role.no_label')}
                    aria-label={t(`admin.role.only_${kind}`)}
                    value={value}
                    options={options.map(name => ({value: name, label: name}))}
                    onChange={onChange}
                />
            )}
        </div>
    );
};

/** Những thuộc tính phải giấu, ví dụ lương. Với mọi đồ thị thì không biết trước có những thuộc tính nào nên cho gõ tên. */
const Hidden = ({value, options, onChange}) => {
    const {t} = useTranslation();
    return (
        <div className={c.labels}>
            <Checkbox checked={value !== null} onChange={event => onChange(event.target.checked ? [] : null)}>{t('admin.role.hide')}</Checkbox>
            {value !== null && (
                <Select
                    showSearch={byLabel}
                    mode={options ? 'multiple' : 'tags'}
                    style={{width: '100%', marginTop: 6}}
                    placeholder={t(options ? 'admin.role.hide_pick' : 'admin.role.hide_type')}
                    aria-label={t('admin.role.hide')}
                    value={value}
                    options={(options ?? []).map(name => ({value: name, label: name}))}
                    onChange={onChange}
                />
            )}
            {value !== null && <small className={c.hint}>{t('admin.role.hide_note')}</small>}
        </div>
    );
};

const Grant = ({space, grant, graphs, onChange, onRemove}) => {
    const {t} = useTranslation();
    const {graph} = grant;
    const prefix = prefixOf(graph);
    const load = useCallback(() => (graph.endsWith(EVERY) ? null : api.auth.getLabels(space, graph)), [graph, space]);
    const {data: labels} = useLoad(load);
    return (
        <div className={c.grant}>
            <div>
                <Select
                    style={{minWidth: 220}}
                    aria-label={t('admin.role.graph')}
                    showSearch={byLabel}
                    value={graph}
                    options={[
                        {value: EVERY, label: t('admin.role.every_graph')},
                        ...(prefix === null ? [] : [{value: graph, label: t('admin.role.prefix', {prefix})}]),
                        ...graphs,
                    ]}
                    onChange={name => onChange(changeGraph(grant, name))}
                />
                <Checkbox checked disabled>{t('admin.role.read')}</Checkbox>
                {['write', 'delete', 'execute'].map(right => (
                    <Checkbox key={right} checked={grant[right]} onChange={event => onChange({...grant, [right]: event.target.checked})}>
                        {t(`admin.role.${right}`)}
                    </Checkbox>
                ))}
                <Button type='text' danger icon={<DeleteOutlined />} aria-label={t('admin.role.remove_grant')} onClick={onRemove} />
            </div>
            {graph !== EVERY && (
                <div>
                    <Labels kind='vertices' value={grant.vertex_labels} options={labels?.vertices ?? []} onChange={vertex_labels => onChange({...grant, vertex_labels})} />
                    <Labels kind='edges' value={grant.edge_labels} options={labels?.edges ?? []} onChange={edge_labels => onChange({...grant, edge_labels})} />
                </div>
            )}
            <div>
                <Hidden
                    value={grant.hidden_properties ?? null}
                    options={graph.endsWith(EVERY) ? null : labels?.properties ?? []}
                    onChange={hidden_properties => onChange({...grant, hidden_properties})}
                />
            </div>
        </div>
    );
};

const RoleForm = ({space, role, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [grants, setGrants] = useState(() => (role.grants ?? [newGrant(EVERY)]).map(toRow));
    const [saving, setSaving] = useState(false);
    const load = useCallback(() => api.manage.getGraphList(space, {page_size: -1}), [space]);
    const {data} = useLoad(load);
    const graphs = (data?.records ?? []).map(graph => ({value: graph.name, label: graph.nickname || graph.name}));
    const add = () => setGrants(old => [...old, toRow(newGrant(nextGraph(graphs.map(graph => graph.value), old)))]);

    const save = async values => {
        setSaving(true);
        try {
            const body = {...values, grants: grants.map(toGrant)};
            const answer = role.id ? await api.auth.updateRole(space, role.id, body) : await api.auth.createRole(space, body);
            if (answer?.status !== 200) return;
            message.success(t('common.msg.success'));
            onClose(true);
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Drawer
            open
            size={760}
            title={role.id ? t('admin.role.edit_title', {name: role.name}) : t('admin.role.create')}
            onClose={() => onClose(false)}
            footer={(
                <Space>
                    <Button type='primary' loading={saving} onClick={form.submit}>{t('common.action.save')}</Button>
                    <Button onClick={() => onClose(false)}>{t('common.action.cancel')}</Button>
                </Space>
            )}
        >
            <Form form={form} layout='vertical' initialValues={role} onFinish={save}>
                <Form.Item name='name' label={t('admin.role.name')} rules={[rules.required(), rules.max(48)]}><Input /></Form.Item>
                <Form.Item name='description' label={t('admin.account.description')} rules={[rules.max(500)]}><Input /></Form.Item>
            </Form>
            <h3>{t('admin.role.grants')}</h3>
            <p className={c.note}>{t('admin.role.grants_note')}</p>
            {grants.map(grant => (
                <Grant
                    key={grant.key}
                    space={space}
                    grant={grant}
                    graphs={graphs}
                    onChange={next => setGrants(old => old.map(one => (one.key === grant.key ? next : one)))}
                    onRemove={() => setGrants(old => old.filter(one => one.key !== grant.key))}
                />
            ))}
            {grants.length === 0 && <Alert type='warning' showIcon title={t('admin.role.need_grant')} />}
            <Button icon={<PlusOutlined />} disabled={!data} onClick={add}>{t('admin.role.add_grant')}</Button>
        </Drawer>
    );
};

export default RoleForm;
