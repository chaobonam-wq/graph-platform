/** Tạo nhiều tài khoản từ một file CSV. Xem trước rồi mới tạo; một dòng sai thì máy chủ không tạo dòng nào. */

import {useState} from 'react';
import {Alert, Button, message, Modal, Table, Upload} from 'antd';
import {UploadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import {readAccounts} from './csv';
import c from '../index.module.scss';

const MOST = 200;

const ImportAccounts = ({onClose}) => {
    const {t} = useTranslation();
    const [accounts, setAccounts] = useState([]);
    const [saving, setSaving] = useState(false);

    const read = async file => {
        setAccounts(readAccounts(await file.text()));
        return false;
    };
    const save = async () => {
        setSaving(true);
        try {
            const answer = await api.auth.createAccounts(accounts);
            if (answer?.status !== 200) return;
            message.success(t('admin.account.imported', {count: answer.data.created}));
            onClose(true);
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Modal
            open
            width={720}
            title={t('admin.account.import')}
            okText={t('admin.account.import_ok', {count: accounts.length})}
            okButtonProps={{disabled: accounts.length === 0 || accounts.length > MOST}}
            confirmLoading={saving}
            onOk={save}
            onCancel={() => onClose(false)}
        >
            <p className={c.note}>{t('admin.account.import_note')}</p>
            <Upload accept='.csv,text/csv' maxCount={1} beforeUpload={file => read(file)}>
                <Button icon={<UploadOutlined />}>{t('admin.account.choose_file')}</Button>
            </Upload>
            {accounts.length > MOST && <Alert type='error' showIcon title={t('admin.account.too_many', {count: MOST})} />}
            {accounts.length > 0 && (
                <Table
                    size='small'
                    style={{marginTop: 16}}
                    rowKey={(_, index) => index}
                    dataSource={accounts}
                    pagination={{pageSize: 8, hideOnSinglePage: true}}
                    columns={[
                        {title: t('admin.account.username'), dataIndex: 'username'},
                        {title: t('admin.account.password'), dataIndex: 'password', render: text => '•'.repeat(Math.min(text.length, 12))},
                        {title: t('admin.account.nickname'), dataIndex: 'nickname'},
                        {title: t('admin.account.description'), dataIndex: 'description', ellipsis: true},
                    ]}
                />
            )}
        </Modal>
    );
};

export default ImportAccounts;
