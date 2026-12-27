import {useState} from 'react';
import {Button, Drawer, Tooltip} from 'antd';
import {MenuFoldOutlined, MenuUnfoldOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link, useLocation} from 'react-router-dom';
import GraphContextSwitcher from '../GraphContextSwitcher';
import {areaOf, needsGraph, pageOf} from './areas';
import c from './side.module.scss';

const FOLDED = 'graph_menu_folded';

const Pages = ({pages, folded}) => {
    const {t} = useTranslation();
    const current = pageOf(useLocation().pathname);
    return (
        <ul className={c.pages}>
            {pages.map(({key, name, to, icon}) => {
                const link = (
                    <Link to={to} aria-current={key === current ? 'page' : undefined} aria-label={t(name)}>
                        {icon}
                        {!folded && <span><strong>{t(name)}</strong><small>{t(`shell.about.${key}`)}</small></span>}
                    </Link>
                );
                return <li key={key}>{folded ? <Tooltip title={t(name)} placement='right'>{link}</Tooltip> : link}</li>;
            })}
        </ul>
    );
};

/** Menu bên trái: đang làm việc trên đồ thị nào, và các trang của riêng khu đang mở. */
const SideMenu = ({areas}) => {
    const {t} = useTranslation();
    const {pathname} = useLocation();
    const [folded, setFolded] = useState(() => localStorage.getItem(FOLDED) === 'yes');
    // Trang không thuộc khu nào thì menu vẫn cần có đường đi tiếp.
    const area = areaOf(areas, pathname) ?? areas[0];
    const fold = () => {
        localStorage.setItem(FOLDED, folded ? 'no' : 'yes');
        setFolded(!folded);
    };
    const label = t(folded ? 'workbench.navigation_open' : 'workbench.navigation_close');
    return (
        <nav className={`${c.side} ${folded ? c.folded : ''}`} aria-label={t('workbench.navigation')}>
            {!folded && needsGraph(pathname) && <GraphContextSwitcher stacked />}
            <Pages pages={area.pages} folded={folded} />
            <Button className={c.fold} type='text' icon={folded ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />} aria-label={label} aria-expanded={!folded} onClick={fold}>
                {folded ? null : t('shell.fold')}
            </Button>
        </nav>
    );
};

/** Trên màn hình hẹp: mọi khu và mọi trang nằm trong một ngăn kéo. */
export const MenuDrawer = ({areas, open, onClose}) => {
    const {t} = useTranslation();
    return (
        <Drawer open={open} onClose={onClose} placement='left' size={300} title={t('workbench.navigation')}>
            <nav aria-label={t('workbench.navigation')} className={c.drawer}>
                {areas.map(area => (
                    <section key={area.key}>
                        <h2>{t(`shell.area.${area.key}`)}</h2>
                        <Pages pages={area.pages} />
                    </section>
                ))}
            </nav>
        </Drawer>
    );
};

export default SideMenu;
