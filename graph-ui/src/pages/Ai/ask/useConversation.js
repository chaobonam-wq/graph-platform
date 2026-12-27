import {useCallback, useEffect, useRef, useState} from 'react';
import * as api from '../../../api';
import openStream from '../../../api/http/eventStream';

/** Mỗi loại phần nhận được thì lượt hỏi đổi thế nào. */
const CHANGES = {
    step: event => ({step: event.name}),
    sources: event => ({sources: event.sources, notes: event.notes}),
    delta: (event, turn) => ({answer: turn.answer + event.text}),
    result: event => ({step: null, answer: event.answer, duration: event.duration_ms}),
};

/**
 * Những lượt đã trả lời xong của từng đồ thị, để đi xem trang khác rồi quay lại vẫn còn. Chỉ nằm trong bộ nhớ của tab này: tải lại
 * trang hoặc đăng xuất là hết.
 */
const kept = new Map();

const isDone = turn => turn.duration !== undefined;

/**
 * Cuộc trò chuyện về một đồ thị. Máy chủ không giữ lại gì, nên mỗi lần hỏi tiếp thì gửi kèm những lượt trước.
 *
 * Một lượt gồm câu hỏi, bước đang làm (null là xong), các nguồn, và câu trả lời đang hiện dần.
 *
 * @param about {id, label} khi chỉ hỏi về đúng một đỉnh; đổi sang đỉnh khác thì bắt đầu lại
 */
const useConversation = (space, graph, about) => {
    const place = about ? null : `${space}/${graph}`;
    const [turns, setTurns] = useState(() => kept.get(place) ?? []);
    const count = useRef(turns.at(-1)?.id ?? 0);
    const running = useRef(null);
    const stop = useCallback(() => running.current?.abort(), []);
    const clear = useCallback(() => {
        stop();
        setTurns([]);
    }, [stop]);

    // Đổi đồ thị, đổi đỉnh hoặc rời trang thì câu đang trả lời dở không còn ai chờ.
    useEffect(() => clear, [clear, graph, space, about?.id, about?.label]);
    useEffect(() => {
        if (place) kept.set(place, turns.filter(isDone));
    }, [place, turns]);

    const ask = async (question, mode) => {
        const controller = new AbortController();
        running.current = controller;
        count.current += 1;
        const id = count.current;
        const change = next => setTurns(old => old.map(turn => (turn.id === id ? {...turn, ...next(turn)} : turn)));
        const history = turns.filter(isDone).map(turn => ({question: turn.question, answer: turn.answer}));
        setTurns(old => [...old, {id, question, step: 'read', sources: [], notes: [], answer: ''}]);
        try {
            await openStream(api.ai.answersPath(space, graph), {question, mode, history, about}, {
                signal: controller.signal,
                onEvent: event => change(turn => CHANGES[event.type]?.(event, turn)),
            });
        }
        catch (failure) {
            change(() => (controller.signal.aborted ? {step: null, stopped: true} : {step: null, error: failure.message}));
        }
    };

    return {turns, busy: Boolean(turns.at(-1)?.step), ask, stop, clear};
};

export default useConversation;
