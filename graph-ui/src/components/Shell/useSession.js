import {useCallback, useEffect} from 'react';
import {message} from 'antd';
import {useTranslation} from 'react-i18next';
import {useLocation} from 'react-router-dom';
import * as api from '../../api';
import {clearPersistedAlgorithmFormsForUser} from '../../modules/algorithm/algorithmsForm/algorithmFormPersistence';
import {assignBrowserLocation, replaceBrowserLocation} from '../../utils/navigation/browserNavigation';
import {isAuthEnabled} from '../../utils/config/config';
import {beginLogoutTransition, clearLogin, endLogoutTransition, getUser, isLogoutTransition} from '../../utils/auth/user';

const forget = () => {
    clearPersistedAlgorithmFormsForUser();
    clearLogin();
};

/** Mã lỗi có thể nằm ở nhiều chỗ, tùy lỗi do mạng, do máy chủ hay do bộ chặn của axios báo ra. */
const isExpired = failure => [failure?.status, failure?.data?.status, failure?.response?.status, failure?.response?.data?.status].includes(401);

/**
 * Phiên đăng nhập của người đang dùng. Phiên đã hết thì đưa về trang đăng nhập, đăng nhập lại xong thì về đúng chỗ đang xem.
 *
 * @returns {{person, logout}} `person` là undefined khi máy chủ không bắt đăng nhập
 */
const useSession = () => {
    const {t} = useTranslation();
    const {pathname, search, hash} = useLocation();
    const person = getUser();
    const id = person?.id;

    const signInAgain = useCallback(() => {
        const here = `${pathname}${search}${hash}`;
        forget();
        sessionStorage.setItem('redirect', here);
        assignBrowserLocation(`/login?redirect=${encodeURIComponent(here)}`);
    }, [hash, pathname, search]);

    useEffect(() => {
        if (isAuthEnabled() && !id) {
            if (!isLogoutTransition()) signInAgain();
            return undefined;
        }
        let here = true;
        api.auth.status().then(answer => {
            if (here && answer.status === 401 && !isLogoutTransition()) signInAgain();
        }).catch(() => {
            // Lỗi mạng thì phần gửi yêu cầu đã báo rồi.
        });
        return () => {
            here = false;
        };
    }, [id, signInAgain]);

    const logout = useCallback(async () => {
        beginLogoutTransition();
        try {
            const answer = await api.auth.logout();
            if (answer.status !== 200) {
                endLogoutTransition();
                return;
            }
        }
        catch (failure) {
            // Phiên đã hết từ trước: phần gửi yêu cầu đang tự đưa về trang đăng nhập.
            if (!isExpired(failure)) endLogoutTransition();
            return;
        }
        sessionStorage.removeItem('redirect');
        forget();
        message.success(t('Topbar.exit.success'));
        replaceBrowserLocation('/login');
    }, [t]);

    return {person: isAuthEnabled() && id ? person : undefined, logout};
};

export default useSession;
