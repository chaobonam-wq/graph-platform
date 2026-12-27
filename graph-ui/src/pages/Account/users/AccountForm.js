import {useState} from 'react';
import {Checkbox, Form, Input, message, Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import * as rules from '../../../utils/form/rules';

/** @param account rỗng là tạo mới; khi sửa mà để trống mật khẩu thì giữ mật khẩu cũ */
const AccountForm = ({account, mine, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [saving, setSaving] = useState(false);
    const known = account.username;

    const save = async values => {
        setSaving(true);
        try {
            const body = {...values, password: values.password || undefined};
            const answer = known ? await api.auth.updateAccount(known, body) : await api.auth.createAccount(body);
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
            title={known ? t('admin.account.edit_title', {name: known}) : t('admin.account.create')}
            okText={t('common.action.save')}
            confirmLoading={saving}
            onOk={form.submit}
            onCancel={() => onClose(false)}
        >
            <Form form={form} layout='vertical' initialValues={account} onFinish={save}>
                {!known && (
                    <Form.Item name='username' label={t('admin.account.username')} extra={t('admin.account.username_rule')} rules={[rules.required()]}>
                        <Input autoComplete='off' />
                    </Form.Item>
                )}
                <Form.Item
                    name='password'
                    label={t(known ? 'admin.account.new_password' : 'admin.account.password')}
                    extra={t(known ? 'admin.account.new_password_note' : 'admin.account.password_rule')}
                    rules={[{required: !known, message: t('common.validation.required')}, {min: 8, message: t('admin.account.password_rule')}]}
                >
                    <Input.Password autoComplete='new-password' />
                </Form.Item>
                <Form.Item name='nickname' label={t('admin.account.nickname')} rules={[rules.max(48)]}><Input /></Form.Item>
                <Form.Item name='description' label={t('admin.account.description')} rules={[rules.max(500)]}><Input.TextArea rows={2} /></Form.Item>
                <Form.Item name='super_admin' valuePropName='checked' extra={t('admin.account.super_admin_note')} style={{marginBottom: 8}}>
                    <Checkbox disabled={mine}>{t('admin.account.super_admin')}</Checkbox>
                </Form.Item>
                {known && (
                    <Form.Item name='disabled' valuePropName='checked' extra={t('admin.account.disabled_note')}>
                        <Checkbox disabled={mine}>{t('admin.account.disable')}</Checkbox>
                    </Form.Item>
                )}
            </Form>
        </Modal>
    );
};

export default AccountForm;
