import {useCallback} from 'react';
import * as api from '../../api';
import useLoad from '../request/useLoad';

const ALL = {page_size: -1};

/** Các loại đỉnh và loại cạnh của một đồ thị. */
const useLabels = (space, graph) => {
    const load = useCallback(() => (space && graph
        ? Promise.all([api.manage.getMetaVertexList(space, graph, ALL), api.manage.getMetaEdgeList(space, graph, ALL)])
            .then(([vertices, edges]) => (vertices?.status === 200 && edges?.status === 200
                ? {status: 200, data: {vertices: vertices.data.records, edges: edges.data.records.filter(one => one.edgelabel_type !== 'PARENT')}}
                : null))
        : null), [graph, space]);
    return useLoad(load);
};

export default useLabels;
