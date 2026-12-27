/** Khung của mọi trang: thanh đầu trang có bốn khu việc, menu bên trái của khu đang mở, và chỗ cho nội dung. */

import {useEffect, useState} from 'react';
import {Spin} from 'antd';
import {useTranslation} from 'react-i18next';
import {Outlet, useLocation} from 'react-router-dom';
import {useAuthContext} from '../../auth/AuthContext';
import useNarrow from '../../customHook/ui/useNarrow';
import useStartGraph from '../../customHook/graph/useStartGraph';
import {getWorkbenchPageTitleKey} from '../../utils/navigation/workbenchNavigation';
import ShortcutHelp from '../ShortcutHelp';
import {areasFor} from './areas';
import SideMenu, {MenuDrawer} from './SideMenu';
import Topbar from './Topbar';

const Shell = () => {
    const {t} = useTranslation();
    const {pathname} = useLocation();
    const narrow = useNarrow();
    const ready = useStartGraph();
    const areas = areasFor(pathname, useAuthContext().context?.capabilities);
    const [open, setOpen] = useState(false);
    const title = t(getWorkbenchPageTitleKey(pathname));

    useEffect(() => setOpen(false), [pathname]);
    // Tên thẻ trình duyệt nói rõ đang ở trang nào, để mở nhiều thẻ vẫn tìm lại được.
    useEffect(() => {
        document.title = `${title} · Graph Platform`;
    }, [title]);

    const skip = event => {
        event.preventDefault();
        document.getElementById('workbench-main')?.focus();
    };
    return (
        <>
            <a className='workbench-skip-link' href='#workbench-main' onClick={skip}>{t('workbench.skip_to_workspace')}</a>
            {ready && <Topbar areas={areas} narrow={narrow} onMenu={() => setOpen(true)} />}
            <ShortcutHelp />
            <div className='main'>
                {ready && !narrow && <SideMenu areas={areas} />}
                {narrow && <MenuDrawer areas={areas} open={open} onClose={() => setOpen(false)} />}
                <main id='workbench-main' className='content' tabIndex={-1}>
                    <h1 className='workbench-page-title'>{title}</h1>
                    {ready ? <Outlet /> : <Spin />}
                </main>
            </div>
        </>
    );
};

export default Shell;
