import {Button} from 'antd';
import {useTranslation} from 'react-i18next';
import c from './index.module.scss';

/**
 * Thanh hiện trên bảng khi có dòng được chọn: đã chọn mấy dòng, làm gì với chúng.
 *
 * @param chosen kết quả của customHook/ui/useChosen
 * @param children các nút áp dụng cho mọi dòng đã chọn
 */
const SelectedRows = ({chosen, children}) => {
    const {t} = useTranslation();
    if (chosen.rows.length === 0) return null;
    return (
        <fieldset className={c.bar} disabled={chosen.busy} aria-busy={chosen.busy}>
            <span role='status'>{t(chosen.busy ? 'common.chosen.working' : 'common.chosen.count', {count: chosen.rows.length})}</span>
            {children}
            <Button type='link' onClick={chosen.clear}>{t('common.chosen.clear')}</Button>
        </fieldset>
    );
};

export default SelectedRows;
