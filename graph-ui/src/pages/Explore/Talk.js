/** Hỏi AI về đúng mục đang xem, trả lời ngay tại chỗ để người đọc đối chiếu được với thông tin bên dưới. */

import {useState} from 'react';
import {Button, Input} from 'antd';
import {CloseOutlined, SendOutlined, StopOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import Turn from '../Ai/ask/Turn';
import c from './index.module.scss';

/**
 * @param talk cuộc trò chuyện của {@link useConversation}, đã có ít nhất một câu hỏi
 * @param name tên của mục đang xem
 * @param suggestions những câu hỏi tiếp chỉ cần bấm
 * @param wider địa chỉ trang hỏi về cả đồ thị
 */
const Talk = ({talk: {turns, busy, ask, stop, clear}, name, labels, suggestions, wider}) => {
    const {t} = useTranslation();
    const [text, setText] = useState('');
    const send = question => {
        if (busy || !question.trim()) return;
        ask(question.trim(), 'BOTH');
        setText('');
    };
    const asked = new Set(turns.map(turn => turn.question));
    return (
        <section className={c.talk} aria-label={t('explore.talk.title', {name})}>
            <header>
                <span className={c.quiet}>{t('explore.talk.check')}</span>
                <Button type='text' size='small' icon={<CloseOutlined />} aria-label={t('explore.talk.close')} onClick={clear} />
            </header>
            {turns.map(turn => <Turn key={turn.id} turn={turn} labels={labels} />)}
            {!busy && suggestions.filter(one => !asked.has(one)).map(one => (
                <Button key={one} size='small' shape='round' className={c.next} onClick={() => send(one)}>{one}</Button>
            ))}
            <div className={c.composer}>
                {/* Bộ gõ tiếng Việt cũng dùng phím Enter để chọn chữ, lúc đó chưa phải là gửi. */}
                <Input value={text} maxLength={4000} placeholder={t('explore.talk.placeholder', {name})} aria-label={t('explore.talk.placeholder', {name})}
                    onChange={event => setText(event.target.value)} onPressEnter={event => !event.nativeEvent.isComposing && send(text)} />
                {busy
                    ? <Button icon={<StopOutlined />} onClick={stop}>{t('ai.ask.stop')}</Button>
                    : <Button type='primary' icon={<SendOutlined />} disabled={!text.trim()} onClick={() => send(text)}>{t('ai.ask.send')}</Button>}
            </div>
            <Link to={wider}>{t('explore.talk.wider')}</Link>
        </section>
    );
};

export default Talk;
