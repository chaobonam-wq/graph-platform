/**
 * Đăng nhập bằng tài khoản công ty (OpenID Connect).
 *
 * Trình duyệt rời trang này sang máy chủ danh tính rồi được đưa về kèm ?company=<kết quả>, nên ở đây chỉ có hai việc:
 * bắt đầu đi, và đọc kết quả lúc quay về.
 */

import {message} from 'antd';
import {assignBrowserLocation} from '../navigation/browserNavigation';
import {API_BASE} from '../../api/http/base';

const START = `${API_BASE}/auth/oidc/start/company`;
const RESULT = 'company';

/** Những kết quả có câu giải thích riêng. Địa chỉ ai cũng gõ được, nên mã lạ chỉ hiện câu chung. */
const FAILURES = ['failed', 'session_expired', 'no_account', 'name_taken', 'bad_name', 'disabled', 'used', 'already_linked'];

const startCompanyLogin = () => assignBrowserLocation(START);
const startCompanyLink = () => assignBrowserLocation(`${START}?link=true`);

/** Đọc kết quả rồi xóa nó khỏi thanh địa chỉ, để tải lại trang không báo thêm lần nữa. */
const takeCompanyResult = () => {
    const url = new URL(window.location.href);
    const result = url.searchParams.get(RESULT);
    if (result === null) return null;
    url.searchParams.delete(RESULT);
    window.history.replaceState(window.history.state, '', `${url.pathname}${url.search}${url.hash}`);
    return result;
};

const showCompanyFailure = (result, t) => {
    message.error(t(`admin.company.result.${FAILURES.includes(result) ? result : 'failed'}`), 8);
};

export {startCompanyLogin, startCompanyLink, takeCompanyResult, showCompanyFailure};
