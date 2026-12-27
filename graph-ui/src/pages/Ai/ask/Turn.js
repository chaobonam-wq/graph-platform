import {memo, useState} from 'react';
import {Alert, Button, Spin} from 'antd';
import {useTranslation} from 'react-i18next';
import {took} from '../../../utils/format/units';
import cite from './cite';
import Sources from './Sources';
import c from '../index.module.scss';

/** Một lượt hỏi đáp. Câu trả lời luôn hiện thành chữ thường: mô hình có viết HTML hay đường dẫn thì cũng không thành thứ bấm được. */
const Turn = memo(({turn, labels}) => {
    const {t, i18n: {language}} = useTranslation();
    const [open, setOpen] = useState([]);
    const show = number => {
        setOpen(old => [...new Set([...old, String(number)])]);
        document.getElementById(`source-${turn.id}-${number}`)?.scrollIntoView({behavior: 'smooth', block: 'nearest'});
    };
    return (
        <article className={c.turn}>
            <h3 className={c.question}>{turn.question}</h3>
            {turn.answer && (
                <div className={c.answer} aria-live='polite'>
                    {cite(turn.answer, turn.sources).map(({at, number, text}) => (number
                        ? <Button key={at} type='link' size='small' className={c.cite} aria-label={t('ai.ask.open_source', {number})} onClick={() => show(number)}>[{number}]</Button>
                        : <span key={at}>{text}</span>))}
                </div>
            )}
            {turn.step && <p className={c.quiet}><Spin size='small' /> {t(`ai.ask.step.${turn.step}`)}</p>}
            {turn.error && <Alert type='error' showIcon title={turn.error} />}
            {turn.stopped && <p className={c.quiet}>{t('ai.ask.stopped')}</p>}
            {turn.notes.map(note => <p key={note} className={c.quiet}>{note}</p>)}
            <Sources turn={turn} labels={labels} open={open} onOpen={setOpen} />
            {turn.duration !== undefined && <p className={c.quiet}>{t('ai.ask.took', {time: took(turn.duration, t, language)})}</p>}
        </article>
    );
});

export default Turn;
