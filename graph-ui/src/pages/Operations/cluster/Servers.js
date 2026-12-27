/** Các máy chủ cùng giữ dữ liệu: máy nào là máy chính, máy nào mất liên lạc; đổi máy chính, thêm và bỏ máy. */

import {useEffect, useState} from 'react';
import {Alert, Button, Form, Input, message, Modal, Space, Table, Tag} from 'antd';
import {PlusOutlined, ReloadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import * as rules from '../../../utils/form/rules';
import {safety} from './safety';
import {number} from '../../../utils/format/units';
import c from '../index.module.scss';

const EVERY = 3_000;

const AddServer = ({onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [saving, setSaving] = useState(false);

    const save = async ({address}) => {
        setSaving(true);
        try {
            const answer = await api.operations.addServer(address.trim());
            if (answer?.status === 200) onClose(true);
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Modal open title={t('admin.servers.add')} okText={t('admin.servers.add')} confirmLoading={saving} onOk={form.submit} onCancel={() => onClose(false)}>
            <Form form={form} layout='vertical' onFinish={save}>
                <p className={c.note}>{t('admin.servers.add_note')}</p>
                <Form.Item name='address' label={t('admin.servers.address')} extra={t('admin.servers.address_note')} rules={[rules.required()]}>
                    <Input placeholder='d=10.0.0.4:8080:9080' autoComplete='off' spellCheck={false} />
                </Form.Item>
            </Form>
        </Modal>
    );
};

const Servers = () => {
    const {t, i18n: {language}} = useTranslation();
    const [adding, setAdding] = useState(false);
    const all = useLoad(api.operations.getServers);
    const {data, loading, reload} = all;
    const servers = data?.servers ?? [];
    const {alive, spare} = safety(servers);

    useEffect(() => {
        const timer = window.setInterval(() => document.visibilityState === 'visible' && reload(), EVERY);
        return () => window.clearInterval(timer);
    }, [reload]);

    const ask = (title, content, danger, done, work) => Modal.confirm({
        title,
        content,
        okButtonProps: {danger},
        onOk: async () => {
            const answer = await work();
            if (answer?.status === 200) message.success(done);
            reload();
        },
    });
    const lead = id => ask(t('admin.servers.lead_title', {id}), t('admin.servers.lead_note'), false, t('admin.servers.leading_soon', {id}), () => api.operations.leadServer(id));
    const remove = id => ask(t('admin.servers.remove_title', {id}), t('admin.servers.remove_note'), true, t('admin.servers.removed'), () => api.operations.removeServer(id));
    const closeForm = added => {
        setAdding(false);
        if (!added) return;
        message.success(t('admin.servers.added'));
        reload();
    };

    return (
        <>
            <div className={c.bar}>
                <Button type='primary' icon={<PlusOutlined />} onClick={() => setAdding(true)}>{t('admin.servers.add')}</Button>
                <Button className={c.push} icon={<ReloadOutlined />} onClick={reload}>{t('admin.refresh')}</Button>
            </div>
            <LoadFailed load={all} style={{marginBottom: 16}} />
            {data && (
                <Alert
                    showIcon
                    type={spare > 0 ? 'info' : 'warning'}
                    style={{marginBottom: 16}}
                    title={t('admin.servers.alive', {alive, total: servers.length})}
                    description={spare > 0 ? t('admin.servers.spare', {count: spare}) : t('admin.servers.no_spare')}
                />
            )}
            <Table
                size='small'
                rowKey='id'
                loading={loading && !data}
                dataSource={servers}
                pagination={false}
                scroll={{x: 'max-content'}}
                columns={[
                    {title: t('admin.servers.name'), dataIndex: 'id', width: 120},
                    {title: t('admin.servers.role'), dataIndex: 'leading', width: 130, render: leading => (leading ? <Tag color='processing'>{t('admin.servers.leader')}</Tag> : <Tag>{t('admin.servers.follower')}</Tag>)},
                    {title: t('admin.servers.state'), dataIndex: 'alive', width: 150, render: ok => (ok ? <Tag color='success'>{t('admin.servers.up')}</Tag> : <Tag color='error'>{t('admin.servers.down')}</Tag>)},
                    {title: t('admin.servers.behind'), dataIndex: 'behind', width: 150, align: 'right', render: value => number(value, language)},
                    {title: t('admin.servers.http'), dataIndex: 'http_address'},
                    {title: t('admin.servers.raft'), dataIndex: 'raft_address'},
                    {
                        title: t('admin.action'),
                        width: 220,
                        render: (_, {id, leading, alive: up}) => !leading && (
                            <Space>
                                <Button type='link' size='small' disabled={!up} onClick={() => lead(id)}>{t('admin.servers.lead')}</Button>
                                <Button type='link' size='small' danger onClick={() => remove(id)}>{t('admin.servers.remove')}</Button>
                            </Space>
                        ),
                    },
                ]}
            />
            {adding && <AddServer onClose={closeForm} />}
        </>
    );
};

export default Servers;
