/** Phần mở ra dưới mỗi bảng: quan hệ, các cột giữ lại, cột tên gọi, cột khóa. */

import {Button, Checkbox, Form, Select, Tag} from 'antd';
import {SwapOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {byLabel} from '../../../../utils/query/search';
import {readable} from '../../../../utils/graph/vertexText';
import {infoOf, linksOf, relationsOf, targetLabel} from '../plan';
import AddRelation from './AddRelation';
import KeyChoice from './KeyChoice';
import Notes from './Notes';
import Relation from './Relation';
import c from '../index.module.scss';

/** Mỗi dòng là một quan hệ: nó nối hai bảng nào, đi chiều nào. */
const EdgeEnds = ({plan, table, onChange}) => {
    const {t} = useTranslation();
    const ends = linksOf(plan, table).map(link => readable(targetLabel(plan, link)));
    const used = table.links.flatMap((link, at) => (link.use ? [at] : []));
    const choose = picked => onChange({links: table.links.map((link, at) => ({...link, use: picked.includes(at)}))});
    return (
        <>
            {ends.length === 2 && (
                <Form.Item label={t('ingest.database.direction')}>
                    <Button icon={<SwapOutlined />} onClick={() => onChange({links: [...table.links].reverse()})}>{t('ingest.quick.turn')}</Button>
                    <small className={c.reads}>{t('ingest.quick.reads', {sentence: `${ends[0]} ${readable(table.label)} ${ends[1]}`})}</small>
                </Form.Item>
            )}
            {(table.links.length > 2 || used.length !== 2) && (
                <Form.Item label={t('ingest.database.ends')}>
                    <Checkbox.Group
                        value={used}
                        options={table.links.map((link, at) => ({value: at, label: `${link.columns.join(', ')} → ${readable(link.table)}`}))}
                        onChange={choose}
                    />
                </Form.Item>
            )}
        </>
    );
};

const Relations = ({plan, table, onChange}) => {
    const {t} = useTranslation();
    const change = (link, more) => onChange({links: table.links.map(one => (one === link ? {...one, ...more} : one))});
    return (
        <Form.Item label={t('ingest.database.relations')}>
            {table.use !== 'EDGE' && relationsOf(table).map(link => (
                <Relation key={link.columns.join(' ')} plan={plan} table={table} link={link} onChange={more => change(link, more)} />
            ))}
            <AddRelation plan={plan} table={table} onAdd={link => onChange({links: [...table.links, link]})} />
        </Form.Item>
    );
};

const Columns = ({table, info, onChange}) => {
    const {t} = useTranslation();
    const choose = columns => onChange({
        fields: table.fields.map(field => (info.includes(field) ? {...field, use: field.key || columns.includes(field.column)} : field)),
    });
    return (
        <Form.Item label={t('ingest.database.info')} extra={info.some(({key}) => key) ? t('ingest.database.key_note') : undefined}>
            <Checkbox.Group
                value={info.filter(({use, key}) => use || key).map(({column}) => column)}
                options={info.map(({column, key}) => ({
                    value: column, label: key ? <>{column} <Tag>{t('ingest.database.key')}</Tag></> : column, disabled: key,
                }))}
                onChange={choose}
            />
        </Form.Item>
    );
};

const DisplayColumn = ({table, info, onChange}) => {
    const {t} = useTranslation();
    return (
        <Form.Item label={t('ingest.quick.display')} extra={t('ingest.quick.display_note')} className={c.display}>
            <Select
                showSearch={byLabel}
                allowClear
                aria-label={t('ingest.quick.display')}
                placeholder={t('ingest.database.by_key')}
                value={table.display ?? undefined}
                options={info.filter(({use, key}) => use && !key).map(({column}) => ({value: column, label: column}))}
                onChange={(display = null) => onChange({display})}
            />
        </Form.Item>
    );
};

/** @param onKey chỉ có khi nguồn không khai báo khóa nên người dùng tự chọn được */
const TableDetails = ({plan, table, onChange, onKey}) => {
    const info = infoOf(plan, table);
    const imported = table.use !== 'SKIP';
    return (
        <Form layout='vertical' component='div' className={c.details}>
            {imported && <Notes notes={table.notes} />}
            {table.use === 'EDGE' && <EdgeEnds plan={plan} table={table} onChange={onChange} />}
            <Relations plan={plan} table={table} onChange={onChange} />
            {imported && info.length > 0 && <Columns table={table} info={info} onChange={onChange} />}
            {table.use === 'VERTEX' && <DisplayColumn table={table} info={info} onChange={onChange} />}
            {onKey && <KeyChoice table={table} onKey={onKey} />}
        </Form>
    );
};

export default TableDetails;
