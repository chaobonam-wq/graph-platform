import {useCallback, useMemo} from 'react';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import useLoad from '../../../customHook/request/useLoad';
import {nameOf, readable} from '../../../utils/graph/vertexText';

/** Vài câu hỏi mẫu viết bằng chính dữ liệu của đồ thị, để người mới biết hỏi được gì và chỉ cần bấm. */
const useSuggestions = (space, graph, labels) => {
    const {t} = useTranslation();
    const edge = labels?.edges[0];
    const kind = edge ? edge.target_label : labels?.vertices[0]?.name;
    const load = useCallback(() => (kind ? api.explore.search(space, graph, {label: kind, size: 1}) : null), [graph, kind, space]);
    const {data} = useLoad(load);
    return useMemo(() => {
        const vertex = data?.vertices[0];
        if (!vertex) return [];
        const name = nameOf(vertex, labels.vertices.find(one => one.name === vertex.label));
        return [
            t('ai.ask.suggest.count', {kind: readable(edge?.source_label ?? kind)}),
            ...(edge ? [t('ai.ask.suggest.relation', {kind: readable(edge.source_label), relation: readable(edge.name), name})] : []),
            t('ai.ask.suggest.about', {name}),
        ];
    }, [data, edge, kind, labels, t]);
};

export default useSuggestions;
