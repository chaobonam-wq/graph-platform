/** Tạo hoặc sửa một nguồn dữ liệu, xem thử được trước khi lưu. */

import {useState} from 'react';
import {Alert, Button, Form, Input, message, Modal, Radio} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import {useAuthContext} from '../../../auth/AuthContext';
import * as rules from '../../../utils/form/rules';
import RowsTable from '../RowsTable';
import SourceFields, {CONNECTING, TYPES} from './SourceFields';

/**
 * @param source nguồn đang sửa, null là tạo mới
 * @param onClose nhận nguồn vừa lưu, hoặc không có gì nếu người dùng bỏ ngang
 */
const DatasourceForm = ({space, source, onClose}) => {
    const {t} = useTranslation();
    const {context} = useAuthContext();
    const [form] = Form.useForm();
    const type = Form.useWatch('type', form) ?? source?.type ?? 'FILE';
    const [busy, setBusy] = useState('');
    const [seen, setSeen] = useState(null);
    const manages = context?.scopes?.all_graphspaces || context?.scopes?.admin_graphspaces?.includes(space);

    const readForm = () => {
        const {name, config = {}, password, reading} = form.getFieldsValue(true);
        const chosen = reading === 'query' ? {...config, table: null, schema: null} : {...config, query: null};
        return {name, type, config: type === 'DATABASE' ? chosen : config, password: password || null};
    };
    const send = (kind, call, done) => async () => {
        try {
            await form.validateFields();
        }
        catch {
            return;
        }
        setBusy(kind);
        try {
            const answer = await call(readForm());
            if (answer?.status === 200) done(answer.data);
        }
        finally {
            setBusy('');
        }
    };
    const look = send('preview', data => api.ingest.tryDatasource(space, source?.id, data), setSeen);
    const save = send('save', data => api.ingest.saveDatasource(space, source?.id, data), saved => {
        message.success(t('common.msg.success'));
        onClose(saved);
    });

    return (
        <Modal
            open
            width={820}
            title={source ? t('ingest.source.edit', {name: source.name}) : t('ingest.source.create')}
            onCancel={() => onClose()}
            footer={[
                <Button key='preview' loading={busy === 'preview'} onClick={look}>{t('ingest.source.preview')}</Button>,
                <Button key='save' type='primary' loading={busy === 'save'} onClick={save}>{t('common.action.save')}</Button>,
            ]}
        >
            <Form
                form={form}
                layout='vertical'
                autoComplete='off'
                initialValues={source ? {name: source.name, type: source.type, config: source.config, reading: source.config?.query ? 'query' : 'table'} : {type: 'FILE'}}
                onValuesChange={changed => {
                    // Mỗi loại nguồn có những ô riêng, đổi loại thì bỏ những gì đã điền cho loại cũ.
                    if (changed.type) form.setFieldsValue({config: null, password: undefined});
                    setSeen(null);
                }}
            >
                <Form.Item name='type'>
                    <Radio.Group
                        optionType='button'
                        buttonStyle='solid'
                        disabled={Boolean(source)}
                        options={TYPES.map(value => ({value, label: t(`ingest.source.types.${value}`), disabled: !manages && CONNECTING.includes(value)}))}
                    />
                </Form.Item>
                {!manages && <Alert type='info' showIcon title={t('ingest.source.admin_only')} style={{marginBottom: 16}} />}
                <Form.Item name='name' label={t('ingest.source.name')} rules={[rules.required()]}><Input /></Form.Item>
                <SourceFields key={type} type={type} space={space} source={source} readForm={readForm} />
            </Form>
            {seen && <RowsTable columns={seen.columns} rows={seen.rows} />}
        </Modal>
    );
};

export default DatasourceForm;
