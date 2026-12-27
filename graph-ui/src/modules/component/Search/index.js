/** Tìm cạnh quanh một đỉnh theo loại, chiều và thuộc tính, rồi thêm những gì tìm được vào hình. */

import {useCallback, useContext, useEffect, useMemo} from 'react';
import {Button, Drawer, Form, Segmented, Select} from 'antd';
import {useTranslation} from 'react-i18next';
import LoadFailed from '../../../components/LoadFailed';
import useLabels from '../../../customHook/graph/useLabels';
import * as rules from '../../../utils/form/rules';
import {byLabel} from '../../../utils/query/search';
import GraphAnalysisContext from '../../Context';
import Value from '../filter/Value';
import {propertiesOf, readConditions, rulesOf, touching} from './conditions';
import c from './index.module.scss';

const DIRECTIONS = ['BOTH', 'OUT', 'IN'];
const REQUIRED = [rules.required()];

const Condition = ({name, properties, onRemove}) => {
    const {t} = useTranslation();
    const text = key => t(`analysis.canvas.filter_drawer.${key}`);
    const form = Form.useFormInstance();
    const {key, rule} = Form.useWatch(['conditions', name], form) ?? {};
    const type = properties.find(one => one.name === key)?.data_type;
    const change = values => form.setFieldValue(['conditions', name], {key, rule, value: undefined, ...values});
    return (
        <div className={c.row}>
            <Form.Item name={[name, 'key']} label={text('property')} rules={REQUIRED}>
                <Select
                    showSearch={byLabel}
                    options={properties.map(one => ({value: one.name, label: one.name}))}
                    onChange={next => change({key: next, rule: rulesOf(properties.find(one => one.name === next).data_type)[0]})}
                />
            </Form.Item>
            <Form.Item name={[name, 'rule']} label={text('rule')} rules={REQUIRED}>
                <Select disabled={!key} options={rulesOf(type).map(value => ({value, label: text(`rule_option.${value}`)}))} onChange={next => change({rule: next})} />
            </Form.Item>
            {rule === 'ltelte' ? (
                <div className={c.range}>
                    <Form.Item name={[name, 'value', 0]} label={text('from')} rules={REQUIRED}><Value type={type} /></Form.Item>
                    <Form.Item name={[name, 'value', 1]} label={text('to')} rules={REQUIRED}><Value type={type} /></Form.Item>
                </div>
            ) : <Form.Item name={[name, 'value']} label={text('value')} rules={REQUIRED}><Value type={type} disabled={!key} /></Form.Item>}
            <Button type='link' danger className={c.remove} onClick={onRemove}>{text('delete')}</Button>
        </div>
    );
};

const Search = ({open, vertexLabel, vertexId, onClose, onChange}) => {
    const {t} = useTranslation();
    const text = key => t(`analysis.canvas.filter_drawer.${key}`);
    const {graphSpace, graph} = useContext(GraphAnalysisContext);
    const list = useLabels(open ? graphSpace : null, graph);
    const [form] = Form.useForm();
    const label = Form.useWatch('edge_label', form);
    const direction = Form.useWatch('direction', form);
    const edges = useMemo(() => touching(list.data?.edges, vertexLabel, direction), [direction, list.data, vertexLabel]);
    const properties = useMemo(() => propertiesOf(label ? edges.filter(({name}) => name === label) : edges), [edges, label]);
    const forget = () => form.setFieldValue('conditions', []);
    const search = useCallback(({conditions, ...rest}) => onChange({
        ...rest, conditions: readConditions(conditions), vertex_id: vertexId, vertex_label: vertexLabel,
    }), [onChange, vertexId, vertexLabel]);

    useEffect(() => {
        if (open) form.resetFields();
    }, [form, graph, graphSpace, open, vertexId, vertexLabel]);

    return (
        <Drawer
            title={text('title')}
            placement='top'
            mask={false}
            open={open}
            getContainer={false}
            style={{position: 'absolute'}}
            extra={<Button type='primary' disabled={!list.data} onClick={form.submit}>{text('filter')}</Button>}
            onClose={onClose}
        >
            <LoadFailed load={list} />
            <Form form={form} layout='vertical' initialValues={{direction: 'BOTH', conditions: []}} onFinish={search}>
                <div className={c.row}>
                    <Form.Item name='edge_label' label={text('edge_label')}>
                        <Select
                            allowClear
                            showSearch={byLabel}
                            placeholder={text('any_edge')}
                            options={edges.map(({name}) => ({value: name, label: name}))}
                            onChange={forget}
                        />
                    </Form.Item>
                    <Form.Item name='direction' label={text('edge_direction')}>
                        <Segmented
                            options={DIRECTIONS.map(value => ({value, label: text(`direction.${value}`)}))}
                            onChange={() => {
                                form.setFieldValue('edge_label', undefined);
                                forget();
                            }}
                        />
                    </Form.Item>
                </div>
                <Form.List name='conditions'>
                    {(fields, {add, remove}) => (
                        <>
                            {fields.map(({key, name}) => <Condition key={key} name={name} properties={properties} onRemove={() => remove(name)} />)}
                            <Button type='dashed' disabled={properties.length === 0} onClick={() => add({})}>{text('add_property')}</Button>
                        </>
                    )}
                </Form.List>
            </Form>
        </Drawer>
    );
};

export default Search;
