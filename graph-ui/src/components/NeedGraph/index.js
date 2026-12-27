import {Button, Empty, Spin} from 'antd';
import {useCallback} from 'react';
import {useTranslation} from 'react-i18next';
import {Outlet, useLocation, useNavigate, useParams} from 'react-router-dom';
import * as api from '../../api';
import {useGraphspaceAccess} from '../../auth/graphspaceAccess';
import useLoad from '../../customHook/request/useLoad';
import useTarget from '../../customHook/graph/useTarget';
import {getWorkbenchPageTitleKey} from '../../utils/navigation/workbenchNavigation';
import LoadFailed from '../LoadFailed';
import PageHeader from '../PageHeader';
import c from './index.module.scss';

const NoGraph = ({space, onPick}) => {
    const {t} = useTranslation();
    const {pathname} = useLocation();
    const navigate = useNavigate();
    const {canManage} = useGraphspaceAccess(space);
    const load = useLoad(useCallback(() => (space ? api.manage.getGraphList(space, {page_size: -1}, {suppressBusinessErrorToast: true}) : null), [space]));
    const graphs = load.data?.records ?? [];
    const words = graphs.length > 0 ? 'choose' : canManage ? 'none' : 'none_to_see';
    return (
        <>
            <PageHeader title={t(getWorkbenchPageTitleKey(pathname))} />
            <LoadFailed load={load} />
            {load.loading && <Spin />}
            {!load.loading && !load.failed && (
                <Empty className={c.empty} description={<><strong>{t(`need_graph.${words}`)}</strong><p>{t(`need_graph.${words}_note`)}</p></>}>
                    {graphs.map(({name, nickname}) => <Button key={name} className={c.graph} onClick={() => onPick(space, name)}>{nickname || name}</Button>)}
                    {words === 'none' && <Button type='primary' onClick={() => navigate(`/graphspace/${encodeURIComponent(space)}?create=1`)}>{t('home.graphs.create')}</Button>}
                </Empty>
            )}
        </>
    );
};

/** Bọc những trang chỉ có nghĩa khi đã có đồ thị. Chưa có thì mời tạo hoặc mời chọn, thay vì mở ra một trang toàn nút không bấm được. */
const NeedGraph = () => {
    const inPath = useParams();
    const {space, graph, choose} = useTarget();
    return graph || inPath.graph || inPath.taskId ? <Outlet /> : <NoGraph space={space} onPick={choose} />;
};

export default NeedGraph;
