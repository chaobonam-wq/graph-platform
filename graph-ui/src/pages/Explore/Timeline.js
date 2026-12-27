/** Những việc có ngày tháng của một đỉnh, việc mới nhất đứng trước. */

import {Alert, Empty} from 'antd';
import {useTranslation} from 'react-i18next';
import {writeDate} from '../../utils/format/moment';
import {briefOf, readable, titled} from '../../utils/graph/vertexText';
import {aboutEdge, Name} from './Relations';
import c from './index.module.scss';

const BRIEF = 3;

const Event = ({event: {at, key, edge, other}, kinds, onPick}) => {
    // Ngày nằm trên quan hệ thì kể quan hệ, nằm trên thứ ở đầu kia thì kể thứ đó.
    const onEdge = edge && key in (edge.properties ?? {});
    const about = other && (onEdge ? aboutEdge(edge, other, kinds, key) : briefOf(other, kinds.get(other.label), BRIEF));
    // Chỉ biết năm thì năm đã đứng ở đầu chặng rồi, không viết lại.
    const when = [edge && readable(key), typeof at !== 'number' && writeDate(at)].filter(Boolean).join(' ');
    return (
        <li>
            <strong>{edge ? titled(edge.label) : titled(key)}</strong>
            {other && <> <Name vertex={other} kinds={kinds} onPick={onPick} /></>}
            <span className={c.quiet}> · {when}</span>
            {about && <span className={c.about}>{about}</span>}
        </li>
    );
};

/**
 * @param events kết quả của {@link timelineOf}
 * @param complete đã có đủ mọi quan hệ chưa
 */
const Timeline = ({events, complete, kinds, onPick}) => {
    const {t} = useTranslation();
    if (events.length === 0) return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('explore.timeline.none')} />;
    return (
        <>
            {!complete && <Alert type='info' showIcon className={c.notice} title={t('explore.timeline.partly')} />}
            {Object.entries(Object.groupBy(events, event => event.year)).sort(([one], [two]) => two - one).map(([year, those]) => (
                <section key={year} className={c.year}>
                    <h4>{year}</h4>
                    <ol>{those.map(event => <Event key={`${event.edge?.id ?? ''} ${event.other?.id ?? ''} ${event.key}`} event={event} kinds={kinds} onPick={onPick} />)}</ol>
                </section>
            ))}
        </>
    );
};

export default Timeline;
