import {useCallback} from 'react';
import {useSearchParams} from 'react-router-dom';
import {readWorkbenchGraphContext} from '../../utils/navigation/workbenchGraphContext';

/** Không gian và đồ thị đang chọn. Chúng nằm trên địa chỉ trang, nên bấm quay lại hay gửi đường dẫn cho người khác đều mở đúng chỗ. */
const useTarget = () => {
    const [params, setParams] = useSearchParams();
    const recent = readWorkbenchGraphContext();
    const space = params.get('space') ?? recent.graphspace ?? '';
    const graph = params.get('graph') ?? (space === recent.graphspace ? recent.graph : undefined) ?? '';
    const choose = useCallback((nextSpace, nextGraph) => {
        setParams({space: nextSpace, ...(nextGraph ? {graph: nextGraph} : {graph: ''})}, {replace: true});
    }, [setParams]);
    return {space, graph, choose, query: `?${new URLSearchParams({space, graph})}`};
};

export default useTarget;
