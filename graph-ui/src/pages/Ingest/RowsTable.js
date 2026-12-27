import {Table, Typography} from 'antd';
import {useTranslation} from 'react-i18next';

/** Vài dòng đọc được từ nguồn. Dòng không đọc được thì hiện lý do. */
const RowsTable = ({columns, rows, showProblem = false}) => {
    const {t} = useTranslation();
    return (
        <Table
            size='small'
            rowKey='place'
            pagination={false}
            scroll={{x: 'max-content', y: 320}}
            dataSource={rows}
            locale={{emptyText: t('ingest.source.no_rows')}}
            columns={[
                {title: t('ingest.source.place'), dataIndex: 'place', width: 110, fixed: 'left'},
                ...(showProblem || rows.some(row => row.problem) ? [{title: t('ingest.run.problem'), dataIndex: 'problem', width: 320, render: text => <Typography.Text type='danger'>{text}</Typography.Text>}] : []),
                ...columns.map(column => ({
                    title: column,
                    key: `cell ${column}`,
                    render: (_, row) => <Typography.Text style={{maxWidth: 260}} ellipsis={{tooltip: true}}>{row.cells?.[column] ?? ''}</Typography.Text>,
                })),
            ]}
        />
    );
};

export default RowsTable;
