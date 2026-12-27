/** Các vai trò của một không gian. Mỗi vai trò là vài dòng quyền, mỗi dòng cho một đồ thị. */

import {useCallback, useState} from 'react';
import {Button, message, Modal, Space, Table, Tag} from 'antd';
import {PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import SpaceSelect from '../../../components/SpaceSelect';
import useLoad from '../../../customHook/request/useLoad';
import RoleForm from './RoleForm';
import {EVERY, prefixOf} from './grants';
import c from '../index.module.scss';

const Grant = ({grant, graphs}) => {
    const {t} = useTranslation();
    const rights = ['read', 'write', 'delete', 'execute'].filter(right => right === 'read' || grant[right]).map(right => t(`admin.role.${right}`));
    const prefix = prefixOf(grant.graph);
    const names = labels => labels.join(', ') || t('admin.role.no_label');
    const vertices = grant.vertex_labels && names(grant.vertex_labels);
    const edges = grant.edge_labels && names(grant.edge_labels);
    const hidden = grant.hidden_properties?.join(', ');
    const part = [vertices && t('admin.role.part_vertices', {names: vertices}), edges && t('admin.role.part_edges', {names: edges}),
        hidden && t('admin.role.part_hidden', {names: hidden})].filter(Boolean).join('; ');
    const graph = prefix === null ? graphs[grant.graph] ?? grant.graph : t('admin.role.prefix', {prefix});
    return (
        <Tag className={c.grantTag}>
            {grant.graph === EVERY ? t('admin.role.every_graph') : graph}: {rights.join(', ')}
            {part && ` (${part})`}
        </Tag>
    );
};

const Roles = ({space, onSpace}) => {
    const {t} = useTranslation();
    const [editing, setEditing] = useState(null);
    const load = useCallback(() => (space ? api.auth.getRoles(space) : null), [space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const {data: all} = useLoad(useCallback(() => (space ? api.manage.getGraphList(space, {page_size: -1}) : null), [space]));
    const graphs = Object.fromEntries((all?.records ?? []).map(graph => [graph.name, graph.nickname || graph.name]));

    const remove = role => Modal.confirm({
        title: t('admin.role.delete_title', {name: role.name}),
        content: t('admin.role.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.auth.deleteRole(space, role.id);
            if (answer?.status !== 200) return;
            message.success(t('common.msg.success'));
            reload();
        },
    });

    return (
        <>
            <div className={c.bar}>
                <SpaceSelect labelled value={space} onChange={onSpace} />
                <Button type='primary' icon={<PlusOutlined />} disabled={!data} onClick={() => setEditing({})}>{t('admin.role.create')}</Button>
            </div>
            <LoadFailed load={list} />
            <Table
                rowKey='id'
                loading={loading}
                dataSource={data}
                pagination={{hideOnSinglePage: true}}
                columns={[
                    {
                        title: t('admin.role.name'),
                        width: 220,
                        dataIndex: 'name',
                    },
                    {title: t('admin.account.description'), dataIndex: 'description'},
                    {
                        title: t('admin.role.grants'),
                        render: (_, row) => <Space size={4} wrap>{row.grants.map(grant => <Grant key={JSON.stringify(grant)} grant={grant} graphs={graphs} />)}</Space>,
                    },
                    {
                        title: t('admin.action'),
                        width: 150,
                        render: (_, row) => (
                            <Space>
                                <Button type='link' size='small' onClick={() => setEditing(row)}>{t('common.action.edit')}</Button>
                                <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>
                            </Space>
                        ),
                    },
                ]}
            />
            {editing && (
                <RoleForm
                    space={space}
                    role={editing}
                    onClose={changed => {
                        setEditing(null);
                        if (changed) reload();
                    }}
                />
            )}
        </>
    );
};

export default Roles;
