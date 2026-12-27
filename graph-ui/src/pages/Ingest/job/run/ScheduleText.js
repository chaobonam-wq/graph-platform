import {Tag} from 'antd';
import {useTranslation} from 'react-i18next';
import {readSchedule} from '../mapping';

/** Khi nào thì việc này chạy, viết thành một câu ngắn. */
const ScheduleText = ({job}) => {
    const {t} = useTranslation();
    const {kind, time, day, cron} = readSchedule(job);
    if (kind === 'none' || kind === 'live') return t(`ingest.schedule.${kind}`);
    const text = kind === 'custom' ? cron : `${t(`admin.plan.${kind}`)}, ${kind === 'weekly' ? `${t(`admin.plan.days.${day}`)}, ` : ''}${time}`;
    return <>{text} {!job.enabled && <Tag>{t('ingest.schedule.off')}</Tag>}</>;
};

export default ScheduleText;
