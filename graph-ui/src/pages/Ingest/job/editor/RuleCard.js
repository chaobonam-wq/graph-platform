/** Một quy tắc: mỗi dòng của nguồn tạo ra một đỉnh hoặc một cạnh thế nào. */

import {Button, Card, Select, Table, Tag} from 'antd';
import {useTranslation} from 'react-i18next';
import {cardinalityOptions, dataTypeOptions, optionLabel} from '../../../Meta/common/config';
import {customId, keysOf, mergesFor} from '../mapping';
import {byLabel} from '../../../../utils/query/search';
import c from '../../index.module.scss';

const ColumnSelect = ({title, columns, value, onChange}) => {
    const {t} = useTranslation();
    const lost = value && !columns.includes(value);
    return (
        <Select
            allowClear
            showSearch={byLabel}
            className={c.column}
            aria-label={title}
            status={lost ? 'error' : undefined}
            title={lost ? t('ingest.rule.column_lost') : undefined}
            placeholder={t('ingest.rule.no_column')}
            value={value || undefined}
            options={columns.map(column => ({value: column, label: column}))}
            onChange={next => onChange(next ?? null)}
        />
    );
};

/**
 * @param label loại đỉnh hoặc loại cạnh trong schema
 * @param ends chỉ có với cạnh: {source, target} là hai loại đỉnh ở hai đầu
 */
const RuleCard = ({rule, label, ends, columns, onChange, onRemove}) => {
    const {t} = useTranslation();
    const change = patch => onChange({...rule, ...patch});
    const keys = ends ? label.sort_keys : label.primary_keys;

    const end = side => keysOf(ends[side]).map((key, index) => ({
        key: `${side} ${key}`,
        title: `${t(`ingest.rule.${side}`)}: ${ends[side]?.name}${key ? ` · ${key}` : ''}`,
        needed: true,
        value: rule[side]?.[index],
        set: column => change({[side]: keysOf(ends[side]).map((_, i) => (i === index ? column : rule[side]?.[i] ?? null))}),
    }));
    const rows = [
        ...(ends ? [...end('source'), ...end('target')] : []),
        ...(customId(label) ? [{key: 'id', title: 'ID', needed: true, value: rule.id, set: id => change({id})}] : []),
        ...label.properties.map(property => ({
            key: `property ${property.name}`,
            title: property.name,
            type: [optionLabel(dataTypeOptions, property.data_type), ...(property.cardinality === 'SINGLE' ? [] : [optionLabel(cardinalityOptions, property.cardinality)])].join(' · '),
            needed: !property.nullable || keys?.includes(property.name),
            value: rule.fields[property.name],
            set: column => change({fields: {...rule.fields, [property.name]: column}}),
            property,
            isKey: keys?.includes(property.name),
        })),
    ];

    return (
        <Card
            size='small'
            className={c.rule}
            title={<><Tag color={ends ? 'processing' : 'success'}>{t(ends ? 'ingest.rule.edge' : 'ingest.rule.vertex')}</Tag>{label.name}</>}
            extra={<Button type='link' danger size='small' onClick={onRemove}>{t('ingest.rule.remove')}</Button>}
        >
            <Table
                size='small'
                pagination={false}
                dataSource={rows}
                columns={[
                    {
                        title: t('ingest.rule.goes_to'),
                        dataIndex: 'title',
                        render: (title, row) => <>{title}{row.needed && <span className={c.needed} title={t('ingest.rule.needed')}>*</span>} <small className={c.type}>{row.type}</small></>,
                    },
                    {title: t('ingest.rule.column'), width: 260, render: (_, row) => <ColumnSelect title={row.title} columns={columns} value={row.value} onChange={row.set} />},
                    ...(rule.exists === 'MERGE' ? [{
                        title: t('ingest.rule.merge'),
                        width: 230,
                        render: (_, row) => row.property && !row.isKey && mergesFor(row.property).length > 1 && (
                            <Select
                                className={c.column}
                                aria-label={`${t('ingest.rule.merge')}: ${row.title}`}
                                disabled={!row.value}
                                value={rule.merges[row.title] ?? 'OVERRIDE'}
                                options={mergesFor(row.property).map(way => ({value: way, label: t(`ingest.rule.ways.${way}`)}))}
                                onChange={way => change({merges: {...rule.merges, [row.title]: way}})}
                            />
                        ),
                    }] : []),
                ]}
            />
            <div className={c.exists}>
                <span>{t(ends ? 'ingest.rule.exists_edge' : 'ingest.rule.exists_vertex')}</span>
                <Select
                    aria-label={t(ends ? 'ingest.rule.exists_edge' : 'ingest.rule.exists_vertex')}
                    value={rule.exists}
                    popupMatchSelectWidth={false}
                    options={['MERGE', 'REPLACE', 'KEEP'].map(value => ({value, label: t(`ingest.rule.exists.${value}`)}))}
                    onChange={exists => change({exists})}
                />
            </div>
        </Card>
    );
};

export default RuleCard;
