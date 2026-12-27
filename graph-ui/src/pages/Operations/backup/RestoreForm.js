import {useState} from 'react';
import {Alert, Form, Input, Modal, Radio} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import technicalName from '../../../utils/format/technicalName';
import {writeTime} from '../../../utils/format/moment';
import NameFields, {useNames} from '../../Graph/edit/NameFields';

/** Khôi phục vào đồ thị cũ thì mất dữ liệu đang có, nên phải gõ lại tên đồ thị để xác nhận: tên hiển thị hay tên kỹ thuật đều được. */
const RestoreForm = ({space, backup, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [saving, setSaving] = useState(false);
    const {follow} = useNames(form);
    const exists = backup.graph_exists;
    const shown = backup.nickname || backup.graph;
    const nickname = exists ? t('admin.backup.copy_name', {name: shown.slice(0, 32)}) : shown;
    const isRight = text => [backup.graph, shown].includes(text?.trim());
    const target = Form.useWatch('target', form) ?? 'new';

    const save = async values => {
        setSaving(true);
        try {
            const old = values.target === 'old';
            const answer = await api.operations.restore(space, backup.id, old ? {replace: true} : {graph: values.graph, nickname: values.nickname});
            if (answer?.status === 200) onClose(answer.data);
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Modal
            open
            title={t('admin.backup.restore_title', {name: backup.nickname, time: writeTime(backup.created_at)})}
            okText={t('admin.backup.restore')}
            okButtonProps={{danger: target === 'old'}}
            confirmLoading={saving}
            onOk={form.submit}
            onCancel={() => onClose()}
        >
            <Form form={form} layout='vertical' initialValues={{target: 'new', nickname, graph: exists ? technicalName(nickname) : backup.graph}} onValuesChange={follow} onFinish={save}>
                <Form.Item name='target'>
                    <Radio.Group
                        options={[
                            {value: 'new', label: t('admin.backup.to_new')},
                            ...(exists ? [{value: 'old', label: t('admin.backup.to_old', {graph: shown})}] : []),
                        ]}
                    />
                </Form.Item>
                {target === 'new' ? (
                    <NameFields />
                ) : (
                    <>
                        <Alert type='warning' showIcon title={t('admin.backup.replace_note')} style={{marginBottom: 16}} />
                        <Form.Item
                            name='confirm'
                            label={t('admin.backup.confirm', {graph: shown})}
                            rules={[{validator: (_, value) => (isRight(value) ? Promise.resolve() : Promise.reject(new Error(t('admin.backup.confirm_wrong'))))}]}
                        >
                            <Input autoComplete='off' />
                        </Form.Item>
                    </>
                )}
            </Form>
        </Modal>
    );
};

export default RestoreForm;
