/** Khai báo mô hình cho một việc, gọi thử được trước khi lưu. */

import {useState} from 'react';
import {Alert, AutoComplete, Button, Checkbox, Form, Input, Modal, Select, Switch} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import * as rules from '../../../utils/form/rules';
import {took} from '../../../utils/format/units';
import c from '../index.module.scss';

const PROVIDERS = {
    OPENAI: {address: 'https://api.openai.com/v1', models: []},
    OLLAMA: {address: 'http://localhost:11434/v1', models: ['qwen3.5:4b-q4_K_M'], vectors: ['qwen3-embedding:0.6b']},
    ANTHROPIC: {address: 'https://api.anthropic.com', models: ['claude-opus-5-6', 'claude-sonnet-5-6', 'claude-haiku-5-5']},
};

const ModelForm = ({purpose, model, onClose}) => {
    const {t, i18n: {language}} = useTranslation();
    const [form] = Form.useForm();
    const provider = Form.useWatch('provider', form) ?? model?.provider ?? 'OPENAI';
    const [busy, setBusy] = useState('');
    const [tried, setTried] = useState(null);
    // Claude không có mô hình đổi chữ thành vector.
    const providers = Object.keys(PROVIDERS).filter(one => purpose !== 'EMBEDDING' || one !== 'ANTHROPIC');

    const readForm = () => {
        const {key, forget, base_url: address, ...rest} = form.getFieldsValue(true);
        // Khóa để trống nghĩa là giữ khóa đang lưu; máy chủ không bao giờ gửi khóa cũ về đây.
        return {...rest, base_url: address || PROVIDERS[provider].address, key: forget ? '' : key || null};
    };
    const send = async (kind, call) => {
        try {
            await form.validateFields();
        }
        catch {
            return;
        }
        setBusy(kind);
        try {
            await call(readForm());
        }
        finally {
            setBusy('');
        }
    };
    const test = () => send('test', async data => {
        const answer = await api.ai.testModel(purpose, data).catch(failure => failure);
        const {duration_ms: duration, dimensions} = answer?.data ?? {};
        setTried(answer?.status === 200
            ? {type: 'success', title: t(dimensions ? 'ai.settings.works_vector' : 'ai.settings.works', {time: took(duration, t, language), dimensions})}
            : {type: 'error', title: answer?.message});
    });
    const save = () => send('save', async data => {
        const answer = await api.ai.saveModel(purpose, data);
        if (answer?.status === 200) onClose(true);
    });

    return (
        <Modal
            open
            width={640}
            title={t(`ai.settings.purpose.${purpose}`)}
            onCancel={() => onClose()}
            footer={(
                <>
                    {tried && <Alert showIcon className={c.notice} {...tried} />}
                    <Button loading={busy === 'test'} disabled={busy === 'save'} onClick={test}>{t('ai.settings.test')}</Button>
                    <Button type='primary' loading={busy === 'save'} disabled={busy === 'test'} onClick={save}>{t('common.action.save')}</Button>
                </>
            )}
        >
            <Form
                form={form}
                layout='vertical'
                autoComplete='off'
                initialValues={model ?? {provider: 'OPENAI', enabled: true, share_data: false}}
                onValuesChange={changed => {
                    if (changed.provider) form.setFieldsValue({base_url: undefined, model: undefined});
                    setTried(null);
                }}
            >
                <Form.Item name='provider' label={t('ai.settings.service')}>
                    <Select options={providers.map(value => ({value, label: t(`ai.settings.provider.${value}`)}))} />
                </Form.Item>
                <Form.Item name='base_url' label={t('ai.settings.address')}><Input placeholder={PROVIDERS[provider].address} /></Form.Item>
                <Form.Item name='model' label={t('ai.settings.model')} rules={[rules.required()]}>
                    <AutoComplete options={((purpose === 'EMBEDDING' && PROVIDERS[provider].vectors) || PROVIDERS[provider].models).map(value => ({value}))} />
                </Form.Item>
                {provider !== 'OLLAMA' && (
                    <Form.Item name='key' label={t('ai.settings.key')} extra={t('ai.settings.key_note')}>
                        <Input.Password autoComplete='new-password' placeholder={model?.has_key ? t('ai.settings.key_kept') : ''} />
                    </Form.Item>
                )}
                {model?.has_key && <Form.Item name='forget' valuePropName='checked'><Checkbox>{t('ai.settings.forget_key')}</Checkbox></Form.Item>}
                <Form.Item name='share_data' label={t('ai.settings.share')} valuePropName='checked' extra={t('ai.settings.share_note')}><Switch /></Form.Item>
                <Form.Item name='enabled' label={t('ai.settings.enabled')} valuePropName='checked'><Switch /></Form.Item>
            </Form>
        </Modal>
    );
};

export default ModelForm;
