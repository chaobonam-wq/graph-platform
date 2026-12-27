/**
 * Một ô vừa để tìm vừa để hỏi. Gõ tên thì hiện ngay vài người, vài thứ khớp, bấm vào là mở hồ sơ; gõ một câu hỏi thì đưa cho AI.
 *
 * Nằm ở đầu mọi trang, và nằm to giữa trang chủ.
 */

import {useId, useMemo, useState} from 'react';
import {Button, Input} from 'antd';
import {CommentOutlined, SearchOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useLocation, useNavigate} from 'react-router-dom';
import useLabels from '../../customHook/graph/useLabels';
import useSearch from '../../customHook/graph/useSearch';
import useHotkey from '../../customHook/ui/useHotkey';
import {isText2GqlEnabled} from '../../utils/config/config';
import {isQuestion} from '../../utils/query/question';
import {briefOf, nameOf, readable} from '../../utils/graph/vertexText';
import {extractWorkbenchGraphContext, readWorkbenchGraphContext} from '../../utils/navigation/workbenchGraphContext';
import c from './index.module.scss';

const SHOWN = 6;
const BRIEF = 3;

const useGraph = () => {
    const {pathname, search} = useLocation();
    const here = extractWorkbenchGraphContext(pathname, search);
    return here.graph ? here : readWorkbenchGraphContext();
};

/** @param large ô to ở trang chủ, có cả nút bấm */
const QuickFind = ({large = false}) => {
    const {t} = useTranslation();
    const navigate = useNavigate();
    const listId = useId();
    const {graphspace: space = '', graph = ''} = useGraph();
    const [text, setText] = useState('');
    const [open, setOpen] = useState(false);
    // -1 là chưa chọn dòng nào: bấm Enter thì làm việc hợp với câu vừa gõ.
    const [at, setAt] = useState(-1);
    const input = useHotkey('/');
    const said = text.trim();
    const active = open && said !== '';
    // Chưa gõ gì thì chưa hỏi máy chủ điều gì.
    const {vertices, loading} = useSearch(active ? space : '', graph, said, '');
    const {data: labels} = useLabels(active ? space : '', graph);
    const kinds = useMemo(() => new Map((labels?.vertices ?? []).map(one => [one.name, one])), [labels]);
    const canAsk = isText2GqlEnabled();
    const asking = canAsk && isQuestion(said);

    const leave = () => {
        setOpen(false);
        setAt(-1);
        setText('');
    };
    const find = more => {
        leave();
        navigate(`/explore?${new URLSearchParams({space, graph, ...(said ? {text: said} : {}), ...more})}`);
    };
    // Người dùng vừa tự bấm hỏi, nên trang Hỏi đáp gửi luôn. Câu hỏi đi kèm lượt chuyển trang chứ không nằm trên địa chỉ: mở lại địa chỉ không hỏi lần nữa.
    const ask = () => {
        leave();
        navigate(`/ask?${new URLSearchParams({space, graph})}`, {state: {question: said}});
    };

    const found = active ? vertices.slice(0, SHOWN).map(vertex => ({
        key: `${vertex.label} ${vertex.id}`,
        go: () => find({text: said, id: String(vertex.id), type: vertex.label}),
        icon: <i style={{background: kinds.get(vertex.label)?.style?.color}} />,
        title: nameOf(vertex, kinds.get(vertex.label)),
        kind: readable(vertex.label),
        about: briefOf(vertex, kinds.get(vertex.label), BRIEF),
    })) : [];
    const question = {key: 'ask', go: ask, icon: <CommentOutlined />, title: t('shell.find.ask', {text: said})};
    const everything = {key: 'all', go: () => find(), icon: <SearchOutlined />, title: t('shell.find.all', {text: said})};
    const rows = active ? [...(asking ? [question] : []), ...found, everything, ...(canAsk && !asking ? [question] : [])] : [];

    const submit = () => {
        if (rows[at]) rows[at].go();
        else if (asking) ask();
        else if (said || large) find();
    };
    const onKeyDown = event => {
        // Bộ gõ tiếng Việt cũng dùng Enter và mũi tên để chọn chữ.
        if (event.nativeEvent.isComposing) return;
        const step = {ArrowDown: 1, ArrowUp: -1}[event.key];
        if (step && rows.length > 0) {
            event.preventDefault();
            // Đi hết danh sách thì quay về ô gõ, tức là -1.
            setAt(old => (old + 1 + step + rows.length + 1) % (rows.length + 1) - 1);
        }
        if (event.key === 'Escape') setOpen(false);
        if (event.key === 'Enter') submit();
    };

    return (
        <search className={`${c.find} ${large ? c.large : ''}`}>
            <Input
                ref={input}
                size={large ? 'large' : undefined}
                prefix={<SearchOutlined />}
                suffix={large ? null : <kbd>/</kbd>}
                value={text}
                placeholder={t(canAsk ? 'shell.find.placeholder' : 'explore.placeholder')}
                aria-label={t(canAsk ? 'shell.find.placeholder' : 'explore.placeholder')}
                role='combobox'
                aria-expanded={rows.length > 0}
                aria-controls={listId}
                aria-activedescendant={rows[at] ? `${listId}-${at}` : undefined}
                autoComplete='off'
                onChange={event => {
                    setText(event.target.value);
                    setOpen(true);
                    setAt(-1);
                }}
                onFocus={() => setOpen(true)}
                onBlur={() => setOpen(false)}
                onKeyDown={onKeyDown}
            />
            {large && <Button size='large' type='primary' onClick={() => find()}>{t('home.find')}</Button>}
            {large && canAsk && <Button size='large' icon={<CommentOutlined />} onClick={said ? ask : () => navigate(`/ask?${new URLSearchParams({space, graph})}`)}>{t('shell.find.ask_button')}</Button>}
            {rows.length > 0 && (
                <ul id={listId} role='listbox' aria-label={t('explore.results')} aria-busy={loading}>
                    {rows.map((row, index) => (
                        // Bấm chuột làm ô gõ mất con trỏ và danh sách đóng lại trước khi kịp nhận cú bấm, nên giữ con trỏ ở ô gõ.
                        <li key={row.key} id={`${listId}-${index}`} role='option' aria-selected={index === at} tabIndex={-1}
                            onMouseDown={event => event.preventDefault()} onMouseEnter={() => setAt(index)} onClick={row.go} onKeyDown={onKeyDown}>
                            {row.icon}
                            <strong>{row.title}</strong>
                            {row.kind && <span>{row.kind}</span>}
                            {row.about && <small>{row.about}</small>}
                        </li>
                    ))}
                </ul>
            )}
        </search>
    );
};

export default QuickFind;
