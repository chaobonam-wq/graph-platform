import {Avatar, Button, Dropdown} from 'antd';
import {MenuOutlined, QuestionCircleOutlined, SearchOutlined, UserOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link, useLocation} from 'react-router-dom';
import {useAuthContext} from '../../auth/AuthContext';
import {GROUPS} from '../../pages/Help/guide';
import Brand from '../Brand';
import GraphContextSwitcher from '../GraphContextSwitcher';
import LanguageToggle from '../LanguageToggle';
import QuickFind from '../QuickFind';
import {areaOf, needsGraph, pageOf} from './areas';
import useSession from './useSession';
import c from './topbar.module.scss';

/** Trang đã có ô tìm lớn của riêng nó thì không cần thêm một ô nữa ở đầu trang. */
const HAS_ITS_OWN_BOX = ['navigation', 'explore'];

/** Người Việt gọi nhau bằng tên, tức chữ cuối: "Nguyễn Thị Lan" viết tắt là NL. */
const initialsOf = name => {
    const words = name.split(/\s+/).filter(Boolean);
    return [words[0], words.length > 1 ? words.at(-1) : ''].map(word => Array.from(word ?? '')[0] ?? '').join('').toUpperCase();
};

const Tabs = ({areas, current}) => {
    const {t} = useTranslation();
    return (
        <nav className={c.tabs} aria-label={t('shell.areas')}>
            {areas.map(area => (
                <Link key={area.key} to={area.pages[0].to} aria-current={area === current ? 'true' : undefined}>
                    {area.icon}
                    <span>{t(`shell.area.${area.key}`)}</span>
                </Link>
            ))}
        </nav>
    );
};

/** Bộ nhiều trang chỉ có một dòng trong danh sách, mở ra rồi mới thấy từng trang. */
const [ABOUT, ...SERIES] = GROUPS;

/** @param narrow màn hình hẹp: các khu việc nằm trong ngăn kéo mở bằng nút ba gạch, `onMenu` mở ngăn đó */
const Topbar = ({areas, narrow, onMenu}) => {
    const {t} = useTranslation();
    const {pathname} = useLocation();
    const {context} = useAuthContext();
    const {person, logout} = useSession();
    const name = person?.user_nickname?.trim() || person?.user_name?.trim() || (context?.role === 'SUPERADMIN' ? t('Topbar.super_admin') : '');

    const help = {
        items: [
            ...ABOUT.documents.map(({key, to}) => ({key, label: <Link to={to}>{t(`help.${key}`)}</Link>})),
            {type: 'divider'},
            ...SERIES.map(({key, documents: [first]}) => ({key, label: <Link to={first.to}>{t(`help.${key}`)}</Link>})),
            {type: 'divider'},
            {key: 'api', label: <a href='/api/docs' target='_blank' rel='noreferrer'>{t('help.api')}</a>},
            {key: 'shortcuts', label: t('workbench.shortcuts.title')},
        ],
        onClick: ({key}) => key === 'shortcuts' && window.dispatchEvent(new CustomEvent('hubble:shortcut-help')),
    };
    const account = {
        items: [
            {key: 'profile', label: <Link to='/profile'>{t('workbench.page.profile')}</Link>},
            {key: 'logout', label: t('Topbar.exit.name')},
        ],
        onClick: ({key}) => key === 'logout' && logout(),
    };

    return (
        <header className={`${c.top} workbench-topbar`}>
            {narrow && <Button type='text' icon={<MenuOutlined />} aria-label={t('workbench.navigation_open')} onClick={onMenu} />}
            <Link className={c.home} to='/navigation' aria-label={t('workbench.back_home')}><Brand /></Link>
            {!narrow && <Tabs areas={areas} current={areaOf(areas, pathname)} />}
            <div className={c.middle}>
                {narrow && needsGraph(pathname) && <GraphContextSwitcher />}
                {!narrow && !HAS_ITS_OWN_BOX.includes(pageOf(pathname)) && <QuickFind />}
            </div>
            {narrow && <Link className={c.find} to='/explore' aria-label={t('explore.title')}><SearchOutlined /></Link>}
            <LanguageToggle className={c.language} />
            <Dropdown menu={help} trigger={['click']}>
                <Button type='text' icon={<QuestionCircleOutlined />} aria-label={t('help.title')} aria-haspopup='menu' title={t('help.title')} />
            </Dropdown>
            {person && (
                <Dropdown menu={account} trigger={['click']}>
                    <button type='button' className={c.account} aria-label={t('Topbar.user_menu', {name})} aria-haspopup='menu' title={name}>
                        <Avatar size={32} gap={0} icon={name ? undefined : <UserOutlined />}>{initialsOf(name)}</Avatar>
                    </button>
                </Dropdown>
            )}
        </header>
    );
};

export default Topbar;
