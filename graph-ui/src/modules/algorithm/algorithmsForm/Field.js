/** Các ô nhập tham số, vẽ theo khai báo ở algorithms.js. */

import {useContext} from 'react';
import {Button, Collapse, Input, InputNumber, Select, Switch} from 'antd';
import {DeleteOutlined, PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import VertexInput from '../../../components/VertexInput';
import GraphAnalysisContext from '../../Context';
import Form from './PersistentForm';
import {pathOf, startValues} from './request';
import {byLabel} from '../../../utils/query/search';
import c from './Field.module.scss';

const TEXT = 'analysis.algorithm';
const NUMBERS = ['BYTE', 'INT', 'LONG', 'FLOAT', 'DOUBLE'];
const TYPES = {number: NUMBERS, ordered: [...NUMBERS, 'DATE']};

const named = items => (items || []).map(({name}) => ({value: name, label: name}));

const Control = ({field, schema, placeholder, ...input}) => {
    const {t} = useTranslation();
    const {kind, type, of, options, unlimited, automatic} = field;
    const {graphSpace, graph} = useContext(GraphAnalysisContext);
    switch (kind) {
        case 'number':
            return <InputNumber {...input} min={field.min} max={field.max} step={field.step} className={c.wide}
                placeholder={unlimited || automatic ? t(`${TEXT}.${unlimited ? 'unlimited' : 'automatic'}`) : placeholder} />;
        case 'choice':
            return <Select {...input} options={options.map(value => ({value, label: t(`${TEXT}.option.${value}`)}))} />;
        case 'flag':
            return <Switch {...input} />;
        case 'vertex':
        case 'vertices':
            return <VertexInput {...input} space={graphSpace} graph={graph} kinds={schema.vertex} many={kind === 'vertices'}
                placeholder={placeholder ?? t(`${TEXT}.type_name`)} />;
        case 'labels':
            return <Select showSearch={byLabel} {...input} mode='multiple' allowClear options={named(schema[of])} placeholder={t(`${TEXT}.any_label`)} />;
        case 'label':
            return <Select {...input} showSearch={byLabel} options={named(schema[of])} />;
        case 'property':
            return <Select {...input} allowClear showSearch={byLabel} placeholder={placeholder || t(`${TEXT}.${field.required ? 'choose' : 'no'}_property`)}
                options={named(schema.property?.filter(({data_type: found}) => !type || TYPES[type].includes(found)))} />;
        case 'cypher':
            return <Input.TextArea {...input} autoSize={{minRows: 1, maxRows: 6}} className={c.code}
                placeholder={t(`${TEXT}.example`, {value: field.example})} />;
        default:
            return <Input {...input} placeholder={placeholder} />;
    }
};

export const More = ({fields, schema, at}) => {
    const {t} = useTranslation();
    if (!fields?.length) return null;
    return <Collapse ghost size='small' className={c.more} items={[{
        key: 'more', label: t(`${TEXT}.more`), forceRender: true, children: <Fields fields={fields} schema={schema} at={at} />,
    }]} />;
};

const Rows = ({field, schema, name}) => {
    const {t} = useTranslation();
    const {label, item, more = [], inline, least = 0} = field;
    return (
        <Form.List name={name}>
            {(rows, {add, remove}) => <>
                {rows.map((row, index) => {
                    const drop = <Button type='text' size='small' icon={<DeleteOutlined />} disabled={rows.length <= least}
                        aria-label={t(`${TEXT}.remove_row`)} onClick={() => remove(row.name)} />;
                    if (inline) {
                        return <div key={row.key} className={c.line}><Fields fields={item} schema={schema} at={[row.name]} bare />{drop}</div>;
                    }
                    return (
                        <div key={row.key} className={c.box}>
                            <div className={c.head}>{t(`${TEXT}.row.${label}`, {number: index + 1})}{drop}</div>
                            <Fields fields={item} schema={schema} at={[row.name]} />
                            <More fields={more} schema={schema} at={[row.name]} />
                        </div>
                    );
                })}
                <Button type='dashed' size='small' block icon={<PlusOutlined />} onClick={() => add(startValues([...item, ...more]))}>
                    {t(`${TEXT}.add.${label}`)}
                </Button>
            </>}
        </Form.List>
    );
};

/** @param bare chỉ có ô nhập, tên ô viết mờ bên trong */
const Field = ({field, schema, at = [], bare}) => {
    const {t} = useTranslation();
    const {kind, label, required, item} = field;
    const name = [...at, ...pathOf(field.name)];
    const title = t(`${TEXT}.field.${label}`);
    const help = t(`${TEXT}.help.${label}`, {defaultValue: ''}) || undefined;
    if (kind === 'group') {
        return <fieldset className={c.box}><legend>{title}</legend><Fields fields={item} schema={schema} at={name} /></fieldset>;
    }
    if (kind === 'list') {
        return <Form.Item label={title} tooltip={help}><Rows field={field} schema={schema} name={name} /></Form.Item>;
    }
    return (
        <Form.Item name={name} label={bare ? undefined : title} tooltip={bare ? undefined : help}
            valuePropName={kind === 'flag' ? 'checked' : 'value'} className={bare ? c.bare : undefined}
            rules={required ? [{required: true, message: t(`${TEXT}.required`)}] : []}
        >
            <Control field={field} schema={schema} placeholder={bare ? title : undefined} aria-label={bare ? title : undefined} />
        </Form.Item>
    );
};

export const Fields = ({fields, ...rest}) => fields.map(field => <Field key={pathOf(field.name).join()} field={field} {...rest} />);
