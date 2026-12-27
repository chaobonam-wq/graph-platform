import {Button, Empty, Spin} from 'antd';
import {SearchOutlined} from '@ant-design/icons';
import {useCallback} from 'react';
import {useTranslation} from 'react-i18next';
import {Outlet, useLocation, useNavigate} from 'react-router-dom';
import * as api from '../../api';
import {useAuthContext} from '../../auth/AuthContext';
import useLoad from '../../customHook/request/useLoad';
import useTarget from '../../customHook/graph/useTarget';
import {getWorkbenchPageTitleKey} from '../../utils/navigation/workbenchNavigation';
import PageHeader from '../PageHeader';
import c from '../NeedGraph/index.module.scss';

const OnlyLooking = ({words}) => {
    const {t} = useTranslation();
    const {pathname} = useLocation();
    const {query} = useTarget();
    const navigate = useNavigate();
    return (
        <>
            <PageHeader title={t(getWorkbenchPageTitleKey(pathname))} />
            <Empty className={c.empty} description={<><strong>{t(`need_write.${words}`)}</strong><p>{t('need_write.note')}</p></>}>
                <Button type='primary' icon={<SearchOutlined />} onClick={() => navigate(`/explore${query}`)}>{t('graph.card.explore')}</Button>
            </Empty>
        </>
    );
};

/**
 * Bọc những trang dùng để nhập dữ liệu. Người chỉ được xem thì được báo ngay từ đầu, không phải chọn file xong mới biết là không nhập được.
 *
 * @param anyGraph trang của cả không gian, chỉ cần ghi được vào một đồ thị nào đó
 */
const NeedWrite = ({anyGraph = false}) => {
    const {space, graph} = useTarget();
    const {loading, hasCapability} = useAuthContext();
    const asked = !anyGraph && Boolean(space && graph);
    const {data, failed} = useLoad(useCallback(
        () => (asked ? api.manage.getGraph(space, graph, {suppressBusinessErrorToast: true}) : null), [asked, graph, space]));
    if (loading) return null;
    if (!hasCapability('data_import')) return <OnlyLooking words='nowhere' />;
    // Không hỏi được quyền thì cứ mở trang, vì máy chủ vẫn kiểm lại từng việc.
    if (!asked || failed || data?.access?.write) return <Outlet />;
    return data ? <OnlyLooking words='this_graph' /> : <Spin className='workbench-page-loading' />;
};

export default NeedWrite;
