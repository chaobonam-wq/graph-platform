/** Mỗi bảng của cơ sở dữ liệu, hay mỗi file của bộ file, sẽ thành gì, xem và sửa được. */

import {Input, Select, Table, Tag} from 'antd';
import {WarningOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {readable} from '../../../../utils/graph/vertexText';
import {changeTable, infoOf, linksOf, nameOf, relationsOf, subjectOf, suggestionsOf, targetLabel, usesOf} from '../plan';
import Notes from './Notes';
import TableDetails from './TableDetails';
import c from '../index.module.scss';

/** Tóm tắt một dòng, để không phải mở từng bảng ra mới biết. */
const Summary = ({plan, table, keyChosenByUser}) => {
    const {t} = useTranslation();
    const links = linksOf(plan, table);
    if (table.use === 'SKIP') {
        const keyless = table.notes.filter(({remark}) => remark === 'NO_KEY');
        return keyChosenByUser && keyless.length > 0
            ? <p className={c.warning}><WarningOutlined /> {t('ingest.files.no_key')}</p>
            : <Notes notes={keyless} />;
    }
    if (table.use === 'EDGE') {
        return links.length === 2
            ? `${readable(targetLabel(plan, links[0]))} → ${readable(targetLabel(plan, links[1]))}`
            : t('ingest.database.problems.ends', {table: nameOf(table)});
    }
    const count = infoOf(plan, table).filter(({use, key}) => use || key).length;
    const suggested = suggestionsOf(table).length;
    return (
        <>
            {t('ingest.database.columns', {count})}
            {relationsOf(table).filter(link => links.includes(link)).map(link => (
                <Tag key={link.columns.join(' ')} className={c.link}>
                    {link.inward ? '←' : '→'} {readable(link.label)} {readable(targetLabel(plan, link))}
                </Tag>
            ))}
            {suggested > 0 && <Tag color='gold' className={c.link}>{t('ingest.files.suggested', {count: suggested})}</Tag>}
            {table.notes.length > 0 && <WarningOutlined className={c.mark} title={t('ingest.database.has_notes')} />}
        </>
    );
};

const PlanTable = ({plan, onChange, onKey}) => {
    const {t} = useTranslation();
    const change = (table, more) => onChange(changeTable(plan, nameOf(table), more));

    const useChoice = (_, table) => (
        <Select
            className={c.use}
            aria-label={t('ingest.database.use_of', {table: table.table})}
            value={table.use}
            options={usesOf(table).map(value => ({value, label: t(`ingest.database.uses.${value}`)}))}
            onChange={use => change(table, {use})}
        />
    );
    const label = (_, table) => {
        if (table.use === 'SKIP') return null;
        if (table.use === 'EXTEND') return t('ingest.database.added_to', {name: readable(subjectOf(plan, table) ?? '?')});
        return (
            <Input
                aria-label={t('ingest.database.label_of', {table: table.table})}
                value={table.label ?? ''}
                onChange={event => change(table, {label: event.target.value})}
            />
        );
    };
    return (
        <Table
            size='middle'
            rowKey={nameOf}
            dataSource={plan.tables}
            pagination={{pageSize: 20, hideOnSinglePage: true, showSizeChanger: false}}
            scroll={{x: 900}}
            expandable={{
                expandedRowRender: table => <TableDetails plan={plan} table={table} onKey={onKey} onChange={more => change(table, more)} />,
            }}
            columns={[
                {title: t('ingest.source.table'), width: 200, render: (_, {table}) => <strong>{onKey ? readable(table) : table}</strong>},
                {title: t('ingest.database.row_is'), width: 200, render: useChoice},
                {title: t('ingest.database.label'), width: 220, render: label},
                {
                    title: t('ingest.database.contains'),
                    render: (_, table) => <Summary plan={plan} table={table} keyChosenByUser={Boolean(onKey)} />,
                },
            ]}
        />
    );
};

export default PlanTable;
