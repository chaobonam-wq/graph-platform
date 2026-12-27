import {useCallback} from 'react';
import * as api from '../api';
import useLoad from '../customHook/request/useLoad';
import {useAuthContext} from './AuthContext';

const resolveGraphspaceAccess = (context, graphspace) => {
    const {all_graphspaces: all, admin_graphspaces: mine} = context?.scopes ?? {};
    return {canManage: Boolean(all || mine?.includes(graphspace))};
};

/** Mình có quản trị không gian này không. */
const useGraphspaceAccess = graphspace => resolveGraphspaceAccess(useAuthContext().context, graphspace);

const NOTHING = {write: false, delete: false, execute: false, keep: false, asking: true};

/** Mình được làm gì trên một đồ thị. Chưa hỏi xong thì coi như chưa được làm gì, và {@code asking} bật lên. */
const useGraphAccess = (graphspace, graph) => {
    const load = useCallback(
        () => (graphspace && graph ? api.manage.getGraph(graphspace, graph, {suppressBusinessErrorToast: true}) : null),
        [graph, graphspace]
    );
    return useLoad(load).data?.access ?? NOTHING;
};

export {resolveGraphspaceAccess, useGraphspaceAccess, useGraphAccess};
