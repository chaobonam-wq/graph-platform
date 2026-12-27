/** Bật, tắt việc gửi mỗi lần đổi đỉnh, cạnh của một đồ thị ra Kafka, và xem đang gửi tới đâu. */

import {useCallback, useEffect, useState} from 'react';
import {Alert, Descriptions, message, Modal, Radio, Skeleton, Space, Typography} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import {writeTime} from '../../../utils/format/moment';

const EVERY = 3_000;

const ChangesForm = ({space, graph, onClose}) => {
    const {t} = useTranslation();
    const [chosen, setChosen] = useState(null);
    const [saving, setSaving] = useState(false);
    const load = useCallback(() => api.ingest.getChanges(space, graph), [graph, space]);
    const state = useLoad(load);
    const {data, reload} = state;
    const mode = chosen ?? data?.changes;
    const on = data && data.changes !== 'OFF';

    useEffect(() => {
        const timer = window.setInterval(reload, EVERY);
        return () => window.clearInterval(timer);
    }, [reload]);

    const save = async () => {
        setSaving(true);
        try {
            const answer = await api.ingest.saveChanges(space, graph, mode);
            if (answer?.status !== 200) return;
            message.success(t('common.msg.success'));
            onClose();
        }
        finally {
            setSaving(false);
        }
    };

    return (
        <Modal
            open
            title={t('ingest.changes.title', {graph})}
            okText={t('common.action.save')}
            okButtonProps={{disabled: !data || mode === data.changes}}
            confirmLoading={saving}
            onOk={save}
            onCancel={onClose}
        >
            <LoadFailed load={state} />
            {!data && !state.failed && <Skeleton active />}
            {data && (
                <Space orientation='vertical' size='middle' style={{width: '100%'}}>
                    {!data.ready && <Alert type='info' showIcon title={t('ingest.changes.not_ready')} description={t('ingest.changes.not_ready_note')} />}
                    {data.error && <Alert type='error' showIcon title={t('ingest.changes.failing')} description={data.error} />}
                    <Radio.Group value={mode} onChange={event => setChosen(event.target.value)}>
                        <Space orientation='vertical'>
                            {['OFF', 'IDS', 'FULL'].map(value => (
                                <Radio key={value} value={value} disabled={!data.ready && value !== 'OFF'}>
                                    {t(`ingest.changes.modes.${value}`)}
                                    <br />
                                    <Typography.Text type='secondary'>{t(`ingest.changes.notes.${value}`)}</Typography.Text>
                                </Radio>
                            ))}
                        </Space>
                    </Radio.Group>
                    {mode === 'OFF' && data.waiting > 0 && <Alert type='warning' showIcon title={t('ingest.changes.lost', {count: data.waiting})} />}
                    {data.ready && (
                        <Descriptions
                            size='small'
                            column={1}
                            bordered
                            items={[
                                {key: 'topic', label: t('ingest.changes.topic'), children: <Typography.Text copyable>{data.topic}</Typography.Text>},
                                on && {key: 'waiting', label: t('ingest.changes.waiting'), children: data.waiting},
                                on && {key: 'sent_at', label: t('ingest.changes.sent_at'), children: writeTime(data.sent_at) ?? t('ingest.changes.never')},
                            ].filter(Boolean)}
                        />
                    )}
                </Space>
            )}
        </Modal>
    );
};

export default ChangesForm;
