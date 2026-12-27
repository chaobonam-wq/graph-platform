/** API token của mình, để chương trình khác gọi API thay mình với đúng quyền của mình. */

import {useCallback, useState} from 'react';
import {Alert, Button, Form, Input, Modal, Select, Table, Typography} from 'antd';
import {PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../api';
import * as rules from '../../utils/form/rules';
import useLoad from '../../customHook/request/useLoad';
import {writeTime} from '../../utils/format/moment';
import style from './index.module.scss';

const FOREVER = 0;

const Tokens = () => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [creating, setCreating] = useState(false);
    const [created, setCreated] = useState(null);
    const load = useCallback(() => api.auth.getTokens(), []);
    const {data, loading, reload} = useLoad(load);

    const create = async ({name, days}) => {
        const answer = await api.auth.createToken({name, days: days === FOREVER ? undefined : days});
        if (answer?.status !== 200) return;
        setCreating(false);
        setCreated(answer.data);
        reload();
    };
    const remove = token => Modal.confirm({
        title: t('admin.token.delete_title', {name: token.name}),
        content: t('admin.token.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.auth.deleteToken(token.id);
            if (answer?.status === 200) reload();
        },
    });

    return (
        <section className={style.tokens} aria-labelledby='tokens-title'>
            <header>
                <h3 id='tokens-title'>{t('admin.token.title')}</h3>
                <Button icon={<PlusOutlined />} onClick={() => setCreating(true)}>{t('admin.token.create')}</Button>
            </header>
            <p>{t('admin.token.note')} <a href='/api/docs' target='_blank' rel='noreferrer'>{t('help.api')}</a></p>
            <Table
                size='small'
                rowKey='id'
                loading={loading}
                dataSource={data}
                pagination={false}
                locale={{emptyText: t('admin.token.empty')}}
                columns={[
                    {title: t('admin.token.name'), dataIndex: 'name'},
                    {title: t('admin.created_at'), dataIndex: 'created_at', render: writeTime},
                    {title: t('admin.token.expires_at'), dataIndex: 'expires_at', render: time => writeTime(time) ?? t('admin.token.never')},
                    {title: t('admin.token.last_used'), dataIndex: 'last_used', render: time => time ?? t('admin.token.not_used')},
                    {title: t('admin.action'), width: 90, render: (_, row) => <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>},
                ]}
            />
            <Modal open={creating} destroyOnHidden title={t('admin.token.create')} okText={t('common.action.create')} onOk={form.submit} onCancel={() => setCreating(false)}>
                <Form form={form} layout='vertical' initialValues={{days: 90}} onFinish={create}>
                    <Form.Item name='name' label={t('admin.token.name')} extra={t('admin.token.name_note')} rules={[rules.required(), rules.max(48)]}><Input /></Form.Item>
                    <Form.Item name='days' label={t('admin.token.days')}>
                        <Select options={[30, 90, 365, FOREVER].map(days => ({value: days, label: days === FOREVER ? t('admin.token.never') : t('admin.token.day_count', {count: days})}))} />
                    </Form.Item>
                </Form>
            </Modal>
            <Modal open={Boolean(created)} title={t('admin.token.created_title')} footer={<Button type='primary' onClick={() => setCreated(null)}>{t('admin.token.copied')}</Button>} closable={false}>
                <Alert type='warning' showIcon title={t('admin.token.once')} />
                <Typography.Paragraph copyable code style={{margin: '16px 0'}}>{created?.secret ?? ''}</Typography.Paragraph>
                <Typography.Paragraph type='secondary'>{t('admin.token.usage')}<br /><code>Authorization: Bearer {'<token>'}</code></Typography.Paragraph>
            </Modal>
        </section>
    );
};

export default Tokens;
