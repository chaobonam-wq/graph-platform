/*
 *
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with this
 * work for additional information regarding copyright ownership. The ASF
 * licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations
 * under the License.
 */

import {useEffect} from 'react';
import {Navigate, Routes, Route, useParams, useLocation} from 'react-router-dom';
import Login from '../pages/Login';
import Navigation from '../pages/Navigation';

import {isAuthEnabled, isPdEnabled} from '../utils/config/config';
import {
    DEFAULT_GRAPHSPACE,
    shouldUseNonPdDefaultGraphspace,
} from '../utils/config/productMode';
import * as user from '../utils/auth/user';
import NeedGraph from '../components/NeedGraph';
import NeedWrite from '../components/NeedWrite';
import RouteErrorBoundary from '../components/RouteErrorBoundary';
import {useAuthContext} from '../auth/AuthContext';
import page from './page';

const Datasources = page(() => import('../pages/Ingest/source/Datasources'));
const Imports = page(() => import('../pages/Ingest/job/Imports'));
const ImportEditor = page(() => import('../pages/Ingest/job/editor/ImportEditor'));
const QuickImport = page(() => import('../pages/Ingest/quick/QuickImport'));
const DatabaseImport = page(() => import('../pages/Ingest/relational/DatabaseImport'));
const FilesImport = page(() => import('../pages/Ingest/relational/FilesImport'));
const ImportDetail = page(() => import('../pages/Ingest/job/run/ImportDetail'));
const Schema = page(() => import('../pages/Schema'));
const Graph = page(() => import('../pages/Graph'));
const GraphSpace = page(() => import('../pages/GraphSpace'));
const Meta = page(() => import('../pages/Meta'));
const GraphDetail = page(() => import('../pages/GraphDetail'));
const My = page(() => import('../pages/My'));
const Account = page(() => import('../pages/Account'));
const Ask = page(() => import('../pages/Ai/ask/Ask'));
const Documents = page(() => import('../pages/Ai/documents/Documents'));
const ProposalDetail = page(() => import('../pages/Ai/proposals/review/ProposalDetail'));
const Proposals = page(() => import('../pages/Ai/proposals/Proposals'));
const AiSettings = page(() => import('../pages/Ai/settings/Settings'));
const Explore = page(() => import('../pages/Explore/Explore'));
const Help = page(() => import('../pages/Help/Help'));
const Error404 = page(() => import('../pages/Error404'));
const Operations = page(() => import('../pages/Operations'));
const GraphAnalysis = page(() => import('../pages/GraphAnalysis'));
const AsyncTaskResultPage = page(() => import('../pages/AsyncTaskResult'));

const LOGIN_PATH = '/login';

const getRedirectTarget = location => {
    return `${location.pathname}${location.search}${location.hash}`;
};

const isLoggedIn = () => {
    return Boolean(user.getUser().id);
};

const ProtectedRoute = ({children}) => {
    const location = useLocation();
    // Keep older test/integration shims that only expose PD configuration
    // conservative until they learn the auth capability.
    const authEnabled = typeof isAuthEnabled === 'function'
        ? isAuthEnabled() : true;

    const shouldRedirect = authEnabled && !isLoggedIn();
    const redirect = getRedirectTarget(location);
    useEffect(() => {
        if (shouldRedirect) {
            sessionStorage.setItem('redirect', redirect);
        }
    }, [redirect, shouldRedirect]);

    if (!shouldRedirect) {
        return children;
    }

    return <Navigate to={`${LOGIN_PATH}?redirect=${encodeURIComponent(redirect)}`} replace />;
};

const AiSettingsRoute = () => {
    const {loading, hasCapability} = useAuthContext();
    if (loading) {
        return null;
    }
    return hasCapability('model_settings_manage')
        ? <AiSettings /> : <Navigate to='/navigation' replace />;
};

const GraphSpaceListRoute = () => {
    const {loading, hasCapability} = useAuthContext();

    if (!isPdEnabled()) {
        return <Navigate to={`/graphspace/${DEFAULT_GRAPHSPACE}`} replace />;
    }
    if (loading) {
        return null;
    }
    return hasCapability('graphspaces_read')
        ? <GraphSpace /> : <Navigate to='/navigation' replace />;
};

const LegacyProfileRedirect = () => {
    const location = useLocation();

    return (
        <Navigate
            to={{pathname: '/profile', search: location.search, hash: location.hash}}
            replace
        />
    );
};

const GraphRoute = () => {
    const {graphspace} = useParams();

    if (shouldUseNonPdDefaultGraphspace(isPdEnabled(), graphspace)) {
        return <Navigate to={`/graphspace/${DEFAULT_GRAPHSPACE}`} replace />;
    }

    return <Graph />;
};

const GraphspaceParamRoute = ({children, fallback}) => {
    const {graphspace, graphSpace} = useParams();
    const currentGraphspace = graphspace ?? graphSpace;

    if (shouldUseNonPdDefaultGraphspace(isPdEnabled(), currentGraphspace)) {
        return <Navigate to={fallback ?? `/graphspace/${DEFAULT_GRAPHSPACE}`} replace />;
    }

    return children;
};

