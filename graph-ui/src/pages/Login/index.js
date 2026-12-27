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

import {replaceBrowserLocation} from '../../utils/navigation/browserNavigation';
import {BankOutlined, LockOutlined, UserOutlined} from '@ant-design/icons';
import {Alert, Button, Divider, Form, Input, message} from 'antd';
import Brand from '../../components/Brand';
import LanguageToggle from '../../components/LanguageToggle';
import style from './index.module.scss';
import * as api from '../../api';
import {matchRoutes, useLocation} from 'react-router-dom';
import * as user from '../../utils/auth/user';
import * as configUtil from '../../utils/config/config';
import {showCompanyFailure, startCompanyLogin, takeCompanyResult} from '../../utils/auth/companyLogin';
import {useConfigConnection} from '../../utils/config/ConfigConnectionContext';
import {useCallback, useEffect, useState} from 'react';
import {useTranslation} from 'react-i18next';

const LOGIN_ROUTES = [{path: '/login'}];
const DEFAULT_AFTER_LOGIN = '/navigation';
// eslint-disable-next-line no-control-regex -- Reject control characters in redirect targets.
const UNSAFE_REDIRECT_RE = /[\x00-\x1F\x7F\\]/;
const LOGIN_NOTICE_PARAM = 'notice';
const PASSWORD_CHANGED_NOTICE = 'credential-updated';

const getSafeRedirect = redirect => {
    if (!redirect || !redirect.startsWith('/') || UNSAFE_REDIRECT_RE.test(redirect)) {
        return null;
    }

    try {
        const target = new URL(redirect, window.location.origin);
        if (target.origin !== window.location.origin || matchRoutes(LOGIN_ROUTES, {pathname: target.pathname})) {
            return null;
        }
        return target;
    }
    catch {
        return null;
    }
};

