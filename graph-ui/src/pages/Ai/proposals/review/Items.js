import {Button, Space, Table, Tag} from 'antd';
import {ArrowRightOutlined, NodeIndexOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {readable, writeField} from '../../../../utils/graph/vertexText';
import c from '../../index.module.scss';

const Properties = ({values}) => (
    <dl className={c.properties}>
        {Object.entries(values).map(([name, value]) => (
            <div key={name}><dt>{readable(name)}</dt><dd>{writeField(name, value)}</dd></div>
        ))}
    </dl>
);

/** Mục này là gì: tên của đỉnh, hoặc cạnh nối ai với ai. */
export const titleOf = (item, names) => (item.kind === 'EDGE' ? `${readable(item.label)}: ${names.get(item.source_item)} → ${names.get(item.target_item)}` : item.name);

/**
 * Bảng các đỉnh và cạnh của một đề xuất.
 *
 * @param names tên của mọi đỉnh trong đề xuất theo mã, để cạnh nói được nó nối ai với ai
 * @param shown đang xem các mục chờ duyệt, đã nhận hay đã loại
 * @param writable người xem có quyền duyệt không
 */
const Items = ({items, names, shown, writable, busy, chosen, onChoose, onDecide, onEdit}) => {
    const {t} = useTranslation();
    const pending = shown === 'PENDING';
    const columns = [
        {
            title: t('ai.proposal.item'),
            width: 190,
            render: (_, item) => (
                <>
                    <Tag icon={item.kind === 'EDGE' ? <NodeIndexOutlined /> : null}>{readable(item.label)}</Tag>
                    <div className={c.wrap}>
                        {item.kind === 'EDGE' ? <>{names.get(item.source_item)} <ArrowRightOutlined /> {names.get(item.target_item)}</> : <strong>{item.name}</strong>}
                    </div>
                </>
            ),
        },
        {title: t('ai.proposal.properties'), width: 190, render: (_, item) => <Properties values={item.properties} />},
        {title: t('ai.proposal.quote'), dataIndex: 'quote', render: quote => <span className={c.wrap}>{quote}</span>},
        {
            title: t('ingest.run.state'),
            width: 140,
            render: (_, item) => (
                <>
                    {item.problem && <span className={c.problem}>{readable(item.problem)}</span>}
                    {pending && !item.problem && <Tag color={item.exists ? 'default' : 'success'}>{t(item.exists ? 'ai.proposal.exists' : 'ai.proposal.new')}</Tag>}
                    {!pending && <span className={c.quiet}>{item.reviewer}</span>}
                </>
            ),
        },
        ...(!writable || shown === 'ACCEPTED' ? [] : [{
            title: t('admin.action'),
            width: 165,
            // Bảng rộng hơn màn hình thì phải cuộn ngang, mà không thấy nút thì không ai biết là duyệt được.
            fixed: 'right',
            render: (_, item) => (pending ? (
                <Space size={0}>
                    <Button type='link' size='small' disabled={busy} onClick={() => onDecide('ACCEPT', [item.id])}>{t('ai.proposal.accept')}</Button>
                    <Button type='link' size='small' disabled={busy} onClick={() => onEdit(item)}>{t('common.action.edit')}</Button>
                    <Button type='link' size='small' danger disabled={busy} onClick={() => onDecide('REJECT', [item.id])}>{t('ai.proposal.reject')}</Button>
                </Space>
            ) : <Button type='link' size='small' disabled={busy} onClick={() => onDecide('RESTORE', [item.id])}>{t('ai.proposal.restore')}</Button>),
        }]),
    ];
    return (
        <Table
            rowKey='id'
            size='small'
            dataSource={items}
            columns={columns}
            scroll={{x: 890}}
            rowSelection={writable && pending ? {selectedRowKeys: chosen, onChange: onChoose} : undefined}
            pagination={{pageSize: 20, hideOnSinglePage: true, showSizeChanger: false}}
            locale={{emptyText: t('ai.proposal.no_items')}}
        />
    );
};

export default Items;
