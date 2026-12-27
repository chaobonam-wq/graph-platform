import {useCallback, useEffect, useMemo} from 'react';
import {Select} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../api';
import {useAuthContext} from '../../auth/AuthContext';
import useLoad from '../../customHook/request/useLoad';
import {byLabel} from '../../utils/query/search';

/**
 * Chọn một không gian. Chưa chọn gì thì tự chọn không gian đầu tiên.
 *
 * @param labelled ghi thêm chữ "Không gian" ở trước
 * @param every hiện mọi không gian mình vào được, không chỉ những không gian mình quản trị
 */
const SpaceSelect = ({value, onChange, labelled = false, every = false}) => {
    const {t} = useTranslation();
    const {context} = useAuthContext();
    const load = useCallback(() => api.manage.getGraphSpaceList({page_size: -1}), []);
    const {data, loading} = useLoad(load);
    const scopes = context?.scopes;
    const options = useMemo(() => (data?.records ?? [])
        .filter(space => every || scopes?.all_graphspaces || scopes?.admin_graphspaces?.includes(space.name))
        .map(space => ({value: space.name, label: space.nickname || space.name})), [data, every, scopes]);

    useEffect(() => {
        if (!value && options.length > 0) onChange(options[0].value);
    }, [onChange, options, value]);

    // Chỉ có một không gian thì không có gì để chọn.
    if (options.length === 1 && value === options[0].value) return null;
    const select = (
        <Select
            showSearch={byLabel}
            aria-label={t('admin.space')}
            style={{minWidth: 220}}
            value={value || undefined}
            options={options}
            loading={loading}
            onChange={onChange}
        />
    );
    return labelled ? <><span>{t('admin.space')}</span>{select}</> : select;
};

export default SpaceSelect;
