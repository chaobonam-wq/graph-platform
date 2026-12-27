/** Ai có mặt trong một không gian, và mang những vai trò nào. */

import {useCallback, useState} from 'react';
import {Button, Checkbox, Form, message, Modal, Select, Space, Table, Tag} from 'antd';
import {PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useLocation, useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import SpaceSelect from '../../../components/SpaceSelect';
import useLoad from '../../../customHook/request/useLoad';
import c from '../index.module.scss';
import {byLabel} from '../../../utils/query/search';

const loadAll = async space => {
    const [members, roles] = await Promise.all([api.auth.getMembers(space), api.auth.getRoles(space)]);
    return members?.status === 200 && roles?.status === 200
        ? {status: 200, data: {members: members.data, roles: roles.data}} : members;
};

const MemberForm = ({space, member, roles, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [saving, setSaving] = useState(false);
    const [query, setQuery] = useState('');
    // Chọn xong một vai trò là đóng danh sách lại, để nó không che mất nút Lưu.
    const [choosing, setChoosing] = useState(false);
    const admin = Form.useWatch('admin', form);
    const known = member.username;
    const find = useCallback(() => (known ? null : api.auth.findAccounts(space, query)), [known, query, space]);
    const {data: found, loading} = useLoad(find);

    const save = async values => {
        setSaving(true);
        try {
            const answer = await api.auth.saveMember(space, known ?? values.username, {
                admin: Boolean(values.admin), roles: values.roles ?? [],
            });
            if (answer?.status !== 200) return;
            message.success(t('common.msg.success'));
            onClose(true);
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Modal
            open
            title={known ? t('admin.member.edit_title', {name: known}) : t('admin.member.add')}
            okText={t('common.action.save')}
            confirmLoading={saving}
            onOk={form.submit}
            onCancel={() => onClose(false)}
        >
            <Form form={form} layout='vertical' initialValues={member} onFinish={save}>
                {!known && (
                    <Form.Item name='username' label={t('admin.member.account')} rules={[{required: true, message: t('common.validation.required')}]}>
                        <Select
                            showSearch={{filterOption: false, onSearch: setQuery}}
                            loading={loading}
                            placeholder={t('admin.member.find')}
                            options={(found ?? []).map(({username, nickname}) => ({value: username, label: `${username} (${nickname})`}))}
                        />
                    </Form.Item>
                )}
                <Form.Item name='admin' valuePropName='checked' extra={t('admin.member.admin_note')}>
                    <Checkbox>{t('admin.member.admin')}</Checkbox>
                </Form.Item>
                {!admin && (
                    <Form.Item
                        name='roles'
                        label={t('admin.member.roles')}
                        extra={t('admin.member.roles_note')}
                        rules={[{required: true, message: t('common.validation.required')}]}
                    >
                        <Select
                            showSearch={byLabel}
                            mode='multiple'
                            open={choosing}
                            onOpenChange={setChoosing}
                            onSelect={() => setChoosing(false)}
                            options={roles.map(role => ({value: role.id, label: role.name}))}
                        />
                    </Form.Item>
                )}
            </Form>
        </Modal>
    );
};

const Members = ({space, onSpace}) => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    // Người vừa được chọn bên trang Tài khoản để cấp quyền.
    const grant = useLocation().state?.grant;
    const [editing, setEditing] = useState(grant ? {username: grant, roles: []} : null);
    const load = useCallback(() => (space ? loadAll(space) : null), [space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const roles = data?.roles ?? [];
    const names = Object.fromEntries(roles.map(role => [role.id, role.name]));

    const remove = member => Modal.confirm({
        title: t('admin.member.remove_title', {name: member.username}),
        content: t('admin.member.remove_note'),
        okText: t('admin.member.remove'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.auth.removeMember(space, member.username);
            if (answer?.status === 200) reload();
        },
    });

    return (
        <>
            <div className={c.bar}>
                <SpaceSelect labelled value={space} onChange={onSpace} />
                <Button type='primary' icon={<PlusOutlined />} disabled={!data} onClick={() => setEditing({})}>{t('admin.member.add')}</Button>
            </div>
            <LoadFailed load={list} />
            <Table
                rowKey='username'
                loading={loading}
                dataSource={data?.members}
                pagination={{hideOnSinglePage: true}}
                locale={{emptyText: t('admin.member.empty')}}
                columns={[
                    {title: t('admin.account.username'), dataIndex: 'username'},
                    {title: t('admin.account.nickname'), dataIndex: 'nickname'},
                    {
                        title: t('admin.member.roles'),
                        render: (_, row) => (
                            <Space size={4} wrap>
                                {row.admin && <Tag color='processing'>{t('admin.member.admin')}</Tag>}
                                {!row.admin && row.roles.map(id => <Tag key={id}>{names[id]}</Tag>)}
                            </Space>
                        ),
                    },
                    {
                        title: t('admin.action'),
                        width: 200,
                        render: (_, row) => (
                            <Space>
                                <Button type='link' size='small' onClick={() => setEditing(row)}>{t('admin.member.change')}</Button>
                                <Button type='link' size='small' danger onClick={() => remove(row)}>{t('admin.member.remove')}</Button>
                            </Space>
                        ),
                    },
                ]}
            />
            {editing && data && (
                <MemberForm
                    space={space}
                    member={editing}
                    roles={roles}
                    onClose={changed => {
                        setEditing(null);
                        // Bỏ lời nhắn đi, không thì tải lại trang là khung này tự mở nữa.
                        if (grant) navigate('.', {replace: true, state: null});
                        if (changed) reload();
                    }}
                />
            )}
        </>
    );
};

export default Members;
