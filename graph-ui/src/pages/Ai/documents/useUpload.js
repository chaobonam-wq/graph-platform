import {useCallback, useState} from 'react';
import {message, Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';

/** Tải từng file lên. File trùng tên thì hỏi có thay file cũ không. {@code sent} là đã có file nào lên tới nơi chưa. */
const useUpload = (space, graph, after) => {
    const {t} = useTranslation();
    const [busy, setBusy] = useState(0);
    const [sent, setSent] = useState(false);

    const send = useCallback(async (file, replace) => {
        setBusy(count => count + 1);
        try {
            const answer = await api.ai.uploadDocument(space, graph, file, replace);
            if (answer?.status === 200) {
                message.success(t('ai.document.uploaded', {name: file.name}));
                setSent(true);
                after();
            }
            else if (answer?.status === 409 && !replace) {
                Modal.confirm({
                    title: t('ai.document.replace_title', {name: file.name}),
                    content: t('ai.document.replace_note'),
                    okText: t('ai.document.replace'),
                    onOk: () => send(file, true),
                });
            }
            else {
                message.error(`${file.name}: ${answer?.message || t('common.msg.load_failed')}`);
            }
        }
        catch (failure) {
            message.error(`${file.name}: ${failure.message}`);
        }
        finally {
            setBusy(count => count - 1);
        }
    }, [after, graph, space, t]);

    return {upload: useCallback(file => send(file, false), [send]), busy, sent};
};

export default useUpload;
