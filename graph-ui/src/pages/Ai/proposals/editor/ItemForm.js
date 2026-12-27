import {useMemo, useState} from 'react';
import {Form, Input, Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../../api';
import useLabels from '../../../../customHook/graph/useLabels';
import PropertyFields, {editable} from '../../../../modules/component/PropertyFields';
import c from '../../index.module.scss';

const orNull = value => (value === undefined || value === '' ? null : value);

/**
 * Sửa một mục trước khi nhận. Ô để trống nghĩa là không có thuộc tính đó.
 *
 * @param title mục này là gì, viết cho người đọc
 */
const ItemForm = ({space, graph, proposal, item, title, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [busy, setBusy] = useState(false);
    const {data: labels, loading} = useLabels(space, graph);
    const vertex = item.kind === 'VERTEX';
    const label = (vertex ? labels?.vertices : labels?.edges)?.find(one => one.name === item.label);
    // Thuộc tính không còn trong schema vẫn hiện ra, để người duyệt thấy mà xóa.
    const fields = useMemo(() => {
        const known = label?.properties ?? [];
        const strange = Object.keys(item.properties).filter(name => !known.some(property => property.name === name));
        // Đỉnh đã có trong đồ thị thì phần bắt buộc cũng đã có, không cần điền lại.
        return [...known.map(property => ({...property, nullable: property.nullable || item.exists})), ...strange.map(name => ({name, nullable: true}))];
    }, [item, label]);

    const save = async ({name, values}) => {
        setBusy(true);
        try {
            const properties = Object.fromEntries(fields.map(field => [field.name, orNull(values?.[field.name])]));
            const answer = await api.ai.saveItem(space, graph, proposal, item.id, {name, properties});
            if (answer?.status === 200) onClose(true);
        }
        finally {
            setBusy(false);
        }
    };

    return (
        <Modal open title={title} loading={loading} okText={t('common.action.save')} confirmLoading={busy} onOk={form.submit} onCancel={() => onClose()}>
            {item.quote && <blockquote className={c.quote}>{item.quote}</blockquote>}
            <Form form={form} layout='vertical' onFinish={save} initialValues={{name: item.name, values: Object.fromEntries(Object.entries(item.properties).map(([name, value]) => [name, editable(value)]))}}>
                {/* Loại có khóa chính thì tên lấy từ chính các ô bên dưới. */}
                {vertex && label?.id_strategy !== 'PRIMARY_KEY' && <Form.Item name='name' label={t('ai.proposal.item_name')}><Input /></Form.Item>}
                <PropertyFields properties={fields} base={['values']} />
            </Form>
        </Modal>
    );
};

export default ItemForm;
