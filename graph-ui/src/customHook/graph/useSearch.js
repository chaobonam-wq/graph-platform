import {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import * as api from '../../api';

const EMPTY = {vertices: [], next: null, complete: true, failed: false, reason: ''};
/** Đủ lâu để không hỏi máy chủ sau từng chữ, đủ ngắn để không thấy chờ. */
const PAUSE = 300;

/** Tìm đỉnh trong lúc đang gõ. Chưa gõ gì thì cho xem lần lượt mọi đỉnh. */
const useSearch = (space, graph, text, label) => {
    const query = useMemo(() => ({space, graph, text, label}), [space, graph, text, label]);
    const [result, setResult] = useState(EMPTY);
    const active = Boolean(space && graph);
    // Trong lúc chờ gõ xong, không dùng trang hoặc con trỏ của câu cũ cho câu mới.
    const found = result.query === query ? result : EMPTY;
    const loading = active && (found === EMPTY || found.loading);
    const latest = useRef(null);

    const ask = useCallback(async after => {
        if (!active) return;
        const turn = {};
        latest.current = turn;
        setResult(old => ({...(old.query === query ? old : EMPTY), query, loading: true}));
        const {space, graph, text, label} = query;
        const answer = await api.explore.search(space, graph, {text: text.trim() || undefined, label: label || undefined, after})
            .catch(failure => failure?.response?.data ?? {});
        // Câu hỏi cũ trả lời sau câu hỏi mới thì bỏ qua.
        if (latest.current !== turn) return;
        setResult(old => (answer?.status === 200
            ? {...EMPTY, ...answer.data, query, loading: false,
                vertices: after != null ? [...old.vertices, ...answer.data.vertices] : answer.data.vertices}
            : {...EMPTY, query, loading: false, failed: true, reason: answer?.message}));
    }, [active, query]);

    useEffect(() => {
        if (!active) return undefined;
        const timer = setTimeout(ask, text ? PAUSE : 0);
        return () => {
            clearTimeout(timer);
            latest.current = null;
        };
    }, [ask, active, text]);

    const more = () => {
        if (!loading && found.next != null) return ask(found.next);
    };
    return {...found, loading, more, reload: () => ask()};
};

export default useSearch;
