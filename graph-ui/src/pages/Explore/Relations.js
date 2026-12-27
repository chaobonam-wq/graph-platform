/** Các quan hệ của một đỉnh, mỗi loại một thẻ. */

import {useState} from 'react';
import {Button} from 'antd';
import {ArrowLeftOutlined, ArrowRightOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {briefOf, isCode, nameOf, readable, titled, writeField} from '../../utils/graph/vertexText';
import c from './index.module.scss';

const SHOWN = 5;
/** Máy chủ cho xem tối đa ngần này cạnh của một loại. */
export const MOST = 1000;
/** Kể về đỉnh chỉ có mã bằng ngần này thông tin. */
const BRIEF = 3;

export const byId = vertices => new Map((vertices ?? []).map(one => [String(one.id), one]));

const leaves = (edge, self) => String(edge.source) === String(self.id);

/** Tên một đỉnh, bấm vào là chuyển sang xem nó. Chỉ có mã thì nói thêm nó là gì. */
export const Name = ({vertex, kinds, onPick}) => {
    const name = nameOf(vertex, kinds.get(vertex.label));
    return (
        <>
            {isCode(name) && <span className={c.quiet}>{titled(vertex.label)} </span>}
            <Button type='link' className={c.end} onClick={() => onPick(vertex)}>{name}</Button>
        </>
    );
};

/** Thông tin ghi trên quan hệ. Quan hệ không ghi gì mà đầu kia chỉ có mã thì kể vài thông tin của đầu kia. */
export const aboutEdge = (edge, other, kinds, without) => {
    const own = Object.entries(edge.properties ?? {}).filter(([key]) => key !== without).map(([key, value]) => `${readable(key)}: ${writeField(key, value)}`);
    if (own.length > 0 || !other) return own.join(' · ');
    return isCode(nameOf(other, kinds.get(other.label))) ? briefOf(other, kinds.get(other.label), BRIEF) : '';
};

const Line = ({edge, self, vertices, kinds, bothWays, onPick}) => {
    const {t} = useTranslation();
    const out = leaves(edge, self);
    const other = vertices.get(String(out ? edge.target : edge.source)) ?? {id: out ? edge.target : edge.source, label: ''};
    const about = aboutEdge(edge, other, kinds);
    const Arrow = out ? ArrowRightOutlined : ArrowLeftOutlined;
    return (
        <li>
            {bothWays && <Arrow className={c.way} aria-label={t(`explore.similar.${out ? 'outgoing' : 'incoming'}`)} title={t(`explore.similar.${out ? 'outgoing' : 'incoming'}`)} />}
            <span>
                <Name vertex={other} kinds={kinds} onPick={onPick} />
                {about && <span className={c.about}>{about}</span>}
            </span>
        </li>
    );
};

/**
 * @param self đỉnh đang xem
 * @param onAll lấy về mọi cạnh của loại này
 */
const Relations = ({self, label, count, complete, edges, vertices, kinds, onAll, onPick}) => {
    const {t, i18n: {language}} = useTranslation();
    const [all, setAll] = useState(null);
    const [busy, setBusy] = useState(false);
    const seen = all ?? {edges: edges.slice(0, SHOWN), vertices};
    const known = all?.edges ?? edges;
    const out = known.some(edge => leaves(edge, self));
    const bothWays = out && known.some(edge => !leaves(edge, self));
    const name = nameOf(self, kinds.get(self.label));
    // Đọc xuôi theo chiều của quan hệ: xem một người thì "Làm việc tại", xem một công ty thì "Người làm việc tại Sao Mai".
    const other = out ? undefined : vertices.get(String(known[0]?.source))?.label;
    const open = async () => {
        if (edges.length === count) {
            setAll({edges, vertices});
            return;
        }
        setBusy(true);
        const answer = await onAll().catch(() => null);
        setBusy(false);
        if (answer?.status === 200) setAll({edges: answer.data.graph_view.edges, vertices: byId(answer.data.graph_view.vertices)});
    };
    return (
        <section className={c.relation}>
            <h4>
                {other ? <>{titled(other)} <span className={c.quiet}>{readable(label)} {name}</span></> : titled(label)}
                <span className={c.count}>{count.toLocaleString(language)}{complete ? '' : '+'}</span>
            </h4>
            <ul>{seen.edges.map(edge => <Line key={String(edge.id)} edge={edge} self={self} vertices={seen.vertices} kinds={kinds} bothWays={bothWays} onPick={onPick} />)}</ul>
            {!all && count > SHOWN && (
                <Button type='link' size='small' loading={busy} onClick={open}>
                    {t(count > MOST ? 'explore.show_some' : 'explore.show_all', {count: count > MOST ? MOST.toLocaleString(language) : count})}
                </Button>
            )}
            {all && count > seen.edges.length && <p className={c.quiet}>{t('explore.truncated', {count: seen.edges.length.toLocaleString(language)})}</p>}
        </section>
    );
};

export default Relations;
