/** Các nguồn dữ liệu của một không gian. */

import {useCallback, useState} from 'react';
import {Button, Input, Modal, Space, Table} from 'antd';
import {PlusOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import DataPreparationNav from '../../../components/DataPreparationNav';
import LoadFailed from '../../../components/LoadFailed';
import PageHeader from '../../../components/PageHeader';
import SelectedRows from '../../../components/SelectedRows';
import SpaceSelect from '../../../components/SpaceSelect';
import useChosen from '../../../customHook/ui/useChosen';
import useLoad from '../../../customHook/request/useLoad';
import usePages from '../../../customHook/request/usePages';
import DatasourceForm from './DatasourceForm';
import RowsTable from '../RowsTable';
import useTarget from '../../../customHook/graph/useTarget';
import {writeTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

/** Nguồn này trỏ tới đâu, viết trong một dòng. */
const place = ({type, config}) => {
    if (!config) return '';
    switch (type) {
        case 'FILE': return config.file_name;
        case 'HDFS': return `${config.host}:${config.port}${config.path}`;
        case 'DATABASE': return `${config.host}:${config.port}/${config.database}${config.table ? ` · ${config.table}` : ''}`;
        case 'KAFKA': return `${config.servers} · ${config.topic}`;
        default: return `${config.graph} · ${config.label}`;
    }
};

const Seen = ({space, source, onClose}) => {
    const load = useCallback(() => api.ingest.preview(space, source.id), [source, space]);
    const {data, loading, failed} = useLoad(load);
    return (
        <Modal open width={960} title={source.name} footer={null} loading={loading} onCancel={onClose}>
            {!failed && data && <RowsTable columns={data.columns} rows={data.rows} />}
        </Modal>
    );
};

const Datasources = () => {
    const {t} = useTranslation();
    const {space, choose} = useTarget();
    const [query, setQuery] = useState('');
    const pages = usePages();
    const {page, size, first} = pages;
    const [editing, setEditing] = useState(undefined);
    const [seeing, setSeeing] = useState(null);
    const load = useCallback(() => (space ? api.ingest.getDatasources(space, {query, page_no: page, page_size: size}) : null), [page, query, size, space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const removed = () => {
        first();
        reload();
    };
    const chosen = useChosen(source => source.editable, removed);

    const remove = source => Modal.confirm({
        title: t('ingest.source.delete_title', {name: source.name}),
        content: t('ingest.source.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.ingest.deleteDatasource(space, source.id);
            if (answer?.status === 200) removed();
        },
    });
    const removeChosen = () => Modal.confirm({
        title: t('ingest.source.delete_chosen', {count: chosen.rows.length}),
        content: t('ingest.source.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: () => chosen.each(source => api.ingest.deleteDatasource(space, source.id, true)),
    });

    return (
        <>
            <PageHeader title={t('ingest.source.title')}><DataPreparationNav active='datasource' /></PageHeader>
            <div className={c.page}>
                <div className={c.bar}>
                    <SpaceSelect
                        every
                        value={space}
                        onChange={next => {
                            choose(next);
                            chosen.clear();
                            first();
                        }}
                    />
                    <Input.Search
                        allowClear
                        className={c.search}
                        placeholder={t('ingest.search')}
                        onSearch={text => {
                            setQuery(text);
                            first();
                        }}
                    />
                    <Button type='primary' icon={<PlusOutlined />} disabled={!space} onClick={() => setEditing(null)}>{t('ingest.source.create')}</Button>
                </div>
                <LoadFailed load={list} />
                <SelectedRows chosen={chosen}>
                    <Button danger onClick={removeChosen}>{t('common.action.delete')}</Button>
                </SelectedRows>
                <Table
                    rowKey='id'
                    loading={loading}
                    dataSource={data?.records}
                    rowSelection={chosen.table}
                    scroll={{x: 1000}}
                    pagination={pages.of(data?.total)}
                    locale={{emptyText: t(query ? 'ingest.source.not_found' : 'ingest.source.empty')}}
                    columns={[
                        {title: t('ingest.source.name'), dataIndex: 'name'},
                        {title: t('ingest.source.type'), dataIndex: 'type', width: 130, render: type => t(`ingest.source.short.${type}`)},
                        {title: t('ingest.source.place_at'), width: '30%', render: (_, row) => <span className={c.wrap}>{place(row)}</span>},
                        {title: t('ingest.source.used_by'), dataIndex: 'used_by', width: 130, align: 'right'},
                        {title: t('ingest.creator'), dataIndex: 'creator', width: 120},
                        {title: t('admin.created_at'), dataIndex: 'created_at', width: 150, render: writeTime},
                        {
                            title: t('admin.action'),
                            width: 210,
                            render: (_, row) => (
                                <Space>
                                    <Button type='link' size='small' onClick={() => setSeeing(row)}>{t('ingest.source.preview')}</Button>
                                    {row.editable && <Button type='link' size='small' onClick={() => setEditing(row)}>{t('common.action.edit')}</Button>}
                                    {row.editable && <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>}
                                </Space>
                            ),
                        },
                    ]}
                />
            </div>
            {editing !== undefined && (
                <DatasourceForm
                    space={space}
                    source={editing}
                    onClose={saved => {
                        setEditing(undefined);
                        if (saved) reload();
                    }}
                />
            )}
            {seeing && <Seen space={space} source={seeing} onClose={() => setSeeing(null)} />}
        </>
    );
};

export default Datasources;
