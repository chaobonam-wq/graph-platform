import {Alert} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import {useAuthContext} from '../../auth/AuthContext';
import c from './index.module.scss';

/**
 * Nói vì sao chưa dùng được AI, và chỉ chỗ sửa cho người sửa được.
 *
 * @param state tình trạng của một mô hình: {available, reason}
 */
const Notice = ({state}) => {
    const {t} = useTranslation();
    const {hasCapability} = useAuthContext();
    if (!state || state.available) return null;
    return (
        <Alert
            type='info'
            showIcon
            className={c.notice}
            title={state.reason}
            action={hasCapability('model_settings_manage') && <Link to='/settings/ai'>{t('ai.open_settings')}</Link>}
        />
    );
};

export default Notice;
