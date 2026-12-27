/** Một cột của file dùng để làm gì: thông tin, quan hệ, hay bỏ qua. Kèm điều máy thấy trong dữ liệu để người dùng dễ quyết định. */

import {AutoComplete, Button, Input, Select} from 'antd';
import {BulbOutlined, SwapOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {sentence} from './picture';
import c from '../index.module.scss';

const TYPES = ['TEXT', 'LONG', 'DOUBLE', 'DATE', 'BOOLEAN'];

const Relation = ({column, use, plan, rows, kinds, onChange}) => {
    const {t} = useTranslation();
    return (
        <>
            <Input
                aria-label={t('ingest.quick.relation_of', {column})}
                value={use.relation}
                onChange={event => onChange({relation: event.target.value})}
            />
            <span>{use.inward ? '←' : '→'}</span>
            <AutoComplete
                aria-label={t('ingest.quick.target_of', {column})}
                value={use.to}
                options={kinds}
                onChange={to => onChange({to})}
            />
            <Button
                type='text'
                icon={<SwapOutlined />}
                aria-label={t('ingest.quick.turn_of', {column})}
                title={t('ingest.quick.turn')}
                onClick={() => onChange({inward: !use.inward})}
            />
            <span className={c.example}>{t('ingest.quick.reads', {sentence: sentence(plan, column, rows)})}</span>
        </>
    );
};

/** @param hint kết quả của hint trong plan.js, null nếu không có gì đáng nói */
const ColumnUse = ({column, plan, rows, kinds, hint, onChange}) => {
    const {t} = useTranslation();
    if (column === plan.key) return <span className={c.type}>{t('ingest.quick.is_key')}</span>;
    const use = plan.columns[column];
    return (
        <div className={c.use}>
            <Select
                aria-label={t('ingest.quick.use_of', {column})}
                value={use.use}
                onChange={chosen => onChange({use: chosen})}
                options={['info', 'link', 'skip'].map(value => ({value, label: t(`ingest.quick.uses.${value}`)}))}
            />
            {use.use === 'info' && (
                <Select
                    aria-label={t('ingest.quick.type_of', {column})}
                    value={use.type}
                    onChange={type => onChange({type})}
                    options={TYPES.map(value => ({value, label: t(`ingest.quick.types.${value}`)}))}
                />
            )}
            {use.use === 'link' && <Relation column={column} use={use} plan={plan} rows={rows} kinds={kinds} onChange={onChange} />}
            {hint && (
                <span className={c.example}>
                    <BulbOutlined /> {t(`ingest.quick.hints.${hint.code}`, hint)}
                    <Button type='link' size='small' aria-label={t('ingest.quick.split_of', {column})} onClick={() => onChange({use: 'link'})}>
                        {t('ingest.quick.split')}
                    </Button>
                </span>
            )}
        </div>
    );
};

export default ColumnUse;
