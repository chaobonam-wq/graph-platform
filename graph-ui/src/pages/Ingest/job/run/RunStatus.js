import {Progress, Space, Tag, Tooltip} from 'antd';
import {useTranslation} from 'react-i18next';

const COLORS = {WAITING: 'default', RUNNING: 'processing', SUCCESS: 'success', FAILED: 'error', STOPPED: 'warning'};

/** Tình trạng của một lần chạy, kèm phần trăm nếu biết. */
const RunStatus = ({run}) => {
    const {t} = useTranslation();
    if (!run) return <Tag>{t('ingest.run.never')}</Tag>;
    return (
        <Space>
            <Tooltip title={run.message}>
                {run.status === 'SUCCESS' && run.rows_failed > 0
                    ? <Tag color='warning'>{t('ingest.run.partly')}</Tag>
                    : <Tag color={COLORS[run.status]}>{t(`ingest.run.status.${run.status}`)}</Tag>}
            </Tooltip>
            {run.status === 'RUNNING' && run.progress > 0 && <Progress size='small' percent={run.progress} style={{width: 120, margin: 0}} />}
        </Space>
    );
};

export default RunStatus;
