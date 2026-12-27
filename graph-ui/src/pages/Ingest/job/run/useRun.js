import {useCallback} from 'react';
import {Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../../api';

/** Chạy, dừng và xóa một việc nhập. Xong thì gọi {@code after}. */
const useRun = (space, graph, after) => {
    const {t} = useTranslation();
    const call = useCallback(async asked => {
        const answer = await asked;
        if (answer?.status === 200) after();
        return answer?.status === 200;
    }, [after]);
    return {
        start: useCallback((job, resume = false) => call(api.ingest.runImport(space, graph, job.id, resume)), [call, graph, space]),
        stop: useCallback(job => call(api.ingest.stopImport(space, graph, job.id)), [call, graph, space]),
        remove: useCallback((job, removed) => Modal.confirm({
            title: t('ingest.job.delete_title', {name: job.name}),
            content: t('ingest.job.delete_note'),
            okText: t('common.action.delete'),
            okButtonProps: {danger: true},
            onOk: async () => {
                if (await call(api.ingest.deleteImport(space, graph, job.id))) removed?.();
            },
        }), [call, graph, space, t]),
    };
};

export default useRun;
