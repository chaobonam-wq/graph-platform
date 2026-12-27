/** Hồ sơ của một đỉnh: thông tin, các quan hệ, dòng thời gian, bản đồ, và những đỉnh tương tự. */

import {useCallback, useEffect, useMemo, useRef} from 'react';
import {Button, Empty, Spin, Tabs, Tag} from 'antd';
import {CommentOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useSearchParams} from 'react-router-dom';
import * as api from '../../api';
import Face from '../../components/Face';
import GraphPicture from '../../components/GraphPicture';
import LoadFailed from '../../components/LoadFailed';
import useLoad from '../../customHook/request/useLoad';
import {addRecent} from '../../utils/navigation/recent';
import {timelineOf} from '../../utils/graph/timeline';
import {detailsOf, nameOf, readable, spokenAmount, titled, writeField} from '../../utils/graph/vertexText';
import useConversation from '../Ai/ask/useConversation';
import Relations, {byId, MOST} from './Relations';
import Similar from './Similar';
import Talk from './Talk';
import Timeline from './Timeline';
import c from './index.module.scss';

/** Nhiều hơn thì hình rối, không nhìn ra gì. */
const DRAWN = 60;
const SUGGESTED = 2;

/** Vài cạnh để vẽ. Lấy luân phiên từng loại, để loại nhiều cạnh không che mất loại ít cạnh. */
const mixed = groups => {
    const turns = Math.max(0, ...groups.map(({edges}) => edges.length));
    return Array.from({length: turns}, (_, at) => groups.map(({edges}) => edges[at]).filter(Boolean)).flat().slice(0, DRAWN);
};

const Facts = ({details}) => (
    <dl className={c.facts}>
        {details.map(([key, value]) => {
            const spoken = spokenAmount(key, value);
            return (
                <div key={key}>
                    <dt>{titled(key)}</dt>
                    <dd>{writeField(key, value)}{spoken && <span className={c.quiet}> ({spoken})</span>}</dd>
                </div>
            );
        })}
    </dl>
);

/**
 * @param vertex {id, label} của đỉnh đang chọn
 * @param labels các loại đỉnh và loại cạnh của đồ thị
 */
const VertexDetail = ({space, graph, vertex: {id, label}, labels, canAsk, onPick}) => {
    const {t} = useTranslation();
    // Thẻ đang mở nằm trên địa chỉ trang: mở một người tương tự rồi bấm quay lại thì danh sách vẫn còn đó.
    const [params, setParams] = useSearchParams();
    const load = useLoad(useCallback(() => api.explore.around(space, graph, {id, label}), [graph, id, label, space]));
    const kinds = useMemo(() => new Map((labels?.vertices ?? []).map(one => [one.name, one])), [labels]);
    const view = load.data?.graph_view;
    const vertices = useMemo(() => byId(view?.vertices), [view]);
    const self = vertices.get(String(id));
    const groups = useMemo(() => {
        const edges = Object.groupBy(view?.edges ?? [], edge => edge.label);
        return (load.data?.relations ?? []).map(one => ({...one, edges: edges[one.label] ?? []}));
    }, [load.data, view]);
    const picture = useMemo(() => {
        const edges = mixed(groups);
        const ends = new Set([String(id), ...edges.flatMap(edge => [String(edge.source), String(edge.target)])]);
        return {edges, vertices: (view?.vertices ?? []).filter(one => ends.has(String(one.id)))};
    }, [groups, id, view]);
    const events = useMemo(() => (self ? timelineOf(self, view.edges, vertices) : []), [self, vertices, view]);

    const about = useMemo(() => ({id, label}), [id, label]);
    const talk = useConversation(space, graph, about);
    const name = self && nameOf(self, kinds.get(self.label));
    // Bấm vào một tên ở cuối trang thì phải thấy đầu trang của người đó, chứ không rơi vào giữa.
    const top = useRef(null);
    const shown = self && String(self.id);
    useEffect(() => {
        if (top.current?.getBoundingClientRect().top < 0) top.current.scrollIntoView({block: 'center'});
    }, [shown]);
    // Tên lấy theo cách đặt tên của loại, nên đợi có các loại rồi mới ghi vào danh sách vừa xem.
    useEffect(() => {
        if (name && labels) addRecent({space, graph, id, label, name});
    }, [graph, id, label, labels, name, space]);

    if (load.failed) return <LoadFailed load={load} />;
    if (!self) return <Spin className={c.wait} />;
    const kind = readable(self.label);
    // "An làm ở Sao Mai" thì câu hay hỏi tiếp là "Còn ai khác làm ở Sao Mai?".
    const suggestions = groups.map(({edges}) => edges.find(edge => String(edge.source) === String(id))).filter(Boolean).slice(0, SUGGESTED).map(edge => {
        const other = vertices.get(String(edge.target));
        const words = {kind, relation: readable(edge.label), name: other ? nameOf(other, kinds.get(other.label)) : String(edge.target)};
        return t('explore.talk.others', words);
    });
    const relations = groups.length === 0
        ? <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('explore.alone')} />
        : (
            <div className={c.relations}>
                {groups.map(relation => (
                    <Relations
                        key={relation.label}
                        {...relation}
                        self={self}
                        vertices={vertices}
                        kinds={kinds}
                        onPick={onPick}
                        onAll={() => api.explore.around(space, graph, {id, label}, {edge_label: relation.label, size: MOST})}
                    />
                ))}
            </div>
        );
    const tabs = [
        {key: 'profile', label: t('explore.tab.profile'), children: <><Facts details={detailsOf(self, kinds.get(self.label))} />{relations}</>},
        {key: 'timeline', label: t('explore.tab.timeline'), children: <Timeline events={events} complete={groups.every(({edges, count}) => edges.length === count)} kinds={kinds} onPick={onPick} />},
        ...(groups.length > 0 ? [{key: 'map', label: t('explore.tab.map'), children: (
            <>
                <p className={c.quiet}>{t('explore.picture_note')}</p>
                <GraphPicture tall focus={String(id)} id={`${label} ${id}`} graph={picture} labels={labels} onPick={onPick} />
            </>
        )}] : []),
        {key: 'similar', label: t('explore.tab.similar', {kind: titled(self.label)}), children: <Similar space={space} graph={graph} vertex={about} name={name} labels={labels} onPick={onPick} />},
    ];
    const tab = tabs.some(({key}) => key === params.get('tab')) ? params.get('tab') : 'profile';
    return (
        <Spin spinning={load.loading}>
            <header className={c.head} ref={top}>
                <Face large name={name} kind={kind} color={kinds.get(self.label)?.style?.color} />
                <div>
                    <h3>{name}</h3>
                    <Tag>{kind}</Tag>
                </div>
                {canAsk && talk.turns.length === 0 && (
                    <Button className={c.askAi} type='primary' ghost icon={<CommentOutlined />} onClick={() => talk.ask(t('explore.question', {name}), 'BOTH')}>{t('explore.ask')}</Button>
                )}
            </header>
            {talk.turns.length > 0 && (
                <Talk talk={talk} name={name} labels={labels} suggestions={suggestions} wider={`/ask?${new URLSearchParams({space, graph})}`} />
            )}
            <Tabs key={String(id)} items={tabs} activeKey={tab}
                onChange={key => setParams(old => ({...Object.fromEntries(old), tab: key}), {replace: true})} />
        </Spin>
    );
};

export default VertexDetail;
