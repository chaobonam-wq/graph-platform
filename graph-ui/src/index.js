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

import ReactDOM from 'react-dom/client';
import {BrowserRouter} from 'react-router-dom';
import {App as AntApp, ConfigProvider} from 'antd';
import {useTranslation} from 'react-i18next';
import dayjs from 'dayjs';
import 'dayjs/locale/vi';
import '@fontsource/be-vietnam-pro/vietnamese-400.css';
import '@fontsource/be-vietnam-pro/vietnamese-500.css';
import '@fontsource/be-vietnam-pro/vietnamese-600.css';
import '@fontsource/be-vietnam-pro/vietnamese-700.css';
import '@fontsource/be-vietnam-pro/latin-400.css';
import '@fontsource/be-vietnam-pro/latin-500.css';
import '@fontsource/be-vietnam-pro/latin-600.css';
import '@fontsource/be-vietnam-pro/latin-700.css';
import 'antd/dist/reset.css';
import {useEffect} from 'react';
import './index.css';
import App from './App';
import viVN from 'antd/locale/vi_VN';
import enUS from 'antd/locale/en_US';
import theme from './styles/theme';
import enterSubmits from './utils/form/enterSubmits';
import './i18n';

// Ô chọn ngày của antd mặc định viết 2026-12-24, còn mọi chỗ khác trên màn hình viết 24/12/2026.
const VIETNAMESE = {...viVN, DatePicker: {...viVN.DatePicker, lang: {...viVN.DatePicker.lang, fieldDateFormat: 'DD/MM/YYYY'}}};

const LocalizedApp = () => {
    const {i18n} = useTranslation();
    const locale = i18n.language === 'vi-VN' ? VIETNAMESE : enUS;
    useEffect(() => {
        dayjs.locale(i18n.language === 'vi-VN' ? 'vi' : 'en');
    }, [i18n.language]);
    // Hộp xác nhận mở bằng Modal.confirm nằm ngoài cây này, nên phải được bọc riêng thì mới cùng màu và cùng ngôn ngữ.
    ConfigProvider.config({holderRender: children => <ConfigProvider locale={locale} theme={theme}>{children}</ConfigProvider>});
    return (
        <ConfigProvider locale={locale} theme={theme}>
            <AntApp>
                <App />
            </AntApp>
        </ConfigProvider>
    );
};

// Nâng cấp máy chủ xong thì tab đang mở vẫn đòi file của bản cũ: tải lại trang một lần là có bản mới.
window.addEventListener('vite:preloadError', event => {
    const last = Number(sessionStorage.getItem('reloaded_at'));
    if (Date.now() - last > 60_000) {
        event.preventDefault();
        sessionStorage.setItem('reloaded_at', String(Date.now()));
        window.location.reload();
    }
});

document.addEventListener('keydown', enterSubmits);

const root = ReactDOM.createRoot(document.getElementById('root'));

root.render(
    <BrowserRouter>
        <LocalizedApp />
    </BrowserRouter>
);
