/*
 *
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with this
 * work for additional information regarding copyright ownership. The ASF
 * licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the
 * License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations
 * under the License.
 */

import {render, screen} from '@testing-library/react';
import {MemoryRouter, Outlet, useLocation} from 'react-router-dom';
import RouteList from './index';
import {isAuthEnabled, isPdEnabled} from '../utils/config/config';

let mockCapabilities = new Set();

jest.mock('../components/NeedGraph', () => jest.requireActual('react-router-dom').Outlet);
jest.mock('../components/NeedWrite', () => jest.requireActual('react-router-dom').Outlet);
jest.mock('../pages/Ingest/source/Datasources', () => () => <div>datasource page</div>);
jest.mock('../pages/Ingest/job/Imports', () => () => <div>task page</div>);
jest.mock('../pages/Ingest/job/editor/ImportEditor', () => () => <div>task edit page</div>);
jest.mock('../pages/Ingest/job/run/ImportDetail', () => () => <div>task detail page</div>);
jest.mock('../pages/Schema', () => () => <div>schema page</div>);
jest.mock('../pages/Login', () => {
    const React = require('react');
    const {useLocation} = require('react-router-dom');

    return function MockLogin() {
        const location = useLocation();

        return React.createElement('div', null, `login:${location.pathname}${location.search}`);
    };
});
jest.mock('../pages/Graph', () => () => <div>graph page</div>);
jest.mock('../pages/GraphSpace', () => () => <div>graphspace page</div>);
jest.mock('../pages/Meta', () => () => <div>meta page</div>);
jest.mock('../pages/GraphDetail', () => () => <div>graph detail page</div>);
jest.mock('../pages/My', () => () => <div>my page</div>);
jest.mock('../pages/Ai/settings/Settings', () => () => <div>model settings page</div>);
jest.mock('../pages/Ai/ask/Ask', () => () => <div>ask page</div>);
jest.mock('../pages/Ai/documents/Documents', () => () => <div>documents page</div>);
jest.mock('../pages/Ai/proposals/Proposals', () => () => <div>proposals page</div>);
jest.mock('../pages/Ai/proposals/review/ProposalDetail', () => () => <div>proposal page</div>);
jest.mock('../pages/Account', () => () => <div>account page</div>);
jest.mock('../pages/Operations', () => () => <div>operations page</div>);
jest.mock('../pages/Navigation', () => () => <div>navigation page</div>);
jest.mock('../pages/Error404', () => () => <div>not found page</div>);

jest.mock('../pages/GraphAnalysis', () => () => <div>graph analysis page</div>);
jest.mock('../pages/AsyncTaskResult', () => () => <div>async task result page</div>);
jest.mock('../utils/config/config', () => ({
    isAuthEnabled: jest.fn(() => true),
    isPdEnabled: jest.fn(() => false),
    isAlgorithmsEnabled: () => true,
    isDataImportEnabled: () => true,
    isGremlinEnabled: () => true,
    isText2GqlEnabled: () => true,
}));
jest.mock('../auth/AuthContext', () => ({
    useAuthContext: () => ({
        loading: false,
        hasCapability: capability => mockCapabilities.has(capability),
    }),
}));

const renderRoutes = initialEntry => {
    const TestLayout = () => {
        const location = useLocation();

        return (
            <div>
                <div>protected layout</div>
                <div data-testid='current-route'>
                    {location.pathname}{location.search}{location.hash}
                </div>
                <Outlet />
            </div>
        );
    };

    return render(
        <MemoryRouter
            initialEntries={[initialEntry]}
            future={{
                v7_relativeSplatPath: true,
                v7_startTransition: true,
            }}
        >
            <RouteList element={<TestLayout />} />
        </MemoryRouter>
    );
};

