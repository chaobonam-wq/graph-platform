/** Danh sách tài khoản của cả máy chủ. Chỉ quản trị hệ thống thấy. */

import {useCallback, useState} from 'react';
import {Button, Input, message, Modal, Space, Table, Tag} from 'antd';
import {PlusOutlined, UploadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import {useAuthContext} from '../../../auth/AuthContext';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import AccountForm from './AccountForm';
import ImportAccounts from './ImportAccounts';
import {writeTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

const loadSpaces = () => api.manage.getGraphSpaceList({page_size: -1}, {suppressBusinessErrorToast: true});

const Accounts = () => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const {data: spaces} = useLoad(loadSpaces);
    const spaceName = name => spaces?.records?.find(one => one.name === name)?.nickname || name;
    const {context} = useAuthContext();
    const [asked, setAsked] = useState({query: '', page_no: 1, page_size: 10});
    const [editing, setEditing] = useState(null);
    const [importing, setImporting] = useState(false);
    const load = useCallback(() => api.auth.getAccounts(asked), [asked]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const close = useCallback(changed => {
        setEditing(null);
        setImporting(false);
        if (changed) reload();
    }, [reload]);

    const remove = account => Modal.confirm({
        title: t('admin.account.delete_title', {name: account.username}),
        content: t('admin.account.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.auth.deleteAccount(account.username);
            if (answer?.status !== 200) return;
            message.success(t('common.msg.success'));
            reload();
        },
    });

    const columns = [
        {title: t('admin.account.username'), dataIndex: 'username'},
        {title: t('admin.account.nickname'), dataIndex: 'nickname'},
        {
            title: t('admin.account.rights'),
            width: 240,
            render: (_, row) => (
                <Space size={4} wrap>
                    {row.disabled && <Tag color='error'>{t('admin.account.disabled')}</Tag>}
                    {row.super_admin && <Tag color='processing'>{t('admin.account.super_admin')}</Tag>}
                    {/* Tạo tài khoản xong người ta hay tưởng là dùng được ngay. */}
                    {!row.super_admin && row.spaces.length === 0 && (
                        <>
                            <span className={c.muted}>{t('admin.account.no_access')}</span>
                            <Button type='link' size='small' onClick={() => navigate('/account/members', {state: {grant: row.username}})}>
                                {t('admin.account.give')}
                            </Button>
                        </>
                    )}
                    {row.spaces.map(({space, admin}) => (
                        <Tag key={space}>{t(admin ? 'admin.account.space_admin' : 'admin.account.space_member', {space: spaceName(space)})}</Tag>
                    ))}
                </Space>
            ),
        },
        {title: t('admin.account.description'), dataIndex: 'description', ellipsis: true},
        {title: t('admin.created_at'), dataIndex: 'created_at', width: 170, render: writeTime},
        {
            title: t('admin.action'),
            width: 150,
            render: (_, row) => (
                <Space>
                    <Button type='link' size='small' onClick={() => setEditing(row)}>{t('common.action.edit')}</Button>
                    <Button
                        type='link'
                        size='small'
                        danger
                        disabled={row.username === context?.user_name}
                        onClick={() => remove(row)}
                    >
                        {t('common.action.delete')}
                    </Button>
                </Space>
            ),
        },
    ];

    return (
        <>
            <div className={c.bar}>
                <Input.Search
                    allowClear
                    style={{width: 280}}
                    placeholder={t('admin.account.search')}
                    onSearch={query => setAsked(old => ({...old, query, page_no: 1}))}
                />
                <Space>
                    <Button icon={<UploadOutlined />} onClick={() => setImporting(true)}>{t('admin.account.import')}</Button>
                    <Button type='primary' icon={<PlusOutlined />} onClick={() => setEditing({})}>{t('admin.account.create')}</Button>
                </Space>
            </div>
            <LoadFailed load={list} />
            <Table
                rowKey='username'
                columns={columns}
                dataSource={data?.records}
                loading={loading}
                scroll={{x: 900}}
                pagination={{
                    current: asked.page_no,
                    pageSize: asked.page_size,
                    total: data?.total,
                    showSizeChanger: true,
                    onChange: (page_no, page_size) => setAsked(old => ({...old, page_no, page_size})),
                }}
            />
            {editing && <AccountForm account={editing} mine={editing.username === context?.user_name} onClose={close} />}
            {importing && <ImportAccounts onClose={close} />}
        </>
    );
};

export default Accounts;
