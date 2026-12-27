/** Nhờ AI đọc một văn bản rồi đề xuất đỉnh và cạnh. */

import {useState} from 'react';
import {Alert, Form, Input, Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../../api';
import useLabels from '../../../../customHook/graph/useLabels';
import {readable} from '../../../../utils/graph/vertexText';
import TextFields, {readText} from './TextFields';
import c from '../../index.module.scss';

/**
 * @param start văn bản hoặc tài liệu chọn sẵn, đúng tên các ô của TextFields
 * @param onClose nhận đề xuất vừa tạo, hoặc không có gì nếu người dùng bỏ ngang
 */
const ProposalForm = ({space, graph, start, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [busy, setBusy] = useState(false);
    const {data: labels} = useLabels(space, graph);
    const kinds = labels?.vertices.map(({name}) => readable(name)).join(', ');
    const save = async values => {
        setBusy(true);
        try {
            const answer = await api.ai.createProposal(space, graph, readText(values));
            if (answer?.status === 200) onClose(answer.data);
        }
        finally {
            setBusy(false);
        }
    };
    return (
        <Modal open width={720} title={t('ai.proposal.create')} okText={t('ai.proposal.start')} confirmLoading={busy} onOk={form.submit} onCancel={() => onClose()}>
            <p className={c.note}>{t('ai.proposal.create_note')}</p>
            {kinds && <p className={c.note}>{t('ai.proposal.kinds', {kinds})}</p>}
            {kinds === '' && <Alert type='warning' showIcon className={c.notice} title={t('ai.proposal.no_kinds')} />}
            <Form form={form} layout='vertical' disabled={busy} onFinish={save} initialValues={{from: 'text', ...start}}>
                <TextFields space={space} graph={graph} noteHint={t('ai.proposal.note_hint')} />
                <Form.Item name='name' label={t('ai.proposal.name')} extra={t('ai.proposal.name_hint')}><Input maxLength={100} /></Form.Item>
            </Form>
        </Modal>
    );
};

export default ProposalForm;