const Login = () => {
    const [form] = Form.useForm();
    // Lời báo trên góc chỉ hiện vài giây, nên lý do còn được giữ ngay trong form.
    const [refused, setRefused] = useState('');
    const location = useLocation();
    const {t} = useTranslation();
    const {status, retrying, retry} = useConfigConnection();
    const showConnectionStatus = status === 'unverified' || status === 'unavailable';
    const connectionBlocked = status === 'unavailable';

    useEffect(() => {
        const searchParams = new URLSearchParams(location.search);
        if (searchParams.get(LOGIN_NOTICE_PARAM) !== PASSWORD_CHANGED_NOTICE) {
            return;
        }

        message.success(t('my.edit.password_changed_relogin'));
        searchParams.delete(LOGIN_NOTICE_PARAM);
        const nextSearch = searchParams.toString();
        window.history.replaceState(
            window.history.state,
            '',
            `${location.pathname}${nextSearch ? `?${nextSearch}` : ''}${location.hash}`
        );
    }, [location.hash, location.pathname, location.search, t]);

    useEffect(() => {
        const queryRedirect = new URLSearchParams(location.search).get('redirect');
        const target = getSafeRedirect(queryRedirect);
        if (target?.href === `${window.location.origin}${queryRedirect}`) {
            sessionStorage.setItem('redirect', queryRedirect);
        }
    }, [location.search]);

    const navigateAfterLogin = useCallback(redirect => {
        const target = getSafeRedirect(redirect);

        sessionStorage.removeItem('redirect');
        replaceBrowserLocation(target?.href ?? DEFAULT_AFTER_LOGIN);
    }, []);

    const enter = useCallback(async (profile, redirect) => {
        localStorage.setItem('user', profile.user_name);
        user.setUser(profile);
        try {
            const configRes = await api.config.getConfig();
            if (configRes.status === 200) {
                configUtil.setConfig(configRes.data);
            }
        }
        catch {
            // The request interceptor has already shown the error message.
        }
        finally {
            navigateAfterLogin(redirect);
        }
    }, [navigateAfterLogin]);

    // Máy chủ danh tính đưa về đây: phiên đã mở sẵn, chỉ còn hỏi xem mình là ai. Địa chỉ quay về không mang theo
    // chỗ cần tới, nên lấy bản đã cất lúc đi.
    useEffect(() => {
        const result = takeCompanyResult();
        if (result === null) return;
        if (result !== 'ok') {
            showCompanyFailure(result, t);
            return;
        }
        api.auth.getPersonal().then(
            res => (res?.status === 200 ? enter(res.data, sessionStorage.getItem('redirect')) : showCompanyFailure('failed', t)),
            () => {
                // The request interceptor has already shown the error message.
            }
        );
    }, [enter, t]);

    const onFinish = useCallback(async value => {
        if (connectionBlocked) return;
        setRefused('');
        let res;
        try {
            res = await api.auth.login(value);
        }
        catch (error) {
            setRefused(error?.response?.data?.message ?? '');
            return;
        }
        if (res.status !== 200) {
            setRefused(res.message ?? '');
            return;
        }

        await enter(res.data, new URLSearchParams(location.search).get('redirect'));
    }, [connectionBlocked, enter, location.search]);

    const goToCompany = () => {
        // Không có chỗ cần tới thì bỏ bản cất từ lần trước, kẻo quay về lại bị đưa tới đó.
        if (!new URLSearchParams(location.search).has('redirect')) sessionStorage.removeItem('redirect');
        startCompanyLogin();
    };

    return (
        <div className={`${style.loginContainer} workbench-login`}>
            <main className={style.loginShell}>
                <section
                    className={style.brandPanel}
                    aria-label={t('login.brand_label')}
                >
                    <Brand large />
                    <div className={style.brandCopy}>
                        <p>{t('login.subtitle')}</p>
                    </div>
                </section>
                <Form
                    name="normal_login"
                    className={style.loginForm}
                    onFinish={onFinish}
                    onValuesChange={() => setRefused('')}
                    form={form}
                >
                    <div className={style.formTools}>
                        <LanguageToggle />
                    </div>
                    <header className={style.formHeader}>
                        <h1 className={style.title}>{t('login.title')}</h1>
                        <p>{t('login.form_hint')}</p>
                    </header>
                    {showConnectionStatus && <section className={style.connectionStatus}
                        role='status' aria-live='polite' aria-atomic='true'>
                        <h2>{t(`login.connection.${status}_title`)}</h2>
                        <p>{t(`login.connection.${status}_description`)}</p>
                        <Button htmlType='button' loading={retrying} onClick={retry}>
                            {t('login.connection.retry')}
                        </Button>
                        <small>{t('login.connection.auto_retry')}</small>
                    </section>}
                    <Form.Item
                        name="user_name"
                        rules={[{required: true, message: t('login.username_required')}]}
                    >
                        <Input
                            autoFocus
                            autoComplete='username'
                            disabled={connectionBlocked}
                            prefix={<UserOutlined className="site-form-item-icon" />}
                            aria-label={t('login.username')}
                            placeholder={t('login.username')}
                        />
                    </Form.Item>
                    <Form.Item
                        name="user_password"
                        rules={[{required: true, message: t('login.password_required')}]}
                    >
                        <Input.Password
                            autoComplete='current-password'
                            disabled={connectionBlocked}
                            prefix={<LockOutlined className="site-form-item-icon" />}
                            aria-label={t('login.password')}
                            placeholder={t('login.password')}
                        />
                    </Form.Item>

                    {refused && <Alert type='error' showIcon title={refused} description={t('login.forgot')} style={{marginBottom: 24}} />}
                    <Form.Item className={style.submitItem}>
                        <Button type="primary" htmlType="submit" block size='large'
                            disabled={connectionBlocked}>
                            {t('login.submit')}
                        </Button>
                    </Form.Item>
                    {configUtil.isCompanyLoginEnabled() && (
                        <>
                            <Divider plain>{t('admin.company.or')}</Divider>
                            <Button htmlType='button' block size='large' icon={<BankOutlined />}
                                disabled={connectionBlocked} onClick={goToCompany}>
                                {t('admin.company.login')}
                            </Button>
                        </>
                    )}
                </Form>
            </main>
        </div>
    );
};

export default Login;
