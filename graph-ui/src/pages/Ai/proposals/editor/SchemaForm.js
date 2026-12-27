/** Nhờ AI đọc một văn bản mẫu rồi gợi ý cấu trúc. Người dùng xem hình, sửa câu lệnh nếu cần, rồi mới thêm vào. */

import {useState} from 'react';
import {Alert, Button, Collapse, Form, Input, message, Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../../api';
import Suggestion from '../review/Suggestion';
import TextFields, {readText} from './TextFields';
import c from '../../index.module.scss';

/**
 * @param start văn bản hoặc tài liệu chọn sẵn, đúng tên các ô của TextFields
 * @param onClose nhận văn bản vừa dùng nếu cấu trúc đã đủ hoặc vừa được thêm, để đọc tiếp chính văn bản đó
 */
const SchemaForm = ({space, graph, start, onClose}) => {
    const {t} = useTranslation();
    const [form] = Form.useForm();
    const [busy, setBusy] = useState(false);
    const [suggestion, setSuggestion] = useState(null);
    const [script, setScript] = useState('');
    const send = async (call, done) => {
        setBusy(true);
        try {
            const answer = await call();
            if (answer?.status === 200) done(answer.data);
        }
        finally {
            setBusy(false);
        }
    };
    const suggest = values => send(() => api.ai.suggestSchema(space, graph, readText(values)), data => {
        setSuggestion(data);
        setScript(data.script);
    });
    const next = () => {
        const {from, text, document_id} = form.getFieldsValue(true);
        onClose({from, text, document_id});
    };
    const run = () => send(() => api.manage.addGraphSchema(space, graph, {'schema-groovy': script}), () => {
        message.success(t('ai.schema.done'));
        next();
    });
    const edited = suggestion && script !== suggestion.script;

    return (
        <Modal
            open
            width={820}
            title={t('ai.schema.title')}
            onCancel={() => onClose()}
            footer={suggestion === null ? <Button type='primary' loading={busy} onClick={form.submit}>{t('ai.schema.suggest')}</Button> : (
                <>
                    <Button disabled={busy} onClick={() => setSuggestion(null)}>{t('common.action.back')}</Button>
                    {suggestion.script
                        ? <Button type='primary' loading={busy} disabled={!script.trim()} onClick={run}>{t('ai.schema.run')}</Button>
                        : <Button type='primary' onClick={next}>{t('ai.schema.read')}</Button>}
                </>
            )}
        >
            {(suggestion === null || suggestion.script) && <p className={c.note}>{t(suggestion === null ? 'ai.schema.note' : 'ai.schema.review')}</p>}
            {/* Ẩn chứ không bỏ, để quay lại vẫn còn những gì đã điền. */}
            <Form form={form} layout='vertical' hidden={suggestion !== null} disabled={busy} onFinish={suggest} initialValues={{from: 'text', ...start}}>
                <TextFields space={space} graph={graph} noteHint={t('ai.schema.note_hint')} />
            </Form>
            {busy && suggestion === null && <Alert type='info' showIcon title={t('ai.waiting')} />}
            {suggestion !== null && (
                <>
                    {suggestion.problem && !edited && <Alert type='warning' showIcon className={c.notice} title={suggestion.problem} />}
                    {suggestion.script && !edited && <Suggestion value={suggestion} />}
                    {suggestion.script && (
                        <Collapse
                            ghost
                            defaultActiveKey={suggestion.problem ? ['script'] : []}
                            items={[{
                                key: 'script',
                                label: t('ai.schema.script'),
                                children: <Input.TextArea className={c.code} rows={12} value={script} aria-label={t('ai.schema.script')} onChange={event => setScript(event.target.value)} />,
                            }]}
                        />
                    )}
                </>
            )}
        </Modal>
    );
};

export default SchemaForm;
