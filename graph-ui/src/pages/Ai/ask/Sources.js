/** Các nguồn đã dùng để trả lời, người đọc mở ra để tự kiểm lại. */

import {Collapse, Table, Typography} from 'antd';
import {useTranslation} from 'react-i18next';
import GraphPicture from '../../../components/GraphPicture';
import c from '../index.module.scss';

const write = value => (value !== null && typeof value === 'object' ? JSON.stringify(value) : String(value ?? ''));

const Query = ({source}) => {
    const {t} = useTranslation();
    return (
        <>
            <Typography.Paragraph copyable={{text: source.query}} className={c.code}>{source.query}</Typography.Paragraph>
            <Table
                size='small'
                rowKey={(_, index) => index}
                dataSource={source.table.rows}
                scroll={{x: true}}
                pagination={{pageSize: 10, hideOnSinglePage: true, showSizeChanger: false}}
                locale={{emptyText: t('ai.ask.no_rows')}}
                columns={source.table.header.map(name => ({title: name, key: name, render: (_, row) => write(row[name])}))}
            />
        </>
    );
};

const Content = ({source, labels, id}) => {
    const pictured = source.graph_view?.vertices?.length > 0;
    return (
        <>
            {source.kind === 'QUERY' && <Query source={source} />}
            {source.kind === 'DOCUMENT' && <p className={c.text}>{source.content}</p>}
            {pictured && <GraphPicture id={id} graph={source.graph_view} labels={labels} />}
        </>
    );
};

/**
 * @param turn lượt hỏi, để mỗi nguồn trên trang có một mã riêng
 * @param open số của các nguồn đang mở
 */
const Sources = ({turn, labels, open, onOpen}) => {
    if (turn.sources.length === 0) return null;
    return (
        <Collapse
            size='small'
            className={c.sources}
            activeKey={open}
            onChange={onOpen}
            items={turn.sources.map(source => ({
                key: String(source.number),
                id: `source-${turn.id}-${source.number}`,
                label: `[${source.number}] ${source.title}`,
                children: <Content source={source} labels={labels} id={`${turn.id}-${source.number}`} />,
            }))}
        />
    );
};

export default Sources;
