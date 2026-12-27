/** Cách đọc chữ trong nguồn và khi nào thì chạy. Nằm trong một Form. */

import {AutoComplete, Button, Form, Input, InputNumber, Radio, Select, Space, Switch} from 'antd';
import {useTranslation} from 'react-i18next';
import TimeField from '../../../../components/TimeField';
import * as rules from '../../../../utils/form/rules';
import {DAYS} from '../../../Operations/backup/plan';
import {byLabel} from '../../../../utils/query/search';
import c from '../../index.module.scss';

const DATES = ['dd/MM/yyyy', 'dd/MM/yyyy HH:mm:ss', 'MM/dd/yyyy', 'yyyyMMdd', 'epoch_s', 'epoch_ms'];

export const Reading = ({columns}) => {
    const {t} = useTranslation();
    return (
        <>
            <div className={c.fields}>
                <Form.Item name='date_format' label={t('ingest.option.date_format')} extra={t('ingest.option.date_format_note')}>
                    <AutoComplete allowClear options={DATES.map(value => ({value, label: value.startsWith('epoch') ? `${value} · ${t(`ingest.option.${value}`)}` : value}))} />
                </Form.Item>
                <Form.Item name='null_values' label={t('ingest.option.null_values')} extra={t('ingest.option.null_values_note')}><Select mode='tags' open={false} /></Form.Item>
                <Form.Item name='list_separator' label={t('ingest.option.list_separator')} extra={t('ingest.option.list_separator_note')}><Input maxLength={5} /></Form.Item>
                <Form.Item name='decimal_comma' label={t('ingest.option.decimal_comma')} valuePropName='checked'><Switch /></Form.Item>
                <Form.Item name='max_errors' label={t('ingest.option.max_errors')} extra={t('ingest.option.max_errors_note')} rules={[rules.required()]}><InputNumber min={0} max={100_000} precision={0} /></Form.Item>
            </div>
            <Form.List name='values'>
                {(rows, {add, remove}) => (
                    <Form.Item label={t('ingest.option.values')} extra={t('ingest.option.values_note')}>
                        {rows.map(({key, name}) => (
                            <Space key={key} align='baseline' wrap>
                                <Form.Item name={[name, 'column']}><Select showSearch={byLabel} style={{width: 200}} placeholder={t('ingest.rule.column')} options={columns.map(column => ({value: column, label: column}))} /></Form.Item>
                                <Form.Item name={[name, 'from']}><Input placeholder={t('ingest.option.from')} /></Form.Item>
                                <span aria-hidden='true'>→</span>
                                <Form.Item name={[name, 'to']}><Input placeholder={t('ingest.option.to')} /></Form.Item>
                                <Button type='link' danger size='small' onClick={() => remove(name)}>{t('common.action.delete')}</Button>
                            </Space>
                        ))}
                        <div><Button size='small' onClick={() => add({})}>{t('ingest.option.add_value')}</Button></div>
                    </Form.Item>
                )}
            </Form.List>
        </>
    );
};

/** @param live nguồn này chạy suốt được */
export const Schedule = ({type}) => {
    const live = type === 'KAFKA';
    const {t} = useTranslation();
    const kind = Form.useWatch('kind') ?? 'none';
    const kinds = ['none', 'daily', 'weekly', 'custom', ...(live ? ['live'] : [])];
    return (
        <>
            <Form.Item name='kind'>
                <Radio.Group options={kinds.map(value => ({value, label: t(['none', 'live'].includes(value) ? `ingest.schedule.${value}` : `admin.plan.${value}`)}))} />
            </Form.Item>
            <Space align='start' wrap size={16}>
                {kind === 'weekly' && <Form.Item name='day' label={t('admin.plan.day')}><Select style={{width: 140}} options={DAYS.map(value => ({value, label: t(`admin.plan.days.${value}`)}))} /></Form.Item>}
                {(kind === 'daily' || kind === 'weekly') && <Form.Item name='time' label={t('admin.plan.time')} rules={[rules.required()]}><TimeField /></Form.Item>}
                {kind === 'custom' && <Form.Item name='cron' label={t('admin.plan.cron')} extra={t('admin.plan.cron_note')} rules={[rules.required()]}><Input placeholder='0 0 */6 * * *' /></Form.Item>}
                {!['none', 'live'].includes(kind) && <Form.Item name='enabled' label={t('ingest.schedule.enabled')} valuePropName='checked'><Switch /></Form.Item>}
                {kind !== 'live' && <Form.Item name='only_new' label={t('ingest.schedule.only_new')} extra={t('ingest.schedule.only_new_note')} valuePropName='checked'><Switch /></Form.Item>}
            </Space>
            {type === 'FILE' && !['none', 'live'].includes(kind) && <p className={c.note}>{t('ingest.schedule.file_note')}</p>}
            {kind === 'live' && <p className={c.note}>{t('ingest.schedule.live_note')}</p>}
        </>
    );
};
