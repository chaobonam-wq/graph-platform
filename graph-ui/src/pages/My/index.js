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
import PageHeader from '../../components/PageHeader';
import {Alert, Avatar, Button, Form, Input, Space, Tag, Spin} from 'antd';
import {EditOutlined, LockOutlined, UserOutlined} from '@ant-design/icons';
import {useEffect, useRef, useState, useCallback} from 'react';
import {useTranslation} from 'react-i18next';
import style from './index.module.scss';
import EditLayer from './EditLayer';
import * as api from '../../api';
import * as rules from '../../utils/form/rules';
import {writeTime} from '../../utils/format/moment';
import * as user from '../../utils/auth/user';
import {useAuthContext} from '../../auth/AuthContext';
import CompanyAccount from './CompanyAccount';
import SessionSettings from './SessionSettings';
import Tokens from './Tokens';
import {
    clearPersistedAlgorithmFormsForUser,
} from '../../modules/algorithm/algorithmsForm/algorithmFormPersistence';

const PASSWORD_CHANGED_LOGIN_PATH = '/login?notice=credential-updated';

const My = () => {
    const {t} = useTranslation();
    const {context, identityEpoch} = useAuthContext();
    const [editLayerVisible, setEditLayerVisible] = useState(false);
    const [changePass, setChangePass] = useState(false);
    const [refresh, setRefresh] = useState(false);
    const [data, setData] = useState({});
    const [loading, setLoading] = useState(false);
    const [spinning, setSpinning] = useState(true);
    const [profileError, setProfileError] = useState(false);
    const profileRequest = useRef(null);
    const [form] = Form.useForm();
    const emptyValue = <span className={style.emptyValue}>{t('my.empty_value')}</span>;
    const displayValue = value => {
        if (Array.isArray(value)) {
            return value.length > 0 ? value.join(', ') : emptyValue;
        }
        if (value === null || value === undefined || String(value).trim() === '') {
            return emptyValue;
        }
        return value;
    };
    const profileName = data.user_nickname || data.user_name;
    const avatarText = profileName ? String(profileName).trim().charAt(0).toUpperCase() : '';
    const accessLabel = context && t(`my.level.${context.scopes?.all_graphspaces ? 'ADMIN'
        : context.scopes?.admin_graphspaces?.length > 0 ? 'SPACEADMIN' : 'USER'}`);
    const accountActions = context?.actions?.account ?? [];
    const canUpdateProfile = accountActions.includes('update');
    const canChangePassword = accountActions.includes('change_password');

    const handleForm = useCallback(async ({old_password, user_password}) => {
        setLoading(true);
        try {
            const res = await api.auth.updatePwd(data.user_name, old_password, user_password);
            if (res.status === 200) {
                user.beginLogoutTransition();
                sessionStorage.removeItem('redirect');
                clearPersistedAlgorithmFormsForUser();
                user.clearLogin();
                replaceBrowserLocation(PASSWORD_CHANGED_LOGIN_PATH);
                return;
            }
        }
        catch {
            // Request errors are owned by the API layer.
        }
        finally {
            setLoading(false);
        }
    }, [data.user_name]);

    const handleChange = useCallback(() => {
        setChangePass(true);
        form.resetFields();
    }, [form]);

    const handleShowLayer = useCallback(() => {
        setEditLayerVisible(true);
    }, []);

    const handleHideLayer = useCallback(() => {
        setEditLayerVisible(false);
    }, []);

    const handleRefresh = useCallback(() => {
        setRefresh(value => !value);
    }, []);

    const handleShowAccount = useCallback(() => {
        setChangePass(false);
    }, []);

    const loadProfile = useCallback(async () => {
        const token = Symbol('my-profile');
        profileRequest.current = token;
        setSpinning(true);
        setProfileError(false);
        setData({});
        try {
            const res = await api.auth.getPersonal({suppressBusinessErrorToast: true});
            if (profileRequest.current !== token) {
                return;
            }
            if (res?.status === 200) {
                setData(res.data);
                return;
            }
            setProfileError(true);
        }
        catch {
            if (profileRequest.current === token) {
                setProfileError(true);
            }
        }
        finally {
            if (profileRequest.current === token) {
                setSpinning(false);
            }
        }
    }, []);

    useEffect(() => {
        loadProfile();
        return () => {
            profileRequest.current = null;
        };
    }, [refresh, loadProfile, identityEpoch]);

    return (
        <>
            <PageHeader
                onBack={false}
                title={t('my.title')}
            />

            <div className={style.pageCanvas}>
                {profileError && (
                    <Alert
                        type='error'
                        showIcon
                        title={t('my.load.unavailable')}
                        action={(
                            <Button size='small' onClick={loadProfile}>
                                {t('my.load.retry')}
                            </Button>
                        )}
                    />
                )}
                <section
                    className={style.profileSurface}
                    data-testid='profile-surface'
                    aria-label={t('my.title')}
                >
                    <header className={style.profileHero}>
                        <Avatar
                            className={style.avatar}
                            size={64}
                            icon={!avatarText ? <UserOutlined /> : undefined}
                        >
                            {avatarText}
                        </Avatar>
                        <div className={style.identity}>
                            <h2>{displayValue(profileName)}</h2>
                            <p>{displayValue(data.user_name)}</p>
                            {accessLabel
                                ? <Tag color='processing'>{accessLabel}</Tag>
                                : !spinning && emptyValue}
                        </div>
                        {!changePass && (
                            <Space className={style.profileActions} wrap>
                                {canUpdateProfile && (
                                    <Button
                                        icon={<EditOutlined aria-hidden='true' />}
                                        onClick={handleShowLayer}
                                        disabled={spinning || profileError}
                                    >
                                        {t('common.action.edit')}
                                    </Button>
                                )}
                                {canChangePassword && (
                                    <Button
                                        icon={<LockOutlined aria-hidden='true' />}
                                        onClick={handleChange}
                                        disabled={spinning || profileError}
                                    >
                                        {t('my.edit.title')}
                                    </Button>
                                )}
                            </Space>
                        )}
                    </header>
                    <Form
                        className={style.form}
                        labelCol={{span: 7}}
                        initialValues={{user_name: data.user_name}}
                        form={form}
                        onFinish={handleForm}
                    >
                        {!profileError && changePass === false
                            ? (
                                <Spin spinning={spinning}>
                                    <dl className={style.detailGrid}>
                                        <div className={style.detailItem}>
                                            <dt>{t('my.col.id')}</dt>
                                            <dd>{displayValue(data.user_name)}</dd>
                                        </div>
                                        <div className={`${style.detailItem} ${style.detailWide}`}>
                                            <dt>{t('my.col.remark')}</dt>
                                            <dd>{displayValue(data.user_description)}</dd>
                                        </div>
                                        <div className={style.detailItem}>
                                            <dt>{t('my.col.create_time')}</dt>
                                            <dd>{displayValue(writeTime(data.user_create))}</dd>
                                        </div>
                                    </dl>
                                </Spin>
                            )
                            : !profileError ? (
                                <>
                                    <Form.Item label={t('my.col.name')} name='user_name'>
                                        <Input disabled />
                                    </Form.Item>
                                    <Form.Item
                                        label={t('my.edit.old_password')}
                                        name='old_password'
                                        rules={[rules.required()]}
                                    >
                                        <Input.Password
                                            autoComplete='new-password'
                                            placeholder={t('my.edit.old_password_placeholder')}
                                        />
                                    </Form.Item>
                                    <Form.Item
                                        label={t('my.edit.new_password')}
                                        name='user_password'
                                        rules={[rules.required(), {min: 8, message: t('admin.account.password_rule')}]}
                                    >
                                        <Input.Password placeholder={t('my.edit.new_password_placeholder')} />
                                    </Form.Item>
                                    <Form.Item
                                        label={t('my.edit.confirm_password')}
                                        name='repeat_password'
                                        dependencies={['user_password']}
                                        hasFeedback
                                        rules={[
                                            rules.required(),
                                            ({getFieldValue}) => ({
                                                validator(_, value) {
                                                    if (!value || getFieldValue('user_password') === value) {
                                                        return Promise.resolve();
                                                    }

                                                    return Promise.reject(new Error(t('my.edit.password_mismatch')));
                                                },
                                            }),
                                        ]}
                                    >
                                        <Input.Password placeholder={t('my.edit.confirm_password_placeholder')} />
                                    </Form.Item>
                                    <Form.Item wrapperCol={{offset: 7}}>
                                        <Space>
                                            <Button onClick={handleShowAccount}>{t('common.action.cancel')}</Button>
                                            <Button type='primary' htmlType='submit' loading={loading}>
                                                {t('common.action.confirm')}
                                            </Button>
                                        </Space>
                                    </Form.Item>
                                </>
                            ) : null}
                    </Form>
                </section>
                {!profileError && !spinning && <CompanyAccount key={`company-${identityEpoch}`} />}
                {!profileError && !spinning && <SessionSettings key={identityEpoch} />}
                {!profileError && !spinning && <Tokens key={`tokens-${identityEpoch}`} />}
            </div>

            <EditLayer
                visible={editLayerVisible}
                onCancel={handleHideLayer}
                data={data}
                refresh={handleRefresh}
            />
        </>
    );
};

export default My;
