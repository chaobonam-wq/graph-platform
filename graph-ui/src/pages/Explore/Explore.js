/** Tìm một người, một công ty, một vật… rồi đi theo các quan hệ của nó. Không cần biết ngôn ngữ truy vấn. */

import {useMemo} from 'react';
import {Alert, Button, Empty, Input, Radio, Spin} from 'antd';
import {ArrowLeftOutlined, SearchOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link, useSearchParams} from 'react-router-dom';
import LoadFailed from '../../components/LoadFailed';
import PageHeader from '../../components/PageHeader';
import useLabels from '../../customHook/graph/useLabels';
import useNarrow from '../../customHook/ui/useNarrow';
import useSearch from '../../customHook/graph/useSearch';
import useTarget from '../../customHook/graph/useTarget';
import {briefOf, nameOf, readable, titled} from '../../utils/graph/vertexText';
import useStatus from '../Ai/useStatus';
import VertexDetail from './VertexDetail';
import c from './index.module.scss';

const BRIEF = 3;

const Row = ({vertex, kind, chosen, onPick}) => (
    <li>
        <button type='button' className={chosen ? c.chosen : undefined} aria-pressed={chosen} onClick={() => onPick(vertex)}>
            <span className={c.dot} style={{background: kind?.style?.color}} />
            <span className={c.name}>{nameOf(vertex, kind)}</span>
            <span className={c.kind}>{readable(vertex.label)}</span>
            <span className={c.brief}>{briefOf(vertex, kind, BRIEF)}</span>
        </button>
    </li>
);

const Explore = () => {
    const {t} = useTranslation();
    const {space, graph} = useTarget();
    const [params, setParams] = useSearchParams();
    const {data: labels} = useLabels(space, graph);
    const {data: status} = useStatus(space, graph);
    const kinds = useMemo(() => new Map((labels?.vertices ?? []).map(one => [one.name, one])), [labels]);
    const text = params.get('text') ?? '';
    const label = params.get('label') ?? '';
    const id = params.get('id');
    const type = params.get('type') ?? undefined;
    const picked = useMemo(() => (id === null ? null : {id, label: type}), [id, type]);
    const search = useSearch(space, graph, text, label);
    const {vertices, next, complete, loading} = search;
    const narrow = useNarrow();

    // Mọi lựa chọn nằm trên địa chỉ trang, nên bấm quay lại là về đúng đỉnh vừa xem, và gửi được đường dẫn cho người khác.
    const change = (next, replace) => setParams(old => {
        const all = {space, graph, ...Object.fromEntries(old), ...next};
        return Object.fromEntries(Object.entries(all).filter(([, value]) => value));
    }, {replace});
    const pick = vertex => change({id: String(vertex.id), type: vertex.label, tab: ''}, false);

    // Tìm không ra ai thì thôi hiện người vừa xem, nếu không dễ tưởng đó là kết quả.
    const lost = Boolean(text) && !search.failed && vertices.length === 0;
    const nothing = !loading && !search.failed && vertices.length === 0;
    // Màn hình hẹp không đủ chỗ cho cả hai: mở hồ sơ thì hồ sơ thay chỗ danh sách.
    const alone = narrow && picked && !lost;
    return (
        <>
            <PageHeader title={t('explore.title')} />
            <div className={c.page}>
                <Input
                    size='large'
                    allowClear
                    autoFocus={!narrow}
                    prefix={<SearchOutlined />}
                    placeholder={t('explore.placeholder')}
                    aria-label={t('explore.placeholder')}
                    value={text}
                    onChange={event => change({text: event.target.value, ...(narrow && {id: '', type: '', tab: ''})}, true)}
                />
                {alone && <Button type='link' className={c.back} icon={<ArrowLeftOutlined />} onClick={() => change({id: '', type: '', tab: ''}, false)}>{t('explore.back')}</Button>}
                {kinds.size > 1 && !alone && (
                    <Radio.Group className={c.kinds} aria-label={t('explore.kinds')} optionType='button' value={label}
                        onChange={event => change({label: event.target.value}, true)}
                        options={[{value: '', label: t('explore.every_kind')}, ...[...kinds.keys()].map(value => ({value, label: titled(value)}))]}
                    />
                )}
                <LoadFailed load={search} />
                {!complete && <Alert type='info' showIcon className={c.notice} title={t('explore.incomplete')} />}
                <div className={`${c.columns} ${picked ? c.opened : ''}`}>
                    {!alone && <section className={c.results} aria-label={t('explore.results')}>
                        <Spin spinning={loading}>
                            <ul>
                                {vertices.map(vertex => (
                                    <Row key={String(vertex.id)} vertex={vertex} kind={kinds.get(vertex.label)} chosen={String(vertex.id) === id} onPick={pick} />
                                ))}
                            </ul>
                            {nothing && (
                                <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t(text || label ? 'explore.nothing' : 'explore.empty_graph', {text})}>
                                    {!text && !label && <Link to='/task/quick'>{t('explore.add_data')}</Link>}
                                </Empty>
                            )}
                        </Spin>
                        {next && <Button block onClick={search.more} loading={loading}>{t('explore.more')}</Button>}
                    </section>}
                    <section className={c.detail} aria-label={t('explore.detail')}>
                        {picked && !lost
                            ? <VertexDetail space={space} graph={graph} vertex={picked} labels={labels} canAsk={Boolean(status?.chat?.available)} onPick={pick} />
                            : !nothing && <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('explore.pick')} />}
                    </section>
                </div>
            </div>
        </>
    );
};

export default Explore;
