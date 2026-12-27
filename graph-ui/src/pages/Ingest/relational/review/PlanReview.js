/** Xem lại phương án dựng: mỗi bảng thành gì, hình cấu trúc, chỗ nào chưa ổn, rồi bấm dựng. Dùng chung cho cơ sở dữ liệu và bộ file. */

import {useMemo} from 'react';
import {Alert, Button} from 'antd';
import {useTranslation} from 'react-i18next';
import GraphPicture from '../../../../components/GraphPicture';
import {colorSchemas} from '../../../Meta/common/config';
import page from '../../index.module.scss';
import {picture, problems, suggestionsOf} from '../plan';
import Step from '../Step';
import PlanTable from './PlanTable';
import c from '../index.module.scss';

/** Máy thấy những cột khớp nhau nhưng không tự nối: file không khai báo quan hệ, nên người dùng quyết định. */
const Suggestions = ({plan, busy, onAccept}) => {
    const {t} = useTranslation();
    const count = plan.tables.flatMap(suggestionsOf).length;
    if (count === 0) return null;
    return (
        <Alert
            type='info'
            showIcon
            className={c.problem}
            title={t('ingest.files.suggestions', {count})}
            description={t('ingest.files.suggestions_note')}
            action={<Button type='primary' loading={busy} onClick={onAccept}>{t('ingest.files.accept', {count})}</Button>}
        />
    );
};

/**
 * @param titles tên của hai phần: sửa phương án, xem hình
 * @param onKey chỉ có khi nguồn không khai báo khóa nên người dùng chọn lại được
 * @param onAccept dùng hết các gợi ý; chỉ có khi nguồn không khai báo quan hệ
 * @param busy việc đang chạy: 'build' hay 'propose'
 */
const PlanReview = ({plan, titles, onChange, onKey, onAccept, busy, onBuild}) => {
    const {t} = useTranslation();
    const wrong = useMemo(() => problems(plan), [plan]);
    const drawn = useMemo(() => picture(plan), [plan]);
    // Chỉ đổi tên thì giữ nguyên chỗ các đỉnh, thêm bớt đỉnh hay cạnh mới xếp lại.
    const shape = JSON.stringify([drawn.vertices.map(({id}) => id), drawn.edges.map(({source, target}) => [source, target])]);
    const looks = useMemo(() => ({
        vertices: drawn.vertices.map(({label}, at) => (
            {name: label, style: {color: colorSchemas[at % colorSchemas.length], display_fields: ['tên'], size: 'HUGE'}}
        )),
        edges: [...new Set(drawn.edges.map(({label}) => label))].map(name => ({name, style: {with_arrow: true}})),
    }), [drawn]);
    return (
        <>
            <Step title={titles.plan}>
                {onAccept && <Suggestions plan={plan} busy={busy === 'propose'} onAccept={onAccept} />}
                <p className={page.note}>{t('ingest.database.plan_note')}</p>
                <PlanTable plan={plan} onChange={onChange} onKey={onKey} />
            </Step>
            <section className={page.section}>
                <h3>{titles.look}</h3>
                <GraphPicture tall id={shape} graph={drawn} labels={looks} />
            </section>
            {wrong.map(({code, ...values}) => (
                <Alert
                    key={`${code} ${JSON.stringify(values)}`}
                    type='warning'
                    showIcon
                    className={c.problem}
                    title={t(`ingest.database.problems.${code}`, values)}
                />
            ))}
            <div className={page.actions}>
                <Button type='primary' size='large' loading={busy === 'build'} disabled={wrong.length > 0} onClick={onBuild}>
                    {t('ingest.database.build')}
                </Button>
            </div>
        </>
    );
};

export default PlanReview;
