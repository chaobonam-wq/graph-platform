/** Câu được chạy qua những bước nào, bước nào tốn nhất, và làm gì để nhanh hơn. */

import {useMemo, useState} from 'react';
import {Alert, Button, message, Modal, Table, Tag, Tooltip} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../../api';
import c from './index.module.scss';

/** Gắn khóa cho từng bước, kể cả bước nằm trong câu con. Hai bước giống hệt nhau vẫn phải phân biệt được. */
const withKeys = (steps = [], before = '') => steps.map((step, index) => {
    const key = `${before}${index}`;
    return {...step, key, children: step.inner?.length ? withKeys(step.inner, `${key}.`) : undefined};
});

const flat = steps => steps.flatMap(step => [step, ...flat(step.children ?? [])]);

const Bar = ({value, most, children}) => (
    <div className={c.cell}>
        <span>{children}</span>
        <i style={{width: `${most > 0 ? Math.max(value > 0 ? 2 : 0, value / most * 100) : 0}%`}} />
    </div>
);

const PlanView = ({plan, graphSpace, graph, onRerun}) => {
    const {t, i18n} = useTranslation();
    const [added, setAdded] = useState([]);
    const steps = useMemo(() => withKeys(plan.steps), [plan]);
    const all = useMemo(() => flat(steps), [steps]);
    const {measured} = plan;
    // Gremlin không ước lượng trước và không đếm số lần đọc, để cột trống thì chỉ rối.
    const has = field => all.some(step => step[field] !== null && step[field] !== undefined);
    const number = value => (value === null || value === undefined ? '—' : value.toLocaleString(i18n?.language));
    const time = micros => t('analysis.plan.milliseconds', {
        value: (micros / 1000).toLocaleString(i18n?.language, {maximumFractionDigits: micros < 10_000 ? 2 : 0}),
    });
    const cost = measured ? 'micros' : 'expected_rows';
    const most = Math.max(0, ...all.map(step => step[cost] ?? 0));
    const mostReads = Math.max(0, ...all.map(step => step.reads ?? 0));
    const worst = all.length > 1 && most > 0 ? all.find(step => step[cost] === most) : null;

    const addIndex = script => Modal.confirm({
        title: t('analysis.plan.add_index_title'),
        content: <><p>{t('analysis.plan.add_index_note')}</p><code className={c.script}>{script}</code></>,
        okText: t('analysis.plan.add_index'),
        onOk: async () => {
            const answer = await api.manage.addGraphSchema(graphSpace, graph, {'schema-groovy': script});
            if (answer?.status !== 200) return;
            setAdded(before => [...before, script]);
            message.success(t('analysis.plan.index_added'));
        },
    });

    const columns = [
        {title: t('analysis.plan.step'), key: 'step', width: 300, render: (_, step) => (
            <span className={c.step}>
                <span>{step.name}{step === worst && <Tag color='warning' className={c.worst}>{t('analysis.plan.worst')}</Tag>}</span>
                <Tooltip title={t('analysis.plan.operator')}><small>{step.operator}</small></Tooltip>
            </span>
        )},
        {title: t('analysis.plan.detail'), dataIndex: 'detail', render: text => <span className={c.detail}>{text}</span>},
        ...(!measured || has('expected_rows') ? [{title: t('analysis.plan.expected'), dataIndex: 'expected_rows', width: 150, align: 'right',
            render: value => (measured ? number(value) : <Bar value={value ?? 0} most={most}>{number(value)}</Bar>)}] : []),
        ...(measured ? [
            {title: t('analysis.plan.rows'), dataIndex: 'rows', width: 110, align: 'right', render: number},
            ...(has('reads') ? [{title: t('analysis.plan.reads'), dataIndex: 'reads', width: 140, align: 'right',
                render: value => <Bar value={value ?? 0} most={mostReads}>{number(value)}</Bar>}] : []),
            {title: t('analysis.plan.time'), dataIndex: 'micros', width: 140, align: 'right',
                render: value => <Bar value={value ?? 0} most={most}>{time(value ?? 0)}</Bar>},
        ] : []),
    ];

    return (
        <div className={c.plan}>
            <p className={c.note}>{t(measured ? 'analysis.plan.measured_note' : 'analysis.plan.expected_note')}</p>
            {(plan.advice ?? []).map(({text, script}) => (
                <Alert
                    key={text + script}
                    className={c.advice}
                    showIcon
                    type={added.includes(script) ? 'success' : 'warning'}
                    title={added.includes(script) ? t('analysis.plan.index_building') : text}
                    description={script && !added.includes(script) && <code className={c.script}>{script}</code>}
                    action={script && (added.includes(script)
                        ? <Button size='small' onClick={onRerun}>{t('analysis.plan.again')}</Button>
                        : <Button size='small' type='primary' onClick={() => addIndex(script)}>{t('analysis.plan.add_index')}</Button>)}
                />
            ))}
            <Table
                size='small'
                rowKey='key'
                columns={columns}
                dataSource={steps}
                pagination={false}
                expandable={{expandedRowKeys: all.map(step => step.key), expandIcon: () => null}}
                rowClassName={step => (step === worst ? c.worstRow : '')}
                scroll={{x: 900}}
            />
        </div>
    );
};

export default PlanView;
