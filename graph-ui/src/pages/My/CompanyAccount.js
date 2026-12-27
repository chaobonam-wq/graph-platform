/** Nối tài khoản đang dùng với tài khoản công ty, để lần sau đăng nhập bằng cách nào cũng được. */

import {useCallback, useEffect} from 'react';
import {Button, Modal, message} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../api';
import useLoad from '../../customHook/request/useLoad';
import {showCompanyFailure, startCompanyLink, takeCompanyResult} from '../../utils/auth/companyLogin';
import {writeTime} from '../../utils/format/moment';
import style from './index.module.scss';

const CompanyAccount = () => {
    const {t} = useTranslation();
    const load = useCallback(() => api.auth.getCompanyLink(), []);
    const {data, reload} = useLoad(load);

    useEffect(() => {
        const result = takeCompanyResult();
        if (result === 'linked') message.success(t('admin.company.result.linked'));
        else if (result !== null) showCompanyFailure(result, t);
    }, [t]);

    const unlink = () => Modal.confirm({
        title: t('admin.company.unlink_title'),
        content: t('admin.company.unlink_note'),
        okText: t('admin.company.unlink'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.auth.deleteCompanyLink();
            if (answer?.status === 200) reload();
        },
    });

    if (!data?.available) return null;
    return (
        <section className={style.tokens} aria-labelledby='company-title'>
            <header>
                <h3 id='company-title'>{t('admin.company.title')}</h3>
                {data.linked_at
                    ? <Button danger onClick={unlink}>{t('admin.company.unlink')}</Button>
                    : <Button onClick={startCompanyLink}>{t('admin.company.link')}</Button>}
            </header>
            <p>{data.linked_at ? t('admin.company.linked_at', {time: writeTime(data.linked_at)}) : t('admin.company.not_linked')}</p>
        </section>
    );
};

export default CompanyAccount;
