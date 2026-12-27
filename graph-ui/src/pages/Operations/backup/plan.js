import {writeTime} from '../../../utils/format/moment';

const TIME = /^0 (\d{1,2}) (\d{1,2}) \* \* (\*|[A-Z]{3}|[0-7])$/;
export const DAYS = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'];

/** Đọc lịch cron thành những gì chọn được trên màn hình. Lịch viết kiểu khác thì để nguyên cho người dùng tự sửa. */
export const readPlan = cron => {
    if (!cron) return {kind: 'none', time: '02:00', day: 'SUN', cron: ''};
    const [, minute, hour, day] = TIME.exec(cron) ?? [];
    const known = day === '*' || DAYS.includes(day);
    if (!known) return {kind: 'custom', time: '02:00', day: 'SUN', cron};
    return {kind: day === '*' ? 'daily' : 'weekly', time: `${hour.padStart(2, '0')}:${minute.padStart(2, '0')}`, day: day === '*' ? 'SUN' : day, cron};
};

/** Lịch viết thành một câu, để không phải mở ra mới biết đồ thị này có được tự sao lưu không. */
export const describePlan = (plan, t) => {
    if (!plan) return '';
    const {kind, time, day, cron} = readPlan(plan.cron);
    if (kind === 'none') return t('admin.plan.line.none');
    const weekday = t(`admin.plan.days.${day}`);
    const line = t(`admin.plan.line.${kind}`, {time, cron, day: weekday, keep: plan.keep});
    return `${line} ${t('admin.plan.next', {time: writeTime(plan.next_at)})}.`;
};

export const writePlan = ({kind, time, day, cron}) => {
    if (kind === 'custom') return cron;
    const [hour, minute] = time.split(':').map(Number);
    return `0 ${minute} ${hour} * * ${kind === 'weekly' ? day : '*'}`;
};
