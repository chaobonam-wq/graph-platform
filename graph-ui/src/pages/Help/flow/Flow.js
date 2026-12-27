/** Bản mô phỏng bấm từng bước: dữ liệu đi từ đâu, thành những dòng nào, rồi được đọc ra ra sao. */

import {useCallback, useMemo, useState} from 'react';
import {Button, Segmented, Spin, Switch} from 'antd';
import {ArrowLeftOutlined, ArrowRightOutlined, ReloadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import {HOME} from '../guide';
import {partsOf, replay} from './replay';
import c from './index.module.scss';

const read = async file => {
    const answer = await fetch(HOME + file);
    return answer.ok ? {status: 200, data: await answer.json()} : {status: answer.status};
};

/** Một dòng của kho khóa–giá trị. `codes` có thì viết con số thật được ghi xuống thay cho tên. */
const Pair = ({row: {key, content}, codes}) => {
    const {t} = useTranslation();
    const named = name => codes?.[name] ?? name;
    return (
        <>
            <td className={c.key}>{key.map((piece, at) => <span key={`${at + 1}.${piece}`}>{at === 1 ? named(piece) : piece}</span>)}</td>
            <td>{!content && <small>{t('help.replay.no_content')}</small>}{Object.entries(content ?? {}).map(([name, value]) => <span key={name} className={c.value}>{named(name)} = {value}</span>)}</td>
        </>
    );
};

const Sheet = ({table: {title, columns}, rows, codes}) => {
    const {t} = useTranslation();
    return (
        <div className={c.sheet}>
            <h4>{title}</h4>
            {rows.length === 0 ? <p>{t('help.replay.empty')}</p> : (
                <table>
                    <thead><tr>{columns.map(name => <th key={name}>{name}</th>)}</tr></thead>
                    <tbody>
                        {rows.map(({id, row, mark}) => (
                            <tr key={id} className={c[mark]}>
                                {Array.isArray(row) ? row.map((value, at) => <td key={columns[at]} className={String(value).length < 12 ? c.short : undefined}>{value}</td>) : <Pair row={row} codes={codes} />}
                            </tr>
                        ))}
                    </tbody>
                </table>
            )}
        </div>
    );
};

/** Chỗ không liên quan tới bước này thì khép lại, để mắt chỉ nhìn vào nơi đang có việc. */
const Place = ({place: {name, note}, open, children}) => (open
    ? <div className={c.place}><h3>{name}</h3><p>{note}</p>{children}</div>
    : <details className={c.closed}><summary>{name}</summary><p>{note}</p>{children}</details>);

const Player = ({script}) => {
    const {t} = useTranslation();
    const [at, setAt] = useState(0);
    const [numbers, setNumbers] = useState(false);
    const scene = useMemo(() => replay(script, at), [script, at]);
    const parts = useMemo(() => partsOf(script.steps), [script]);
    const {title, text, table, look} = script.steps[at - 1] ?? script.start;
    const part = parts.findLast(each => each.at <= at)?.at ?? null;
    return (
        <section className={c.flow} aria-label={script.name}>
            <div className={c.parts}>
                <Segmented value={part} onChange={setAt} options={parts.map(each => ({value: each.at, label: each.part}))} />
            </div>
            <div className={c.controls}>
                <Button type='primary' icon={<ArrowRightOutlined />} iconPlacement='end' disabled={at === script.steps.length} onClick={() => setAt(at + 1)}>{t('help.replay.forward')}</Button>
                <Button icon={<ArrowLeftOutlined />} disabled={at === 0} onClick={() => setAt(at - 1)}>{t('help.replay.back')}</Button>
                <Button type='text' icon={<ReloadOutlined />} disabled={at === 0} onClick={() => setAt(0)}>{t('help.replay.restart')}</Button>
                <span>{t('help.replay.place', {at, all: script.steps.length})}</span>
                <label><Switch size='small' checked={numbers} onChange={setNumbers} /> {t('help.replay.numbers')}</label>
            </div>
            <div className={c.says} aria-live='polite'>
                <strong>{title}</strong>
                {text.map(line => <p key={line}>{line}</p>)}
                {table && <Sheet table={table} rows={table.rows.map(row => ({id: row.join(' '), row}))} />}
            </div>
            <p className={c.legend}><i className={c.new} /> {t('help.replay.new')} <i className={c.read} /> {t('help.replay.read')}</p>
            <div className={c.places}>
                {script.places.toSorted((a, b) => look.includes(b.key) - look.includes(a.key)).map(place => (
                    <Place key={place.key} place={place} open={look.includes(place.key)}>
                        {place.tables.map(key => <Sheet key={key} table={script.tables[key]} rows={scene[key]} codes={numbers ? script.codes : undefined} />)}
                    </Place>
                ))}
            </div>
        </section>
    );
};

const Flow = ({file}) => {
    const load = useCallback(() => read(file), [file]);
    const answer = useLoad(load);
    return (
        <>
            <LoadFailed load={answer} />
            {answer.loading && <Spin />}
            {answer.data && <Player script={answer.data} />}
        </>
    );
};

export default Flow;
