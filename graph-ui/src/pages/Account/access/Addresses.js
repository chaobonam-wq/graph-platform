/** Những địa chỉ mạng được phép gọi máy chủ. Danh sách trống là ai cũng gọi được. */

import {useCallback} from 'react';
import {Alert, Button, Form, Input, Modal, Table} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import * as rules from '../../../utils/form/rules';
import useLoad from '../../../customHook/request/useLoad';
import c from '../index.module.scss';

const Addresses = () => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const load = useCallback(() => api.auth.getAddresses(), []);
    const {data, loading, reload} = useLoad(load);

    const add = async values => {
        const answer = await api.auth.addAddress(values);
        if (answer?.status !== 200) return;
        form.resetFields();
        reload();
    };
    const remove = row => Modal.confirm({
        title: t('admin.address.delete_title', {address: row.address}),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.auth.deleteAddress(row.id);
            if (answer?.status === 200) reload();
        },
    });

    return (
        <>
            <p className={c.note}>{t('admin.address.note')}</p>
            {data && data.addresses.length === 0 && <Alert type='info' showIcon title={t('admin.address.open')} style={{marginBottom: 16}} />}
            <Form form={form} layout='inline' onFinish={add} className={c.address}>
                <Form.Item name='address' label={t('admin.address.address')} rules={[rules.required()]}>
                    <Input placeholder='192.168.1.0/24' />
                </Form.Item>
                <Form.Item name='note' label={t('admin.address.remark')}><Input /></Form.Item>
                <Button type='primary' htmlType='submit'>{t('admin.address.add')}</Button>
                {data && <Button type='link' onClick={() => form.setFieldValue('address', data.current)}>{t('admin.address.current', {address: data.current})}</Button>}
            </Form>
            <Table
                rowKey='id'
                loading={loading}
                dataSource={data?.addresses}
                pagination={{hideOnSinglePage: true}}
                columns={[
                    {title: t('admin.address.address'), dataIndex: 'address', width: 260},
                    {title: t('admin.address.remark'), dataIndex: 'note'},
                    {title: t('admin.action'), width: 100, render: (_, row) => <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>},
                ]}
            />
        </>
    );
};

export default Addresses;
