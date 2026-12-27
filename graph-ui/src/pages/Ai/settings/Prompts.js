import {useState} from 'react';
import {Button, Collapse, Input, message, Space, Tag} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import c from '../index.module.scss';

const Prompt = ({prompt, onChange}) => {
    const {t} = useTranslation();
    const [content, setContent] = useState(prompt.content);
    const [busy, setBusy] = useState(false);
    const save = async next => {
        setBusy(true);
        try {
            const answer = await api.ai.savePrompt(prompt.name, next);
            if (answer?.status !== 200) return;
            setContent(answer.data.content);
            message.success(t('common.msg.success'));
            onChange();
        }
        finally {
            setBusy(false);
        }
    };
    return (
        <>
            <Input.TextArea className={c.code} autoSize={{minRows: 6, maxRows: 24}} value={content} aria-label={prompt.title} onChange={event => setContent(event.target.value)} />
            <Space className={c.after}>
                <Button type='primary' size='small' loading={busy} disabled={content === prompt.content} onClick={() => save(content)}>{t('common.action.save')}</Button>
                {prompt.customized && <Button size='small' disabled={busy} onClick={() => save(null)}>{t('ai.settings.original')}</Button>}
            </Space>
        </>
    );
};

/** Lời dặn gửi kèm mỗi lần gọi mô hình. */
const Prompts = ({prompts, onChange}) => {
    const {t} = useTranslation();
    return (
        <Collapse
            size='small'
            items={prompts.map(prompt => ({
                key: prompt.name,
                label: <>{prompt.title} {prompt.customized && <Tag>{t('ai.settings.customized')}</Tag>}</>,
                children: <Prompt prompt={prompt} onChange={onChange} />,
            }))}
        />
    );
};

export default Prompts;