const RouteList = ({element}) => {
    return (
        <Routes>
            <Route
                path="/login"
                element={isAuthEnabled()
                    ? <Login />
                    : <Navigate to='/navigation' replace />}
            />
            <Route
                path="/"
                element={(
                    <ProtectedRoute>
                        {element}
                    </ProtectedRoute>
                )}
            >
                <Route index element={<Navigation />} />
                <Route element={<NeedWrite anyGraph />}>
                    <Route path="/source" element={<Datasources />} />
                </Route>
                <Route
                    path="/graphspace/:graphspace/schema"
                    element={(
                        <GraphspaceParamRoute
                            fallback={`/graphspace/${DEFAULT_GRAPHSPACE}/schema`}
                        >
                            <Schema />
                        </GraphspaceParamRoute>
                    )}
                />
                <Route path="/graphspace/:graphspace" element={<GraphRoute />} />
                <Route path='/graphspace' element={<GraphSpaceListRoute />} />
                <Route
                    path='/graphspace/:graphspace/graph/:graph/meta'
                    element={(
                        <GraphspaceParamRoute>
                            <Meta />
                        </GraphspaceParamRoute>
                    )}
                />
                <Route
                    path='/graphspace/:graphspace/graph/:graph/detail'
                    element={(
                        <GraphspaceParamRoute>
                            <GraphDetail />
                        </GraphspaceParamRoute>
                    )}
                />

                <Route element={<NeedGraph />}>
                    <Route element={<NeedWrite />}>
                        <Route path="/task" element={<Imports />} />
                        <Route path="/task/quick" element={<QuickImport />} />
                        <Route path="/task/files" element={<FilesImport />} />
                        <Route path="/task/database" element={<DatabaseImport />} />
                        <Route path="/task/edit" element={<ImportEditor />} />
                    </Route>
                    <Route path='/explore' element={<Explore />} />
                    <Route path='/ask' element={<Ask />} />
                    <Route path='/documents' element={<Documents />} />
                    <Route path='/proposals' element={<Proposals />} />
                    <Route path="/gremlin" element={<GraphAnalysis moduleName={'gremlin'} />} />
                    <Route path="/algorithms" element={<GraphAnalysis moduleName={'algorithms'} />} />
                    <Route path="/asyncTasks" element={<GraphAnalysis moduleName={'asyncTasks'} />} />
                </Route>
                <Route path="/task/detail/:taskid" element={<ImportDetail />} />

                <Route
                    path='/profile'
                    element={isAuthEnabled()
                        ? <My />
                        : <Navigate to='/navigation' replace />}
                />
                <Route path='/my' element={<LegacyProfileRedirect />} />
                <Route path='/resource' element={<Navigate to='/navigation' replace />} />
                <Route path='/role' element={<Navigate to='/navigation' replace />} />
                <Route
                    path='/account/:tab?'
                    element={<Account />}
                />
                <Route
                    path='/role/graphspace/:graphspace/:role'
                    element={<Navigate to='/navigation' replace />}
                />
                <Route path='/help/:page?' element={<Help />} />
                <Route path='/proposals/:id' element={<ProposalDetail />} />
                <Route path='/settings/ai' element={<AiSettingsRoute />} />
                <Route path='/operations/:tab?' element={<Operations />} />
                {/* <Route path="/:moduleName/:graphSpace/:graph" element={<GraphAnalysis />} />
                <Route path="/:moduleName/:taskId" element={<GraphAnalysis />} /> */}
                <Route
                    path="/gremlin/:graphSpace/:graph"
                    element={(
                        <GraphspaceParamRoute fallback='/gremlin'>
                            <GraphAnalysis moduleName={'gremlin'} />
                        </GraphspaceParamRoute>
                    )}
                />
                <Route path="/gremlin/:taskId" element={<GraphAnalysis moduleName={'gremlin'} />} />
                <Route
                    path="/algorithms/:graphSpace/:graph"
                    element={(
                        <GraphspaceParamRoute fallback='/algorithms'>
                            <GraphAnalysis moduleName={'algorithms'} />
                        </GraphspaceParamRoute>
                    )}
                />
                <Route path="/algorithms/:taskId" element={<GraphAnalysis moduleName={'algorithms'} />} />
                <Route
                    path="/asyncTasks/:graphSpace/:graph"
                    element={(
                        <GraphspaceParamRoute fallback='/asyncTasks'>
                            <GraphAnalysis moduleName={'asyncTasks'} />
                        </GraphspaceParamRoute>
                    )}
                />
                <Route path="/asyncTasks/:taskId" element={<GraphAnalysis moduleName={'asyncTasks'} />} />
                <Route
                    path="/asyncTasks/result/:graphspace/:graph/:taskId"
                    element={(
                        <GraphspaceParamRoute fallback='/asyncTasks'>
                            <AsyncTaskResultPage />
                        </GraphspaceParamRoute>
                    )}
                />

                <Route path="/navigation" element={<Navigation />} />
                <Route path="*" element={<Error404 />} />
            </Route>
        </Routes>
    );
};

const SafeRouteList = props => (
    <RouteErrorBoundary>
        <RouteList {...props} />
    </RouteErrorBoundary>
);

export default SafeRouteList;
