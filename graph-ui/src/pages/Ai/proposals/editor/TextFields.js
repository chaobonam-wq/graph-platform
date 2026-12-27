import {useCallback} from 'react';
import {Form, Input, Radio, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../../../api';
import useLoad from '../../../../customHook/request/useLoad';
import * as rules from '../../../../utils/form/rules';
import {byLabel} from '../../../../utils/query/search';

/** Các ô chọn văn bản cho AI đọc: một tài liệu đã tải lên, hoặc đoạn chữ dán vào. Dùng bên trong một Form. */
const TextFields = ({space, graph, noteHint}) => {
    const {t} = useTranslation();
    const from = Form.useWatch('from');
    const load = useCallback(() => api.ai.getDocuments(space, graph, {page_size: -1}), [graph, space]);
    const {data, loading} = useLoad(load);
    return (
        <>
            <Form.Item name='from'>
                <Radio.Group
                    optionType='button'
                    buttonStyle='solid'
                    options={['text', 'document'].map(value => ({value, label: t(`ai.proposal.from.${value}`)}))}
                />
            </Form.Item>
            {from === 'document' && (
                <Form.Item name='document_id' label={t('ai.document.name')} rules={[rules.required()]}>
                    <Select
                        showSearch={byLabel}
                        loading={loading}
                        placeholder={t('ai.proposal.choose_document')}
                        notFoundContent={loading ? undefined : <>{t('ai.document.empty')}. <Link to='/documents'>{t('ai.document.upload')}</Link></>}
                        options={(data?.records ?? []).map(one => ({value: one.id, label: one.name}))}
                    />
                </Form.Item>
            )}
            {from === 'text' && (
                <Form.Item name='text' label={t('ai.proposal.text')} rules={[rules.required()]}><Input.TextArea rows={8} /></Form.Item>
            )}
            <Form.Item name='note' label={t('ai.proposal.note')} extra={noteHint}><Input.TextArea maxLength={2000} rows={2} /></Form.Item>
        </>
    );
};

/** Bỏ những ô không thuộc cách chọn hiện tại. */
export const readText = ({from, document_id: document, text, note, ...rest}) =>
    ({...rest, note: note || null, ...(from === 'document' ? {document_id: document} : {text})});

export default TextFields;
