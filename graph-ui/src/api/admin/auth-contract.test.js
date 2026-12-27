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
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

const mockRequest = {
    get: jest.fn(),
    post: jest.fn(),
    put: jest.fn(),
    delete: jest.fn(),
};

jest.mock('../http/request', () => mockRequest);

const auth = require('./auth');

describe('auth API contract', () => {
    beforeEach(() => {
        jest.clearAllMocks();
    });

    it('updates the current profile with PUT and a JSON body', () => {
        const profile = {nickname: 'Alice', description: 'owner'};

        auth.updatePersonal(profile);

        expect(mockRequest.put).toHaveBeenCalledWith('/auth/users/personal', profile);
    });

    it('escapes the names that people can type into request paths', () => {
        auth.updateAccount('a/b', {nickname: 'A'});
        expect(mockRequest.put).toHaveBeenLastCalledWith('/auth/users/a%2Fb', {nickname: 'A'});
        auth.saveMember('A/B', 'u/1', {admin: true, roles: []});
        expect(mockRequest.put).toHaveBeenLastCalledWith('/graphspaces/A%2FB/auth/members/u%2F1', {admin: true, roles: []});
        auth.deleteRole('A/B', 7);
        expect(mockRequest.delete).toHaveBeenLastCalledWith('/graphspaces/A%2FB/auth/roles/7');
    });

    it('requests the no-store server authorization context', () => {
        auth.context();

        expect(mockRequest.get).toHaveBeenCalledWith('/auth/context', {
            suppressBusinessErrorToast: true,
            headers: {
                'Cache-Control': 'no-store',
                Pragma: 'no-cache',
            },
        });
    });

});

describe('session activity settings notifications', () => {
    it('publishes the server correlation scope and timeout after reads and updates', async () => {
        const listener = jest.fn();
        window.addEventListener('hubble.session-settings-change', listener);
        const response = {status: 200, data: {idle_timeout_seconds: 3600, activity_scope: 'login-scope'}};
        mockRequest.get.mockResolvedValueOnce(response);
        mockRequest.put.mockResolvedValueOnce(response);
        try {
            expect(await auth.getSessionSettings()).toBe(response);
            expect(await auth.updateSessionSettings(3600)).toBe(response);
            expect(listener).toHaveBeenCalledTimes(2);
            expect(listener.mock.calls[1][0].detail)
                .toEqual({timeoutSeconds: 3600, activityScope: 'login-scope',
                    requestedAt: expect.any(Number), source: 'update'});
        }
        finally {
            window.removeEventListener('hubble.session-settings-change', listener);
        }
    });

    it('does not change idle tracking after a failed save', async () => {
        const listener = jest.fn();
        window.addEventListener('hubble.session-settings-change', listener);
        mockRequest.put.mockResolvedValueOnce({status: 400});
        try {
            await auth.updateSessionSettings(0);
            expect(listener).not.toHaveBeenCalled();
        }
        finally {
            window.removeEventListener('hubble.session-settings-change', listener);
        }
    });
});


test('scopes idle logout while keeping explicit logout unscoped', () => {
    auth.logout('old-login-scope');
    expect(mockRequest.get).toHaveBeenLastCalledWith('/auth/logout', {
        params: {expected_activity_scope: 'old-login-scope'},
    });
    auth.logout();
    expect(mockRequest.get).toHaveBeenLastCalledWith('/auth/logout');
});
