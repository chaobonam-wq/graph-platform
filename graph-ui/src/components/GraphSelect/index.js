import {useCallback} from 'react';
import {Select} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../api';
import useLoad from '../../customHook/request/useLoad';
import {byLabel} from '../../utils/query/search';

/** Chọn một đồ thị trong không gian đang chọn. */
const GraphSelect = ({space, value, onChange, ...rest}) => {
    const {t} = useTranslation();
    const load = useCallback(() => (space ? api.manage.getGraphList(space, {page_size: -1}) : null), [space]);
    const {data, loading} = useLoad(load);

    return (
        <Select
            showSearch={byLabel}
            style={{minWidth: 220}}
            aria-label={t('admin.role.graph')}
            value={value || undefined}
            loading={loading}
            options={(data?.records ?? []).map(one => ({value: one.name, label: one.nickname || one.name}))}
            onChange={onChange}
            {...rest}
        />
    );
};

export default GraphSelect;
