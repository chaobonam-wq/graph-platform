import {Button, Modal, Space, Tag} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import c from '../index.module.scss';

/** Việc này đang dùng mô hình nào. Chưa chọn thì nói rõ điều gì sẽ xảy ra. */
const ModelCard = ({purpose, model, onEdit, onChange}) => {
    const {t} = useTranslation();
    const remove = () => Modal.confirm({
        title: t('ai.settings.remove_title'),
        content: t(`ai.settings.without.${purpose}`),
        okText: t('ai.settings.remove'),
        onOk: async () => {
            const answer = await api.ai.deleteModel(purpose);
            if (answer?.status === 200) onChange();
        },
    });
    return (
        <section className={c.card}>
            <h4>{t(`ai.settings.purpose.${purpose}`)}</h4>
            {model ? (
                <>
                    <strong className={c.wrap}>{model.model}</strong>
                    <p className={`${c.quiet} ${c.wrap}`}>{t(`ai.settings.provider.${model.provider}`)} · {model.base_url}</p>
                    <p>
                        <Tag color={model.enabled ? 'success' : 'default'}>{t(model.enabled ? 'ai.settings.on' : 'ai.settings.off')}</Tag>
                        <Tag color={model.share_data ? 'success' : 'warning'}>{t(model.share_data ? 'ai.settings.shares' : 'ai.settings.shares_not')}</Tag>
                    </p>
                </>
            ) : <p className={c.quiet}>{t(`ai.settings.without.${purpose}`)}</p>}
            <Space>
                <Button size='small' onClick={onEdit}>{t(model ? 'common.action.edit' : 'ai.settings.choose')}</Button>
                {model && <Button size='small' type='text' danger onClick={remove}>{t('ai.settings.remove')}</Button>}
            </Space>
        </section>
    );
};

export default ModelCard;
