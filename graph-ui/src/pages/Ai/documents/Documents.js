/** Các tài liệu của một đồ thị: tải lên, xem lại, tìm thử, và đưa sang phần dựng đồ thị. */

import {useCallback, useState} from 'react';
import {Alert, Button, Input, message, Modal, Space, Table, Tag, Tooltip, Upload} from 'antd';
import {UploadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {useNavigate} from 'react-router-dom';
import * as api from '../../../api';
import DropFile from '../../../components/DropFile';
import LoadFailed from '../../../components/LoadFailed';
import PageHeader from '../../../components/PageHeader';
import useLoad from '../../../customHook/request/useLoad';
import useRepeat from '../../../customHook/request/useRepeat';
import useTarget from '../../../customHook/graph/useTarget';
import {number, size} from '../../../utils/format/units';
import useStatus from '../useStatus';
import {Chunks, Found} from './Passages';
import useUpload from './useUpload';
import {writeTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

const KINDS = '.pdf,.docx,.txt,.md,.csv,.json,.log';

const Documents = () => {
    const {t, i18n: {language}} = useTranslation();
    const navigate = useNavigate();
    const target = useTarget();
    const {space, graph} = target;
    const [page, setPage] = useState(1);
    const [reading, setReading] = useState(null);
    const [finding, setFinding] = useState('');
    const {data: status} = useStatus(space, graph);
    const rights = status?.documents;
    const load = useCallback(() => (rights?.readable ? api.ai.getDocuments(space, graph, {page_no: page, page_size: 10}) : null), [graph, page, rights, space]);
    const list = useLoad(load);
    const {data, loading, reload} = list;
    const {upload, busy, sent} = useUpload(space, graph, reload);
    const byMeaning = status?.embedding.available;
    const waiting = byMeaning ? (data?.records ?? []).filter(row => row.vectors < row.chunks) : [];
    // Vector được tính ở nền ngay sau khi tải lên, nên xem lại cho tới khi xong hoặc hỏng.
    const computing = sent && waiting.some(row => !row.problem);
    useRepeat(computing, reload);

    const note = t(byMeaning ? 'ai.document.note_meaning' : 'ai.document.note_words');
    const none = rights?.writable && data?.total === 0;

    const remove = row => Modal.confirm({
        title: t('ai.document.delete_title', {name: row.name}),
        content: t('ai.document.delete_note'),
        okText: t('common.action.delete'),
        okButtonProps: {danger: true},
        onOk: async () => {
            const answer = await api.ai.deleteDocument(space, graph, row.id);
            if (answer?.status === 200) reload();
        },
    });
    const makeVectors = async () => {
        const answer = await api.ai.makeVectors(space, graph);
        if (answer?.status === 200) message.success(t('ai.document.vectors_started', {id: answer.data.task_id}));
    };

    return (
        <>
            <PageHeader title={t('ai.document.title')} />
            <div className={c.page}>
                {!none && rights?.readable !== false && <div className={c.bar}>
                    <Input.Search
                        allowClear
                        className={c.search}
                        disabled={!rights?.readable}
                        placeholder={t('ai.document.search')}
                        onSearch={(text, event) => {
                            // Hộp kết quả mở ra và nhận con trỏ ngay, không chặn thì chính phím Enter này bấm luôn nút đóng của nó.
                            event?.preventDefault();
                            setFinding(text.trim());
                        }}
                    />
                    {rights?.writable && (
                        <Upload
                            multiple
                            showUploadList={false}
                            accept={KINDS}
                            beforeUpload={file => {
                                upload(file);
                                // Tự gửi ở trên rồi, không để thư viện gửi thêm lần nữa.
                                return false;
                            }}
                        >
                            <Button type='primary' icon={<UploadOutlined />} loading={busy > 0}>{t('ai.document.upload')}</Button>
                        </Upload>
                    )}
                    {rights?.writable && waiting.length > 0 && !computing && <Button onClick={makeVectors}>{t('ai.document.make_vectors')}</Button>}
                </div>}
                {!none && rights?.readable !== false && <p className={c.note}>{note}</p>}
                {rights && !rights.readable && <Alert type='info' showIcon className={c.notice} title={t('ai.document.not_readable')} />}
                <LoadFailed load={list} className={c.notice} />
                {none && <>
                    <DropFile multiple accept={KINDS} disabled={busy > 0} note={note} onPick={upload} />
                    <p className={c.below}>{t('ai.document.no_file')} <a href='/huong-dan/file-mau/quy-dinh-lam-viec.txt' download>{t('ai.document.sample_file')}</a></p>
                </>}
                {!none && rights?.readable !== false && <Table
                    rowKey='id'
                    loading={loading && !computing}
                    dataSource={data?.records}
                    pagination={{current: page, pageSize: 10, total: data?.total, onChange: setPage, hideOnSinglePage: true}}
                    locale={{emptyText: t('ai.document.empty')}}
                    columns={[
                        {title: t('ai.document.name'), minWidth: 200, render: (_, row) => <Button type='link' size='small' className={c.name} onClick={() => setReading(row)}>{row.name}</Button>},
                        {title: t('ai.document.size'), dataIndex: 'size', width: 90, align: 'right', render: value => size(value, language)},
                        {title: t('ai.document.chunks'), dataIndex: 'chunks', width: 80, align: 'right', render: value => number(value, language)},
                        {
                            title: t('ai.document.found_by'),
                            width: 140,
                            render: (_, row) => (row.vectors >= row.chunks
                                ? <Tag color='success'>{t('ai.document.by_meaning')}</Tag>
                                : <Tooltip title={row.problem}><Tag color={row.problem ? 'warning' : 'default'}>{t('ai.document.by_words')}</Tag></Tooltip>),
                        },
                        {title: t('ingest.creator'), dataIndex: 'creator', width: 100},
                        {title: t('admin.created_at'), dataIndex: 'created_at', width: 150, render: writeTime},
                        {
                            title: t('admin.action'),
                            width: 165,
                            render: (_, row) => (
                                <Space size={0}>
                                    <Button type='link' size='small' onClick={() => navigate(`/proposals${target.query}&document=${row.id}`)}>{t('ai.document.extract')}</Button>
                                    {rights?.writable && <Button type='link' size='small' danger onClick={() => remove(row)}>{t('common.action.delete')}</Button>}
                                </Space>
                            ),
                        },
                    ]}
                />}
            </div>
            {reading && <Chunks space={space} graph={graph} document={reading} onClose={() => setReading(null)} />}
            {finding && <Found space={space} graph={graph} question={finding} onClose={() => setFinding('')} />}
        </>
    );
};

export default Documents;
