/** Chọn mô hình cho từng việc, sửa lời dặn, và mở cửa cho trợ lý AI bên ngoài. Chỉ quản trị hệ thống vào được. */

import {useState} from 'react';
import {Skeleton} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import PageHeader from '../../../components/PageHeader';
import useLoad from '../../../customHook/request/useLoad';
import Mcp from './Mcp';
import ModelCard from './ModelCard';
import ModelForm from './ModelForm';
import Prompts from './Prompts';
import c from '../index.module.scss';

const PURPOSES = ['CHAT', 'QUERY', 'EXTRACT', 'EMBEDDING'];

const Settings = () => {
    const {t} = useTranslation();
    const settings = useLoad(api.ai.getSettings);
    const {data, failed, reload} = settings;
    const [editing, setEditing] = useState(null);
    const model = purpose => data.models.find(one => one.purpose === purpose);

    return (
        <>
            <PageHeader title={t('ai.settings.title')} />
            <div className={c.page}>
                <LoadFailed load={settings} />
                {!data && !failed && <Skeleton active />}
                {data && (
                    <>
                        <section className={c.section}>
                            <h3>{t('ai.settings.models')}</h3>
                            <p className={c.note}>{t('ai.settings.models_note')}</p>
                            <div className={c.cards}>
                                {PURPOSES.map(purpose => <ModelCard key={purpose} purpose={purpose} model={model(purpose)} onEdit={() => setEditing(purpose)} onChange={reload} />)}
                            </div>
                        </section>
                        <section className={c.section}>
                            <h3>{t('ai.settings.mcp')}</h3>
                            <Mcp open={data.mcp} onChange={reload} />
                        </section>
                        <section className={c.section}>
                            <h3>{t('ai.settings.prompts')}</h3>
                            <p className={c.note}>{t('ai.settings.prompts_note')}</p>
                            <Prompts prompts={data.prompts} onChange={reload} />
                        </section>
                    </>
                )}
            </div>
            {editing && (
                <ModelForm
                    purpose={editing}
                    model={model(editing)}
                    onClose={saved => {
                        setEditing(null);
                        if (saved) reload();
                    }}
                />
            )}
        </>
    );
};

export default Settings;
