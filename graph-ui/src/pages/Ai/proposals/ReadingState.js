import {Progress, Space, Tag, Tooltip} from 'antd';
import {useTranslation} from 'react-i18next';

const COLORS = {READING: 'processing', READY: 'success', STOPPED: 'warning'};

/** AI đã đọc văn bản tới đâu. */
const ReadingState = ({proposal: {status, message, done, total}}) => {
    const {t} = useTranslation();
    return (
        <Space>
            <Tooltip title={message}><Tag color={COLORS[status]}>{t(`ai.proposal.reading.${status}`)}</Tag></Tooltip>
            {status === 'READING' && total > 0 && <Progress size='small' percent={Math.round(done * 100 / total)} style={{width: 110, margin: 0}} />}
        </Space>
    );
};

export default ReadingState;
