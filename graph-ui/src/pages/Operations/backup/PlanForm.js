/** Lịch sao lưu tự động của một đồ thị. */

import {useCallback, useState} from 'react';
import {Alert, Form, Input, InputNumber, message, Modal, Radio, Select, Skeleton} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import TimeField from '../../../components/TimeField';
import * as rules from '../../../utils/form/rules';
import useLoad from '../../../customHook/request/useLoad';
import {DAYS, readPlan, writePlan} from './plan';
import {writeTime} from '../../../utils/format/moment';

const PlanForm = ({space, graph, title, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [saving, setSaving] = useState(false);
    const load = useCallback(() => api.operations.getPlan(space, graph), [graph, space]);
    const {data} = useLoad(load);
    // Chưa có lịch thì không có gì để tắt: người bấm "Đặt lịch" là muốn đặt, nên chọn sẵn hằng ngày.
    const planned = Boolean(data?.cron);
    const current = {...readPlan(data?.cron), ...(planned ? {} : {kind: 'daily'})};
    const kind = Form.useWatch('kind', form) ?? current.kind;

    const save = async values => {
        setSaving(true);
        try {
            const answer = values.kind === 'none'
                ? await api.operations.deletePlan(space, graph)
                : await api.operations.savePlan(space, graph, {cron: writePlan(values), keep: values.keep});
            if (answer?.status !== 200) return;
            message.success(t(values.kind === 'none' ? 'admin.plan.removed' : 'admin.plan.saved'));
            onClose(true);
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Modal open title={t('admin.plan.title', {graph: title})} okText={t('common.action.save')} okButtonProps={{disabled: !data}} confirmLoading={saving} onOk={form.submit} onCancel={() => onClose(false)}>
            {!data ? <Skeleton active /> : (
                <Form form={form} layout='vertical' preserve initialValues={{...current, keep: data.keep}} onFinish={save}>
                    {data.last?.status === 'FAILED' && <Alert type='error' showIcon title={t('admin.plan.last_failed', {time: writeTime(data.last.updated_at)})} description={data.last.error} style={{marginBottom: 16}} />}
                    <Form.Item name='kind'>
                        <Radio.Group options={['daily', 'weekly', 'custom', ...(planned ? ['none'] : [])].map(value => ({value, label: t(`admin.plan.${value}`)}))} />
                    </Form.Item>
                    {kind === 'weekly' && (
                        <Form.Item name='day' label={t('admin.plan.day')}>
                            <Select options={DAYS.map(value => ({value, label: t(`admin.plan.days.${value}`)}))} />
                        </Form.Item>
                    )}
                    {(kind === 'daily' || kind === 'weekly') && (
                        <Form.Item name='time' label={t('admin.plan.time')} rules={[rules.required()]}><TimeField /></Form.Item>
                    )}
                    {kind === 'custom' && (
                        <Form.Item name='cron' label={t('admin.plan.cron')} extra={t('admin.plan.cron_note')} rules={[rules.required()]}><Input placeholder='0 0 */6 * * *' /></Form.Item>
                    )}
                    {kind !== 'none' && (
                        <Form.Item name='keep' label={t('admin.plan.keep')} extra={t('admin.plan.keep_note')} rules={[rules.required()]}><InputNumber min={1} max={100} precision={0} /></Form.Item>
                    )}
                    {data.next_at && <p>{t('admin.plan.next', {time: writeTime(data.next_at)})}</p>}
                </Form>
            )}
        </Modal>
    );
};

export default PlanForm;