describe('route guard', () => {
    beforeEach(() => {
        localStorage.clear();
        sessionStorage.clear();
        mockCapabilities = new Set();
        isAuthEnabled.mockReturnValue(true);
        isPdEnabled.mockReturnValue(false);
    });

    it.each([
        [true, ['model_settings_manage'], true],
        [true, ['accounts_manage'], false],
        [false, ['model_settings_manage'], true],
        [false, [], false],
    ])('guards model settings using its server capability (%s, %j)', async (auth, capabilities, allowed) => {
        isAuthEnabled.mockReturnValue(auth);
        if (auth) {
            sessionStorage.setItem('user_', JSON.stringify({id: 'current-user'}));
        }
        mockCapabilities = new Set(capabilities);
        renderRoutes('/settings/ai');
        await screen.findByText(allowed ? 'model settings page' : 'navigation page');
        expect(Boolean(screen.queryByText('model settings page'))).toBe(allowed);
        expect(Boolean(screen.queryByText('navigation page'))).toBe(!allowed);
    });

    it('redirects unauthenticated business route visits to login with the current URL', async () => {
        renderRoutes('/task/edit?source=direct');

        expect(await screen.findByText('login:/login?redirect=%2Ftask%2Fedit%3Fsource%3Ddirect'))
            .toBeTruthy();
        expect(screen.queryByText('task edit page')).toBeNull();
        expect(sessionStorage.getItem('redirect')).toBe('/task/edit?source=direct');
    });

    it('keeps the development-only test route unavailable in the test build', async () => {
        sessionStorage.setItem('user_', JSON.stringify({id: 'admin'}));

        renderRoutes('/test');

        expect(await screen.findByText('not found page')).toBeTruthy();
        expect(screen.queryByText('test page')).toBeNull();
    });

    it('allows authenticated business route visits', async () => {
        sessionStorage.setItem('user_', JSON.stringify({id: 'admin', user_nickname: 'admin'}));

        renderRoutes('/task/edit?source=direct');

        expect(await screen.findByText('task edit page')).toBeTruthy();
        expect(screen.queryByText(/^login:/)).toBeNull();
    });

    it('keeps login route public', async () => {
        renderRoutes('/login?redirect=%2Ftask%2Fedit');

        expect(await screen.findByText('login:/login?redirect=%2Ftask%2Fedit')).toBeTruthy();
        expect(sessionStorage.getItem('redirect')).toBeNull();
    });

    it.each(['/login', '/profile'])('hides authentication route %s in anonymous mode',
        async route => {
            isAuthEnabled.mockReturnValue(false);
            renderRoutes(route);

            expect(await screen.findByText('navigation page')).toBeTruthy();
            expect(screen.queryByText(/^login:/)).toBeNull();
            expect(screen.queryByText('my page')).toBeNull();
        }
    );

    it('redirects the legacy profile deep link to the semantic route', async () => {
        sessionStorage.setItem('user_', JSON.stringify({id: 'admin'}));

        renderRoutes('/my?tab=security#password');

        expect(await screen.findByText('my page')).toBeTruthy();
        expect(screen.getByTestId('current-route').textContent)
            .toBe('/profile?tab=security#password');
    });

    it.each(['/resource', '/role'])(
        'redirects unavailable legacy route %s to navigation',
        async route => {
            sessionStorage.setItem('user_', JSON.stringify({
                id: 'admin',
                user_nickname: 'admin',
            }));

            renderRoutes(route);

            expect(await screen.findByText('navigation page')).toBeTruthy();
            expect(screen.queryByText('not found page')).toBeNull();
        }
    );

    it('redirects the orphaned PD RoleAuth deep link to navigation', async () => {
        isPdEnabled.mockReturnValue(true);
        sessionStorage.setItem('user_', JSON.stringify({
            id: 'admin',
            user_nickname: 'admin',
            is_superadmin: true,
        }));

        renderRoutes('/role/graphspace/DEFAULT/admin');

        expect(await screen.findByText('navigation page')).toBeTruthy();
        expect(screen.queryByText('not found page')).toBeNull();
    });

    it.each([
        ['/graphspace', 'graphspace page'],
        ['/account/roles', 'account page'],
        ['/operations/backups', 'operations page'],
        ['/graphspace/SPACE/schema', 'schema page'],
    ])('allows PD-only route %s when PD mode is enabled', async (route, page) => {
        isPdEnabled.mockReturnValue(true);
        mockCapabilities.add('accounts_manage');
        mockCapabilities.add('graphspaces_read');
        sessionStorage.setItem('user_', JSON.stringify({
            id: 'admin',
            user_nickname: 'admin',
            is_superadmin: true,
        }));

        renderRoutes(route);

        expect(await screen.findByText(page)).toBeTruthy();
        expect(screen.queryByText('not found page')).toBeNull();
    });

    it.each([
        ['/graphspace', 'graph page'],
    ])('uses the non-PD fallback for %s', async (route, page) => {
        sessionStorage.setItem('user_', JSON.stringify({
            id: 'admin',
            user_nickname: 'admin',
        }));

        renderRoutes(route);

        expect(await screen.findByText(page)).toBeTruthy();
        expect(screen.queryByText('not found page')).toBeNull();
    });

    it('keeps the DEFAULT Schema template page available outside PD mode', async () => {
        sessionStorage.setItem('user_', JSON.stringify({
            id: 'admin',
            user_nickname: 'admin',
        }));

        renderRoutes('/graphspace/DEFAULT/schema');

        expect(await screen.findByText('schema page')).toBeTruthy();
        expect(screen.getByTestId('current-route').textContent)
            .toBe('/graphspace/DEFAULT/schema');
    });

    it('normalizes non-PD Schema template routes to DEFAULT', async () => {
        sessionStorage.setItem('user_', JSON.stringify({
            id: 'admin',
            user_nickname: 'admin',
        }));

        renderRoutes('/graphspace/SPACE/schema');

        expect(await screen.findByText('schema page')).toBeTruthy();
        expect(screen.getByTestId('current-route').textContent)
            .toBe('/graphspace/DEFAULT/schema');
    });

});
