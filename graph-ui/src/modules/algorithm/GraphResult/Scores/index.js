/** Những con số đi kèm hình: điểm của từng đỉnh, độ dài của từng đường đi. */

import {useTranslation} from 'react-i18next';
import {readableId} from '../../algorithmsForm/runText';
import {readScores, SHOWN} from './scores';
import c from './index.module.scss';

const TEXT = 'analysis.algorithm.oltp';
const short = value => Number.isInteger(value) ? value : Number(value.toPrecision(6));

const Group = ({group: {title, value, rows = [], number, vertex}}) => {
    const {t} = useTranslation();
    return (
        <section>
            <h4>{t(`${TEXT}.score.${title}`, {number, vertex, count: rows.length})}</h4>
            {value !== undefined && <strong className={c.value}>{short(value)}</strong>}
            {rows.length > 0 && <ol>{rows.slice(0, SHOWN).map(row => (
                <li key={row.key}><span>{row.text}</span>{row.value !== undefined && <b>{short(row.value)}</b>}</li>
            ))}</ol>}
            {rows.length > SHOWN && <p>{t(`${TEXT}.rest`, {count: rows.length - SHOWN})}</p>}
        </section>
    );
};

const hasNumbers = ({value, rows = []}) => value !== undefined || rows.some(row => row.value !== undefined);

/**
 * @param nodes các đỉnh trên hình, để viết tên thay cho ID
 * @param night hình đang xem là hình 3D, nền tối
 */
const Scores = ({result, nodes = [], night}) => {
    const {t} = useTranslation();
    const names = new Map(nodes.map(({data, style}) => [String(data.raw.id), style?.labelText]));
    const groups = readScores(result || {}, id => names.get(String(id)) || readableId(id));
    if (groups.length === 0) return null;
    return (
        // Chỉ có danh sách đỉnh thì hình đã cho thấy rồi: gấp lại cho khỏi che hình.
        <details className={`${c.scores} ${night ? c.night : ''}`} open={groups.some(hasNumbers)}>
            <summary>
                {t(`${TEXT}.numbers`)}
                {result.limit_reached && <small>{t(`${TEXT}.limit_reached`)}</small>}
            </summary>
            {groups.map(group => <Group key={group.key} group={group} />)}
        </details>
    );
};

export default Scores;
