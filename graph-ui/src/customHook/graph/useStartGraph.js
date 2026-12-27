import {useEffect, useState} from 'react';
import {loadGraphOptions, loadGraphspaceOptions} from '../../utils/graph/graphOptions';
import {isPdEnabled} from '../../utils/config/config';
import {DEFAULT_GRAPHSPACE} from '../../utils/config/productMode';
import {readWorkbenchGraphContext, writeWorkbenchGraphContext} from '../../utils/navigation/workbenchGraphContext';

const QUIET = {suppressBusinessErrorToast: true};

const findStart = async () => {
    let space = readWorkbenchGraphContext().graphspace;
    if (!space) {
        const spaces = isPdEnabled() ? (await loadGraphspaceOptions({}, QUIET)).records : [{name: DEFAULT_GRAPHSPACE}];
        space = (spaces.find(one => one.name === DEFAULT_GRAPHSPACE) ?? spaces[0])?.name;
    }
    if (!space) return;
    const {records} = await loadGraphOptions(space, {}, QUIET);
    const graph = (records.find(one => one.default) ?? records[0])?.name;
    writeWorkbenchGraphContext(localStorage, {graphspace: space, graph});
};

/**
 * Lần đầu vào thì chọn sẵn một đồ thị, để trang nào mở ra cũng có gì đó để xem. Trả về true khi đã chọn xong, hoặc khi không có gì để chọn.
 */
const useStartGraph = () => {
    const [ready, setReady] = useState(() => Boolean(readWorkbenchGraphContext().graph));
    useEffect(() => {
        if (ready) return undefined;
        let here = true;
        findStart().catch(() => {}).finally(() => here && setReady(true));
        return () => {
            here = false;
        };
    }, [ready]);
    return ready;
};

export default useStartGraph;
