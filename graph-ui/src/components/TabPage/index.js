/** Một trang có nhiều thẻ, mỗi thẻ có địa chỉ riêng và chỉ hiện với người có quyền xem nó. */

import {useCallback} from 'react';
import {Tabs} from 'antd';
import {useTranslation} from 'react-i18next';
import {Navigate, useNavigate, useParams} from 'react-router-dom';
import PageHeader from '../PageHeader';
import {useAuthContext} from '../../auth/AuthContext';
import c from './index.module.scss';

/**
 * @param path địa chỉ của trang, thẻ đang mở nằm ngay sau nó
 * @param screens các thẻ: {key, needs, children}, needs là quyền phải có
 */
const TabPage = ({path, title, screens}) => {
    const {t} = useTranslation();
    const {loading, hasCapability} = useAuthContext();
    const {tab} = useParams();
    const navigate = useNavigate();
    const open = useCallback(key => navigate(`${path}/${key}`), [navigate, path]);

    if (loading) return null;
    const allowed = screens.filter(screen => hasCapability(screen.needs));
    if (allowed.length === 0) return <Navigate to='/navigation' replace />;
    if (!allowed.some(screen => screen.key === tab)) return <Navigate to={`${path}/${allowed[0].key}`} replace />;

    return (
        <>
            <PageHeader title={title} />
            <div className={c.page}>
                <Tabs
                    destroyOnHidden
                    activeKey={tab}
                    onChange={open}
                    items={allowed.map(({key, children}) => ({key, children, label: t(`admin.tab.${key}`)}))}
                />
            </div>
        </>
    );
};

export default TabPage;
