import {useCallback} from 'react';
import * as api from '../../api';
import useLoad from '../../customHook/request/useLoad';

/** Trên đồ thị này đang dùng được những việc AI nào. */
const useStatus = (space, graph) => {
    const load = useCallback(() => (space && graph ? api.ai.getStatus(space, graph) : null), [graph, space]);
    return useLoad(load);
};

export default useStatus;
