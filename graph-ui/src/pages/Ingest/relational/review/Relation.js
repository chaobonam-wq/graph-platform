/** Một mối nối sang bảng khác: có thành quan hệ không, gọi là gì, đi chiều nào. */

import {Button, Checkbox, Input} from 'antd';
import {SwapOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {readable} from '../../../../utils/graph/vertexText';
import {subjectOf, targetLabel} from '../plan';
import c from '../index.module.scss';

/** Vì sao máy gợi ý mối nối này. Chỉ nêu số đếm được, còn có đúng là quan hệ hay không thì người dùng mới biết. */
const Evidence = ({link}) => {
    const {t, i18n: {language}} = useTranslation();
    const {matched, checked, partial} = link.evidence;
    const values = {
        matched: matched.toLocaleString(language),
        checked: checked.toLocaleString(language),
        table: readable(link.table),
    };
    return <small>{t(partial ? 'ingest.files.evidence_partial' : 'ingest.files.evidence', values)}</small>;
};

const Relation = ({plan, table, link, onChange}) => {
    const {t} = useTranslation();
    const column = link.columns.join(', ');
    const mine = readable(subjectOf(plan, table) ?? '');
    const reachable = targetLabel(plan, link) !== undefined;
    const other = readable(targetLabel(plan, link) ?? link.table);
    const on = link.use && reachable;
    const [from, to] = link.inward ? [other, mine] : [mine, other];
    return (
        <div className={c.relation}>
            <Checkbox checked={on} disabled={!reachable} onChange={event => onChange({use: event.target.checked})}>
                {column} → {other}
            </Checkbox>
            {on && (
                <>
                    <span>{from}</span>
                    <Input
                        aria-label={t('ingest.database.relation_of', {column})}
                        value={link.label}
                        onChange={event => onChange({label: event.target.value})}
                    />
                    <span>{to}</span>
                    <Button
                        type='text'
                        icon={<SwapOutlined />}
                        aria-label={t('ingest.quick.turn_of', {column})}
                        title={t('ingest.quick.turn')}
                        onClick={() => onChange({inward: !link.inward})}
                    />
                    <small>{t('ingest.quick.reads', {sentence: `${from} ${readable(link.label)} ${to}`})}</small>
                </>
            )}
            {link.evidence && <Evidence link={link} />}
            {!link.use && !link.evidence && <small>{t('ingest.database.kept_as_info')}</small>}
            {link.use && !on && <small>{t('ingest.database.target_skipped', {table: link.table})}</small>}
        </div>
    );
};

export default Relation;
