/** Nhật ký: ai, lúc nào, làm gì, được hay không. */

import {useCallback, useState} from 'react';
import {Button, Checkbox, DatePicker, Form, Input, Select, Table, Tag} from 'antd';
import {useTranslation} from 'react-i18next';
import LoadFailed from '../../components/LoadFailed';
import * as api from '../../api';
import useLoad from '../../customHook/request/useLoad';
import {writeExactTime} from '../../utils/format/moment';
import {byLabel} from '../../utils/query/search';
import {took} from '../../utils/format/units';

const DAY = 'YYYY-MM-DD';

/** Mã trả lời → lời giải thích. Mã lạ thì chỉ hiện con số. */
const REASONS = {
    400: 'invalid', 401: 'sign_in', 403: 'forbidden', 404: 'missing', 409: 'conflict', 413: 'too_large', 429: 'busy', 500: 'broken', 502: 'upstream', 503: 'unavailable',
};

const AuditLog = () => {
    const {t, i18n: {language}} = useTranslation();
    const [form] = Form.useForm();
    const [asked, setAsked] = useState({page_no: 1, page_size: 20});
    const load = useCallback(() => api.operations.getAudit(asked), [asked]);
    const list = useLoad(load);
    const {data, loading} = list;
    const {data: actions} = useLoad(api.operations.getAuditActions);

    const refused = status => (REASONS[status] ? t(`admin.audit.reasons.${REASONS[status]}`) : t('admin.audit.refused', {status}));

    const search = ({days, failed: onlyFailed, ...names}) => setAsked(old => ({
        ...names,
        failed: onlyFailed || undefined,
        from: days?.[0]?.format(DAY),
        to: days?.[1]?.format(DAY),
        page_no: 1,
        page_size: old.page_size,
    }));

    return (
        <>
            <Form form={form} layout='inline' onFinish={search} style={{marginBottom: 16, rowGap: 12}}>
                <Form.Item name='username'><Input allowClear placeholder={t('admin.audit.username')} style={{width: 150}} /></Form.Item>
                <Form.Item name='action'><Select allowClear showSearch={byLabel} placeholder={t('admin.audit.action')} style={{width: 230}} loading={!actions} options={(actions ?? []).map(value => ({value, label: value}))} /></Form.Item>
                <Form.Item name='space'><Input allowClear placeholder={t('admin.space')} style={{width: 140}} /></Form.Item>
                <Form.Item name='graph'><Input allowClear placeholder={t('admin.role.graph')} style={{width: 140}} /></Form.Item>
                <Form.Item name='days'><DatePicker.RangePicker allowEmpty={[true, true]} /></Form.Item>
                <Form.Item name='failed' valuePropName='checked'><Checkbox>{t('admin.audit.only_failed')}</Checkbox></Form.Item>
                <Button type='primary' htmlType='submit'>{t('admin.audit.search')}</Button>
            </Form>
            <LoadFailed load={list} />
            <Table
                size='small'
                rowKey='id'
                loading={loading}
                dataSource={data?.records}
                scroll={{x: 1000}}
                pagination={{
                    current: asked.page_no, pageSize: asked.page_size, total: data?.total, pageSizeOptions: [20, 50, 100], showSizeChanger: true,
                    onChange: (page_no, page_size) => setAsked(old => ({...old, page_no, page_size})),
                }}
                columns={[
                    {title: t('admin.audit.time'), dataIndex: 'created_at', width: 170, render: writeExactTime},
                    {title: t('admin.audit.username'), dataIndex: 'username', width: 140},
                    {title: t('admin.audit.address'), dataIndex: 'address', width: 140},
                    {title: t('admin.audit.action'), dataIndex: 'action'},
                    {title: t('admin.audit.place'), dataIndex: 'place'},
                    {title: t('admin.audit.target'), dataIndex: 'target', ellipsis: true},
                    {title: t('admin.audit.result'), dataIndex: 'status', width: 170, render: status => (status < 400 ? <Tag color='success'>{t('admin.audit.ok')}</Tag> : <Tag color='error' title={status}>{refused(status)}</Tag>)},
                    {title: t('admin.audit.duration'), dataIndex: 'duration', width: 100, align: 'right', render: value => took(value, t, language)},
                ]}
            />
        </>
    );
};

export default AuditLog;
