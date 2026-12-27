import {Alert, Button} from 'antd';
import {useTranslation} from 'react-i18next';

/**
 * Báo không tải được dữ liệu và cho bấm thử lại. Máy chủ có nói lý do thì nói đúng lý do đó. Thiếu quyền thì thử lại cũng vậy,
 * nên không mời.
 *
 * @param load kết quả của useLoad
 */
const LoadFailed = ({load: {failed, denied, reason, reload}, ...rest}) => {
    const {t} = useTranslation();
    if (!failed) return null;
    return (
        <Alert
            type={denied ? 'warning' : 'error'}
            showIcon
            title={reason || t('common.msg.load_failed')}
            action={!denied && <Button size='small' onClick={reload}>{t('admin.retry')}</Button>}
            {...rest}
        />
    );
};

export default LoadFailed;
