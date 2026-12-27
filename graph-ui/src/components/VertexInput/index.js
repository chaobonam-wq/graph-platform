/** Ô chọn đỉnh bằng cách gõ tên. Ai biết ID thì vẫn gõ thẳng ID được. */

import {useEffect, useMemo, useState} from 'react';
import {useTranslation} from 'react-i18next';
import {AutoComplete, Select, Spin} from 'antd';
import * as api from '../../api';
import {nameOf, readable} from '../../utils/graph/vertexText';

const PAUSE = 300;
const SHOWN = 10;

/**
 * @param many chọn được nhiều đỉnh
 * @param kinds các loại đỉnh, để biết thuộc tính nào là tên
 * @param label chỉ tìm trong loại đỉnh này
 * @param onFind nhận đỉnh ứng với ID đang có trong ô, hoặc undefined khi chưa biết là đỉnh nào
 */
const VertexInput = ({space, graph, kinds, label, many, onFind, ...input}) => {
    const {t} = useTranslation();
    const [typed, setTyped] = useState('');
    const [open, setOpen] = useState(false);
    const [found, setFound] = useState(null);
    const labels = useMemo(() => new Map((kinds ?? []).map(one => [one.name, one])), [kinds]);

    useEffect(() => {
        if (!open || !space || !graph) return undefined;
        let here = true;
        const timer = setTimeout(async () => {
            const answer = await api.explore.search(space, graph, {text: typed.trim() || undefined, label, size: SHOWN}).catch(() => null);
            if (here) setFound(answer?.status === 200 ? answer.data.vertices : []);
        }, typed ? PAUSE : 0);
        return () => {
            here = false;
            clearTimeout(timer);
        };
    }, [graph, label, open, space, typed]);

    // Kết quả của chữ cũ phải bỏ đi ngay: còn để đó thì gõ nhanh rồi Enter sẽ chọn nhầm đỉnh của lần tìm trước.
    const search = text => {
        setTyped(text);
        if (text) setFound(null);
    };

    const chosen = found?.find(vertex => String(vertex.id) === input.value);
    useEffect(() => {
        onFind?.(chosen);
    }, [chosen, onFind]);

    const options = (found ?? []).map(vertex => ({value: String(vertex.id), label: `${nameOf(vertex, labels.get(vertex.label))} (${readable(vertex.label)})`}));
    // Never 'tags': it offers the typed words themselves first, so Enter would add a name that is no vertex's ID.
    const Control = many ? Select : AutoComplete;
    return (
        <Control
            {...input}
            {...(many ? {mode: 'multiple', notFoundContent: found ? t('explore.vertex_input.none') : <Spin size='small' />} : {allowClear: true})}
            showSearch={{filterOption: false, onSearch: search}}
            onOpenChange={setOpen}
            options={options}
        />
    );
};

export default VertexInput;
