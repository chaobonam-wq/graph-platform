/** Dung lượng của từng đồ thị trên cả máy chủ. */

import {useCallback, useState} from 'react';
import {Button, Input, Modal, Table} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import LoadFailed from '../../../components/LoadFailed';
import * as api from '../../../api';
import useLoad from '../../../customHook/request/useLoad';
import Watching from '../Watching';
import {number, size} from '../../../utils/format/units';
import c from '../index.module.scss';

const Graphs = () => {
    const {t, i18n: {language}} = useTranslation();
    const [asked, setAsked] = useState({query: '', page_no: 1, page_size: 20});
    const load = useCallback(() => api.operations.getGraphs(asked), [asked]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const [works, setWorks] = useState([]);

    const compact = row => Modal.confirm({
        title: t('admin.graph.compact_title', {name: row.nickname}),
        content: t('admin.graph.compact_note'),
        okText: t('admin.graph.compact'),
        onOk: async () => {
            const answer = await api.operations.compact(row.space, row.graph);
            if (answer?.status === 200) setWorks(old => [...old, {...answer.data, space: row.space}]);
        },
    });

    return (
        <>
            <div className={c.bar}>
                <Input.Search allowClear style={{width: 300}} placeholder={t('admin.graph.search')} onSearch={query => setAsked(old => ({...old, query, page_no: 1}))} />
            </div>
            {works.map(work => <Watching key={work.task_id} space={work.space} work={work} onDone={reload} />)}
            <LoadFailed load={list} />
            <Table
                rowKey={row => `${row.space}/${row.graph}`}
                loading={loading}
                dataSource={data?.records}
                pagination={{current: asked.page_no, pageSize: asked.page_size, total: data?.total, showSizeChanger: false, onChange: page_no => setAsked(old => ({...old, page_no}))}}
                columns={[
                    {title: t('admin.space'), dataIndex: 'space_nickname'},
                    {title: t('graph.form.nickname'), render: (_, row) => <Link to={`/graphspace/${row.space}/graph/${row.graph}/detail`}>{row.nickname}</Link>},
                    {title: t('graph.form.name'), dataIndex: 'graph'},
                    {title: t('admin.graph.size'), dataIndex: 'bytes', align: 'right', render: value => size(value, language)},
                    {title: t('admin.graph.vertices'), dataIndex: 'vertices', align: 'right', render: value => number(value, language)},
                    {title: t('admin.graph.edges'), dataIndex: 'edges', align: 'right', render: value => number(value, language)},
                    {title: t('admin.action'), width: 130, render: (_, row) => <Button type='link' size='small' onClick={() => compact(row)}>{t('admin.graph.compact')}</Button>},
                ]}
            />
            <p className={c.note}>{t('admin.graph.note')}</p>
        </>
    );
};

export default Graphs;
