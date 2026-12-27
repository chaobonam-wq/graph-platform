/** Một điều kiện lọc: đỉnh hay cạnh, thông tin nào, so sánh ra sao, với giá trị gì. */

import {Button, Form, Segmented, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import * as rules from '../../../../utils/form/rules';
import {fieldsOf, labelNames, rulesOf, typeOf} from './config';
import {byLabel} from '../../../../utils/query/search';
import Value from '../Value';
import style from './index.module.scss';

const REQUIRED = [rules.required()];

const Condition = ({name, labels, onRemove}) => {
    const {t} = useTranslation();
    const form = Form.useFormInstance();
    const {type: kind = 'vertex', field, rule} = Form.useWatch(['conditions', name], form) ?? {};
    const type = typeOf(kind, field, labels);
    const text = key => t(`analysis.canvas.filter_drawer.${key}`);
    const change = values => form.setFieldValue(['conditions', name], {type: kind, field, rule: 'eq', value: undefined, ...values});
    const input = <Value type={type} names={labelNames(kind, labels)} />;
    return (
        <>
            <Form.Item name={[name, 'type']}>
                <Segmented block options={['vertex', 'edge'].map(value => ({value, label: text(value)}))} onChange={value => change({type: value, field: undefined})} />
            </Form.Item>
            <Form.Item name={[name, 'field']} label={text('field')} rules={REQUIRED}>
                <Select
                    showSearch={byLabel}
                    options={fieldsOf(kind, labels).map(one => ({value: one.value, label: one.name ?? text(`${kind}_${one.value}`)}))}
                    onChange={value => change({field: value})}
                />
            </Form.Item>
            <Form.Item name={[name, 'rule']} label={text('rule')} rules={REQUIRED}>
                <Select options={rulesOf(type).map(value => ({value, label: text(`rule_option.${value}`)}))} onChange={value => change({rule: value})} />
            </Form.Item>
            {rule === 'ltelte' ? (
                <div className={style.range}>
                    <Form.Item name={[name, 'value', 0]} label={text('from')} rules={REQUIRED}>{input}</Form.Item>
                    <Form.Item name={[name, 'value', 1]} label={text('to')} rules={REQUIRED}>{input}</Form.Item>
                </div>
            ) : <Form.Item name={[name, 'value']} label={text('value')} rules={REQUIRED}>{input}</Form.Item>}
            <Button type='link' size='small' danger onClick={onRemove}>{text('delete_expression')}</Button>
        </>
    );
};

export default Condition;
