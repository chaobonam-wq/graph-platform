/** Các đề xuất đỉnh và cạnh đang chờ người duyệt, do AI đọc văn bản hoặc trợ lý bên ngoài gửi tới. */

import {useCallback, useState} from 'react';
import {Button, Modal, Space, Table} from 'antd';
import {FileSearchOutlined, PartitionOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link, useSearchParams} from 'react-router-dom';
import * as api from '../../../api';
import Choices from '../../../components/Choices';
import LoadFailed from '../../../components/LoadFailed';
import PageHeader from '../../../components/PageHeader';
import useLoad from '../../../customHook/request/useLoad';
import useRepeat from '../../../customHook/request/useRepeat';
import useTarget from '../../../customHook/graph/useTarget';
import {number} from '../../../utils/format/units';
import Notice from '../Notice';
import useStatus from '../useStatus';
import ReadingState from './ReadingState';
import useReading from './useReading';
import {writeTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

const Proposals = () => {
    const {t, i18n: {language}} = useTranslation();
    const target = useTarget();
    const {space, graph} = target;
    const [params] = useSearchParams();
    const document = Number(params.get('document')) || undefined;
    const [page, setPage] = useState(1);
    const {data: status} = useStatus(space, graph);
    const {read, design, dialogs} = useReading(status, document && {from: 'document', document_id: document});
    const load = useCallback(() => (space && graph ? api.ai.getProposals(space, graph, {page_no: page, page_size: 10}) : null), [graph, page, space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const active = (data?.records ?? []).some(row => row.status === 'READING');
    useRepeat(active, reload);
    const path = id => `/proposals/${id}${target.query}`;
    const count = value => number(value, language);

    const resume = async row => {
        const answer = await api.ai.resumeProposal(space, graph, row.id);
        if (answer?.status === 200) reload();
    };
    const remove = row => Modal.confirm({
        title: t('ai.proposal.delete_title', {name: row.name}),
        content: t('ai.proposal.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.ai.deleteProposal(space, graph, row.id);
            if (answer?.status === 200) reload();
        },
    });

    const empty = data?.total === 0;
    const ways = [
        {
            key: 'text',
            icon: <FileSearchOutlined />,
            title: t('ai.proposal.create'),
            about: t('ai.proposal.create_about'),
            disabled: !status?.extract.available,
            onClick: () => read({}),
        },
        {
            key: 'schema',
            icon: <PartitionOutlined />,
            title: t('ai.schema.title'),
            about: t('ai.schema.about'),
            disabled: !status?.schema.available,
            onClick: () => design({}),
        },
    ];

    return (
        <>
            <PageHeader title={t('ai.proposal.title')} />
            <div className={c.page}>
                {!empty && (
                    <div className={c.bar}>
                        {ways.map(({key, icon, title, disabled, onClick}) => (
                            <Button key={key} type={key === 'text' ? 'primary' : 'default'} icon={icon} disabled={disabled} onClick={onClick}>{title}</Button>
                        ))}
                    </div>
                )}
                <Notice state={status?.extract} />
                <p className={c.note}>{t('ai.proposal.about')}</p>
                {status?.proposals.all === false && <p className={c.note}>{t('ai.proposal.own_only')}</p>}
                <LoadFailed load={list} className={c.notice} />
                {empty ? <Choices label={t('ai.proposal.title')} items={ways} /> : <Table
                    rowKey='id'
                    loading={loading && !active}
                    dataSource={data?.records}
                    pagination={{current: page, pageSize: 10, total: data?.total, onChange: setPage, hideOnSinglePage: true}}
                    locale={{emptyText: t('ai.proposal.empty')}}
                    columns={[
                        {title: t('ai.proposal.name'), minWidth: 200, render: (_, row) => <Link className={c.wrap} to={path(row.id)}>{row.name}</Link>},
                        {title: t('ingest.run.state'), width: 170, render: (_, row) => <ReadingState proposal={row} />},
                        {title: t('ai.proposal.status.PENDING'), dataIndex: 'pending', width: 80, align: 'right', render: count},
                        {title: t('ai.proposal.status.ACCEPTED'), dataIndex: 'accepted', width: 80, align: 'right', render: count},
                        {title: t('ai.proposal.status.REJECTED'), dataIndex: 'rejected', width: 80, align: 'right', render: count},
                        {title: t('ingest.creator'), dataIndex: 'creator', width: 100},
                        {title: t('admin.created_at'), dataIndex: 'created_at', width: 150, render: writeTime},
                        ...(!status?.proposals.writable ? [] : [{
                            title: t('admin.action'),
                            width: 180,
                            render: (_, row) => (
                                <Space size={0}>
                                    {row.status === 'STOPPED' && <Button type='link' size='small' onClick={() => resume(row)}>{t('ai.proposal.resume')}</Button>}
                                    <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>
                                </Space>
                            ),
                        }]),
                    ]}
                />}
            </div>
            {dialogs}
        </>
    );
};

export default Proposals;
