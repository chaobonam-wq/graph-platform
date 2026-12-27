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

import request from '../http/request';

// login
const login = data => {
    return request.post('/auth/login', data);
};

const logout = expectedActivityScope => {
    return typeof expectedActivityScope === 'string'
        ? request.get('/auth/logout', {params: {expected_activity_scope: expectedActivityScope}})
        : request.get('/auth/logout');
};

const status = () => {
    return request.get('/auth/status', {suppressBusinessErrorToast: true});
};

const context = ({signal} = {}) => {
    return request.get('/auth/context', {
        ...(signal ? {signal} : {}),
        suppressBusinessErrorToast: true,
        headers: {
            'Cache-Control': 'no-store',
            Pragma: 'no-cache',
        },
    });
};

const updatePwd = (username, oldpwd, newpwd) => {
    return request.post('/auth/users/updatepwd', {username, oldpwd, newpwd});
};

export {login, logout, status, context, updatePwd};

// Tài khoản công ty đã nối với tài khoản của mình
export const getCompanyLink = () => request.get('/auth/oidc/link', {suppressBusinessErrorToast: true});
export const deleteCompanyLink = () => request.delete('/auth/oidc/link');

const getPersonal = config => {
    return request.get('/auth/users/getpersonal', config);
};

const updatePersonal = data => {
    return request.put('/auth/users/personal', data);
};

export {getPersonal, updatePersonal};

// Tài khoản và địa chỉ mạng, dành cho quản trị hệ thống
export const getAccounts = params => request.get('/auth/users', {params});
export const createAccount = data => request.post('/auth/users', data);
export const createAccounts = data => request.post('/auth/users/batch', data);
export const updateAccount = (username, data) => request.put(`/auth/users/${encodeURIComponent(username)}`, data);
export const deleteAccount = username => request.delete(`/auth/users/${encodeURIComponent(username)}`);
export const getAddresses = () => request.get('/auth/addresses');
export const addAddress = data => request.post('/auth/addresses', data);
export const deleteAddress = id => request.delete(`/auth/addresses/${id}`);

// Thành viên và vai trò của một không gian
const inSpace = (space, path) => `/graphspaces/${encodeURIComponent(space)}/auth/${path}`;
export const getMembers = space => request.get(inSpace(space, 'members'));
export const findAccounts = (space, query) => request.get(inSpace(space, 'candidates'), {params: {query}});
export const saveMember = (space, username, data) => request.put(inSpace(space, `members/${encodeURIComponent(username)}`), data);
export const removeMember = (space, username) => request.delete(inSpace(space, `members/${encodeURIComponent(username)}`));
export const getRoles = space => request.get(inSpace(space, 'roles'));
export const createRole = (space, data) => request.post(inSpace(space, 'roles'), data);
export const updateRole = (space, id, data) => request.put(inSpace(space, `roles/${id}`), data);
export const deleteRole = (space, id) => request.delete(inSpace(space, `roles/${id}`));

/**
 * Tên các loại đỉnh, loại cạnh và thuộc tính của một đồ thị, để chọn khi giao quyền. Thuộc tính chỉ dùng để tạo nên ID thì không có
 * trong danh sách, vì nhìn ID là biết nên giấu cũng như không.
 */
export const getLabels = async (space, graph) => {
    const base = `/graphspaces/${encodeURIComponent(space)}/graphs/${encodeURIComponent(graph)}/schema`;
    const [vertices, edges] = await Promise.all(['vertexlabels', 'edgelabels'].map(kind => request.get(`${base}/${kind}`, {params: {page_size: -1}})));
    const labels = answer => answer?.data?.records ?? [];
    const names = answer => labels(answer).map(label => label.name);
    const properties = [...labels(vertices), ...labels(edges)].flatMap(label => {
        const keys = label.primary_keys ?? label.sort_keys ?? [];
        return (label.properties ?? []).map(property => property.name).filter(name => !keys.includes(name));
    });
    return {status: vertices?.status ?? 500, data: {vertices: names(vertices), edges: names(edges), properties: [...new Set(properties)].sort((a, b) => a.localeCompare(b, 'vi'))}};
};

// API token của mình
export const getTokens = () => request.get('/auth/tokens');
export const createToken = data => request.post('/auth/tokens', data);
export const deleteToken = id => request.delete(`/auth/tokens/${id}`);

// Session preferences apply only to the current authenticated browser session.
const publishSessionSettings = (response, requestedAt, source) => {
    const seconds = response?.data?.idle_timeout_seconds;
    if (response?.status === 200 && Number.isInteger(seconds) && seconds > 0) {
        window.dispatchEvent(new CustomEvent('hubble.session-settings-change', {
            detail: {timeoutSeconds: seconds, activityScope: response.data.activity_scope, requestedAt, source},
        }));
    }
    return response;
};
export const getSessionSettings = async () => {
    const requestedAt = Date.now();
    return publishSessionSettings(
        await request.get('/auth/session', {suppressBusinessErrorToast: true}), requestedAt, 'load'
    );
};
export const updateSessionSettings = async idleTimeoutSeconds => {
    const requestedAt = Date.now();
    return publishSessionSettings(
        await request.put('/auth/session', {idle_timeout_seconds: idleTimeoutSeconds}), requestedAt, 'update'
    );
};
