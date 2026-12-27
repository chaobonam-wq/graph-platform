/** Trang chủ: tìm hoặc hỏi ngay, mở lại người vừa xem, và biết phải bắt đầu từ đâu. */

import {useCallback} from 'react';
import {Button, Card, Empty, Spin} from 'antd';
import {CloudUploadOutlined, DeploymentUnitOutlined, ExperimentOutlined, ReadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link, useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import {useAuthContext} from '../../../auth/AuthContext';
import {useGraphspaceAccess} from '../../../auth/graphspaceAccess';
import Choices from '../../../components/Choices';
import Face from '../../../components/Face';
import LoadFailed from '../../../components/LoadFailed';
import QuickFind from '../../../components/QuickFind';
import useLabels from '../../../customHook/graph/useLabels';
import useLoad from '../../../customHook/request/useLoad';
import useSuggestions from '../../../pages/Ai/ask/useSuggestions';
import {isAlgorithmsEnabled, isDataImportEnabled, isText2GqlEnabled} from '../../../utils/config/config';
import {formatRecordedCount} from '../../../utils/graph/graphStatistics';
import {readRecent} from '../../../utils/navigation/recent';
import {getUser} from '../../../utils/auth/user';
import {readable, titled} from '../../../utils/graph/vertexText';
import {readWorkbenchGraphContext, writeWorkbenchGraphContext} from '../../../utils/navigation/workbenchGraphContext';
import style from './index.module.scss';

const SHOWN = 6;

const Example = () => {
    const {t} = useTranslation();
    return (
        <svg className={style.example} viewBox='0 0 420 90' role='img' aria-label={t('home.what.example')}>
            <line x1='92' y1='34' x2='312' y2='34' />
            <path d='M312 28 L324 34 L312 40 Z' />
            <circle cx='72' cy='34' r='18' className={style.person} />
            <circle cx='346' cy='34' r='18' className={style.company} />
            <text x='202' y='26'>{t('home.what.relation')}</text>
            <text x='72' y='74'>{t('home.what.person')}</text>
            <text x='346' y='74'>{t('home.what.company')}</text>
        </svg>
    );
};

const GraphTile = ({graph, chosen, onOpen}) => {
    const {t} = useTranslation();
    const {vertex, edge} = graph.statistic ?? {};
    return (
        <Card size='small' className={style.graph} title={graph.nickname || graph.name} extra={chosen && <span className={style.current}>{t('home.graphs.current')}</span>}>
            <p>{vertex === undefined || vertex === null ? t('home.graphs.uncounted')
                : t('home.graphs.count', {vertices: formatRecordedCount(vertex), edges: formatRecordedCount(edge)})}</p>
            <Button type={chosen ? 'primary' : 'default'} onClick={() => onOpen('explore', graph)}>{t('home.graphs.open')}</Button>
            {isText2GqlEnabled() && <Button type='link' onClick={() => onOpen('ask', graph)}>{t('home.graphs.ask')}</Button>}
        </Card>
    );
};

/** Câu hỏi mẫu viết bằng chính dữ liệu của đồ thị. Bấm vào là hỏi luôn. */
const Questions = ({space, graph}) => {
    const {t} = useTranslation();
    const {data: labels} = useLabels(space, graph);
    const suggestions = useSuggestions(space, graph, labels);
    if (suggestions.length === 0) return null;
    return (
        <p className={style.questions}>
            <span>{t('home.try')}</span>
            {suggestions.map(question => (
                <Link key={question} to={`/ask?${new URLSearchParams({space, graph})}`} state={{question}}>{question}</Link>
            ))}
        </p>
    );
};

/** Những hồ sơ vừa mở, để quay lại không phải tìm lần nữa. */
const Recent = ({space, graph}) => {
    const {t} = useTranslation();
    const {data: labels} = useLabels(space, graph);
    const colors = new Map((labels?.vertices ?? []).map(one => [one.name, one.style?.color]));
    const seen = readRecent(space, graph);
    if (seen.length === 0) return null;
    return (
        <section>
            <h2 className={style.sectionTitle}>{t('home.recent')}</h2>
            <div className={style.recent}>
                {seen.map(({id, label, name}) => (
                    <Link key={`${label} ${id}`} to={`/explore?${new URLSearchParams({space, graph, id, type: label})}`}>
                        <Face name={name} kind={readable(label)} color={colors.get(label)} />
                        <span><strong>{name}</strong><small>{titled(label)}</small></span>
                    </Link>
                ))}
            </div>
        </section>
    );
};

const NavigationHome = () => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const {hasCapability} = useAuthContext();
    const {graphspace: space, graph} = readWorkbenchGraphContext();
    const {canManage} = useGraphspaceAccess(space);
    const load = useLoad(useCallback(() => (space ? api.manage.getGraphList(space, {page_size: -1}, {suppressBusinessErrorToast: true}) : null), [space]));
    const graphs = load.data?.records ?? [];
    const current = graphs.find(one => one.name === graph);
    const list = `/graphspace${space ? `/${encodeURIComponent(space)}` : ''}`;
    const name = getUser()?.user_nickname?.trim();

    const open = (page, {name: chosen}) => {
        writeWorkbenchGraphContext(localStorage, {graphspace: space, graph: chosen});
        navigate(`/${page}?${new URLSearchParams({space, graph: chosen})}`);
    };
    const actions = [
        ...(isDataImportEnabled() && hasCapability('data_import') ? [{key: 'add', icon: <CloudUploadOutlined />, to: '/task'}] : []),
        ...(isAlgorithmsEnabled() && current ? [{key: 'analyse', icon: <ExperimentOutlined />, to: `/algorithms/${encodeURIComponent(space)}/${encodeURIComponent(graph)}`}] : []),
        {key: 'graphs', icon: <DeploymentUnitOutlined />, to: list},
        {key: 'guide', icon: <ReadOutlined />, to: '/help/start'},
    ].map(action => ({...action, title: t(`home.actions.${action.key}.title`), about: t(`home.actions.${action.key}.about${action.key === 'graphs' && !canManage ? '_looking' : ''}`)}));

    return (
        <div className={style.navigation}>
            <section className={style.header}>
                <h2>{name ? t('home.hello', {name}) : t('home.title')}</h2>
                {current && (
                    <>
                        <QuickFind large />
                        {isText2GqlEnabled() && <Questions space={space} graph={graph} />}
                    </>
                )}
            </section>
            <Recent space={space} graph={graph} />
            <Choices label={t('home.actions.title')} items={actions} />
            <section>
                <h2 className={style.sectionTitle}>{t('home.graphs.title')}</h2>
                <LoadFailed load={load} />
                <Spin spinning={load.loading}>
                    <div className={style.graphs}>
                        {graphs.slice(0, SHOWN).map(one => <GraphTile key={one.name} graph={one} chosen={one.name === graph} onOpen={open} />)}
                    </div>
                    {!load.loading && !load.failed && graphs.length === 0 && (
                        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={canManage ? t('home.graphs.none') : <>{t('need_graph.none_to_see')}<p>{t('need_graph.none_to_see_note')}</p></>}>
                            {canManage && <Link to={`${list}?create=1`}>{t('home.graphs.create')}</Link>}
                        </Empty>
                    )}
                </Spin>
                {graphs.length > SHOWN && <Link className={style.all} to={list}>{t('home.graphs.all', {count: graphs.length})}</Link>}
            </section>
            <section className={style.what}>
                <div>
                    <h2 className={style.sectionTitle}>{t('home.what.title')}</h2>
                    <p>{t('home.what.vertex')}</p>
                    <p>{t('home.what.edge')}</p>
                    <p>{t('home.what.schema')}</p>
                </div>
                <Example />
            </section>
        </div>
    );
};

export default NavigationHome;
