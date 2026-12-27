/** Những mục giống mục đang xem. Người dùng chọn giống về mặt nào, và mỗi kết quả đều nói rõ vì sao. */

import {useCallback, useState} from 'react';
import {Alert, Button, Checkbox, Empty, Progress, Spin, Tooltip} from 'antd';
import {QuestionCircleOutlined} from '@ant-design/icons';
import {format} from 'date-fns';
import {useTranslation} from 'react-i18next';
import * as api from '../../api';
import LoadFailed from '../../components/LoadFailed';
import useLoad from '../../customHook/request/useLoad';
import useRepeat from '../../customHook/request/useRepeat';
import useSend from '../../customHook/request/useSend';
import {readable, writeField} from '../../utils/graph/vertexText';
import c from './index.module.scss';

const ASPECTS = ['RELATIONS', 'ACTIVITY', 'TRAITS'];
const USUAL = ['RELATIONS', 'ACTIVITY'];
const TEXT = 'explore.similar';
/** Đủ để thấy ngay, muốn xem nữa thì bấm. */
const SHOWN = 5;
/** Số trung bình lớn hơn thế này thì phần lẻ không để làm gì. */
const WHOLE = 100;

const percent = score => Math.round(score * 100);
const tidy = value => (Math.abs(value) >= WHOLE ? Math.round(value) : value);

/** Hai bên có bao nhiêu quan hệ mỗi loại, và số ghi trên đó trung bình là bao nhiêu. */
const Deeds = ({alike, mine, other, both}) => {
    const {t, i18n: {language}} = useTranslation();
    const cell = (count, amounts, key) => (
        <>
            <strong>{count.toLocaleString(language)}</strong>
            {amounts.map(one => (
                <span key={one.property} className={c.quiet}> · {t(`${TEXT}.mean`, {property: readable(one.property), value: writeField(one.property, tidy(one[key]))})}</span>
            ))}
        </>
    );
    return (
        <table className={c.deeds}>
            <thead><tr><th>{t(`${TEXT}.alike`)}</th><th>{mine}</th><th>{other}</th></tr></thead>
            <tbody>
                {alike.map(({way: {relation, outgoing}, count, other: theirs, amounts}) => (
                    <tr key={`${relation} ${outgoing}`}>
                        <td>{readable(relation)}{both(relation) && ` (${t(`${TEXT}.${outgoing ? 'outgoing' : 'incoming'}`)})`}</td>
                        <td>{cell(count, amounts, 'mean')}</td>
                        <td>{cell(theirs, amounts, 'other')}</td>
                    </tr>
                ))}
            </tbody>
        </table>
    );
};

const Found = ({one: {vertex, score, scores, direct, shared, shared_count: count, alike}, name, both, onPick}) => {
    const {t, i18n: {language}} = useTranslation();
    const called = vertex.name || String(vertex.id);
    const names = shared.map(other => other.name || String(other.id)).join(', ');
    const rest = count - shared.length;
    return (
        <li>
            <div className={c.match}>
                <Button type='link' className={c.end} onClick={() => onPick(vertex)}>{called}</Button>
                <Progress percent={percent(score)} size='small' className={c.score} />
                <span className={c.quiet}>
                    {ASPECTS.filter(aspect => scores[aspect] !== undefined).map(aspect => `${t(`${TEXT}.aspect.${aspect}`)} ${percent(scores[aspect])}%`).join(' · ')}
                </span>
            </div>
            {direct.length > 0 && <p>{t(`${TEXT}.direct`)}: {[...new Set(direct.map(({relation}) => readable(relation)))].join(', ')}</p>}
            {count > 0 && <p>{t(`${TEXT}.shared`)}: {names}{rest > 0 && ` ${t(`${TEXT}.others`, {count: rest.toLocaleString(language)})}`}</p>}
            {alike.length > 0 && <Deeds alike={alike} mine={name} other={called} both={both} />}
        </li>
    );
};

/** @param name tên của mục đang xem */
const Similar = ({space, graph, vertex: {id, label}, name, labels, onPick}) => {
    const {t} = useTranslation();
    const [by, setBy] = useState(USUAL);
    const [every, setEvery] = useState(false);
    const load = useLoad(useCallback(() => api.explore.similar(space, graph, {vertex: id, by: by.join(',')}), [by, graph, id, space]));
    const {busy, problem, send} = useSend();
    const {preparing, failure, computed_at: computed, known, similar} = load.data ?? {};
    useRepeat(Boolean(preparing), load.reload);

    const kind = readable(label);
    const loops = new Set((labels?.edges ?? []).filter(edge => edge.source_label === edge.target_label).map(edge => edge.name));
    // Chiều của quan hệ chỉ đáng nói khi hai đầu cùng loại: "chuyển tiền cho" thì ai chuyển cho ai, còn "có nơi ở" thì ai cũng hiểu.
    const both = relation => loops.has(relation);
    const prepare = text => (
        <Button loading={busy !== ''} onClick={() => send('prepare', () => api.analysis.runOlap(space, graph, 'fastrp', {}), load.reload)}>{text}</Button>
    );
    const progress = () => <div className={c.preparing}><Progress percent={preparing.progress} status='active' /><p>{t(`${TEXT}.preparing`)}</p></div>;
    const usable = Boolean(computed) && known;
    const results = () => {
        // Đang tính lại thì kết quả cũ vẫn xem được.
        if (preparing && !usable) return progress();
        if (!computed) return <div className={c.preparing}><p>{t(`${TEXT}.first`)}</p>{prepare(t(`${TEXT}.prepare`))}</div>;
        if (!known) return <Alert type='info' showIcon title={t(`${TEXT}.unknown`, {name})} action={prepare(t(`${TEXT}.again`))} />;
        if (similar.length === 0) return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t(`${TEXT}.none`, {kind})} />;
        return (
            <>
                <ol>{similar.slice(0, every ? undefined : SHOWN).map(one => <Found key={String(one.vertex.id)} one={one} name={name} both={both} onPick={onPick} />)}</ol>
                {!every && similar.length > SHOWN && <Button type='link' onClick={() => setEvery(true)}>{t('explore.show_all', {count: similar.length})}</Button>}
            </>
        );
    };
    return (
        <section className={c.similar} aria-label={t(`${TEXT}.title`, {name})}>
            {usable && (
                <div className={c.aspects} role='group' aria-label={t(`${TEXT}.by`)}>
                    <span>{t(`${TEXT}.by`)}</span>
                    {ASPECTS.map(aspect => (
                        <Checkbox key={aspect} checked={by.includes(aspect)} disabled={by.length === 1 && by[0] === aspect}
                            onChange={({target}) => setBy(ASPECTS.filter(one => (one === aspect ? target.checked : by.includes(one))))}>
                            {t(`${TEXT}.aspect.${aspect}`)} <Tooltip title={t(`${TEXT}.about.${aspect}`)}><QuestionCircleOutlined /></Tooltip>
                        </Checkbox>
                    ))}
                </div>
            )}
            <LoadFailed load={load} />
            {(problem || failure) && <Alert type='error' showIcon title={problem || t(`${TEXT}.failed`, {reason: failure})} />}
            {load.data && !load.failed && <Spin spinning={load.loading && !preparing}>{results()}</Spin>}
            {!load.data && load.loading && <Spin className={c.wait} />}
            {usable && preparing && progress()}
            {usable && !preparing && (
                <footer className={c.quiet}>{t(`${TEXT}.computed`, {time: format(new Date(computed), 'HH:mm dd/MM/yyyy')})} {prepare(t(`${TEXT}.again`))}</footer>
            )}
        </section>
    );
};

export default Similar;
