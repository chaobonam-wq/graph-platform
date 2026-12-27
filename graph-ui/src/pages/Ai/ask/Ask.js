/** Hỏi đáp về một đồ thị và các tài liệu của nó. */

import {useEffect, useEffectEvent, useRef, useState} from 'react';
import {Button, Input, Select} from 'antd';
import {CommentOutlined, SendOutlined, StopOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useLocation, useNavigate, useSearchParams} from 'react-router-dom';
import PageHeader from '../../../components/PageHeader';
import useLabels from '../../../customHook/graph/useLabels';
import useTarget from '../../../customHook/graph/useTarget';
import Notice from '../Notice';
import useStatus from '../useStatus';
import Turn from './Turn';
import useConversation from './useConversation';
import useSuggestions from './useSuggestions';
import c from '../index.module.scss';

const MODES = ['BOTH', 'GRAPH', 'DOCUMENTS', 'NONE'];

const Start = ({suggestions, ready, onAsk}) => {
    const {t} = useTranslation();
    return (
        <div className={c.start}>
            <CommentOutlined />
            <h3>{t('ai.ask.start')}</h3>
            <p>{t('ai.ask.hint')}</p>
            {suggestions.length > 0 && (
                <div className={c.suggestions} aria-label={t('ai.ask.suggest.title')} role='group'>
                    {suggestions.map(one => <Button key={one} shape='round' disabled={!ready} onClick={() => onAsk(one)}>{one}</Button>)}
                </div>
            )}
        </div>
    );
};

const Conversation = ({target}) => {
    const {t} = useTranslation();
    const {data: status} = useStatus(target.space, target.graph);
    const {data: labels} = useLabels(target.space, target.graph);
    const {turns, busy, ask, stop, clear} = useConversation(target.space, target.graph);
    const [mode, setMode] = useState('BOTH');
    // Trang khác có thể soạn sẵn câu hỏi. Người dùng vẫn phải tự bấm gửi, vì mỗi câu đều tốn thời gian hoặc tiền.
    const [text, setText] = useState(useSearchParams()[0].get('question') ?? '');
    const suggestions = useSuggestions(target.space, target.graph, labels);
    const end = useRef(null);
    const ready = Boolean(status?.chat.available) && !busy;

    useEffect(() => {
        if (turns.length > 0) end.current?.scrollIntoView?.({behavior: 'smooth', block: 'end'});
    }, [turns.length]);

    const send = question => {
        if (!ready || !question.trim()) return;
        ask(question.trim(), mode);
        setText('');
    };
    // Câu hỏi bấm gửi từ ô tìm ở trang khác: hỏi luôn, rồi bỏ khỏi lịch sử để tải lại trang không hỏi lần nữa.
    const location = useLocation();
    const navigate = useNavigate();
    const brought = location.state?.question;
    const take = useEffectEvent(question => {
        navigate(`${location.pathname}${location.search}`, {replace: true, state: null});
        if (ready) ask(question, mode);
        else setText(question);
    });
    useEffect(() => {
        if (brought && status) take(brought);
    }, [brought, status]);

    const onKeyDown = event => {
        // Bộ gõ tiếng Việt cũng dùng phím Enter để chọn chữ, lúc đó chưa phải là gửi.
        if (event.key !== 'Enter' || event.shiftKey || event.nativeEvent.isComposing) return;
        event.preventDefault();
        send(text);
    };

    return (
        <div className={`${c.page} ${c.chat}`}>
            <div className={c.talk}>
                <Notice state={status?.chat} />
                {turns.length === 0 && <Start suggestions={suggestions} ready={ready} onAsk={send} />}
                {turns.map(turn => <Turn key={turn.id} turn={turn} labels={labels} />)}
                <div ref={end} className={c.end} />
            </div>
            <div className={c.composer}>
                <div className={c.box}>
                    <Input.TextArea
                        variant='borderless'
                        value={text}
                        maxLength={4000}
                        autoSize={{minRows: 2, maxRows: 8}}
                        placeholder={t('ai.ask.placeholder')}
                        aria-label={t('ai.ask.placeholder')}
                        onChange={event => setText(event.target.value)}
                        onKeyDown={onKeyDown}
                    />
                    <div className={c.tools}>
                        <span>{t('ai.ask.mode')}</span>
                        <Select
                            className={c.mode}
                            aria-label={t('ai.ask.mode')}
                            value={mode}
                            onChange={setMode}
                            options={MODES.map(value => ({value, label: t(`ai.ask.modes.${value}`)}))}
                        />
                        {turns.length > 0 && <Button type='text' onClick={clear}>{t('ai.ask.clear')}</Button>}
                        {busy
                            ? <Button className={c.send} icon={<StopOutlined />} onClick={stop}>{t('ai.ask.stop')}</Button>
                            : <Button className={c.send} type='primary' icon={<SendOutlined />} disabled={!ready || !text.trim()} onClick={() => send(text)}>{t('ai.ask.send')}</Button>}
                    </div>
                </div>
            </div>
        </div>
    );
};

const Ask = () => {
    const {t} = useTranslation();
    const target = useTarget();
    return (
        <>
            <PageHeader title={t('ai.ask.title')} />
            <Conversation key={`${target.space}/${target.graph}`} target={target} />
        </>
    );
};

export default Ask;
