/** Nội dung tài liệu, xem theo từng đoạn như máy chủ đã chia. */

import {useCallback, useState} from 'react';
import {Alert, Empty, Modal, Pagination} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import useLoad from '../../../customHook/request/useLoad';
import c from '../index.module.scss';

const SIZE = 10;

const Passage = ({title, content}) => (
    <section className={c.passage}>
        <h4>{title}</h4>
        <p className={c.text}>{content}</p>
    </section>
);

export const Chunks = ({space, graph, document, onClose}) => {
    const {t} = useTranslation();
    const [page, setPage] = useState(1);
    const load = useCallback(() => api.ai.getChunks(space, graph, document.id, {page_no: page, page_size: SIZE}), [document, graph, page, space]);
    const {data, loading} = useLoad(load);
    return (
        <Modal
            open
            width={820}
            title={document.name}
            loading={loading && !data}
            onCancel={onClose}
            footer={data?.total > SIZE ? <Pagination simple current={page} pageSize={SIZE} total={data.total} onChange={setPage} /> : null}
        >
            {data?.records.map(chunk => <Passage key={chunk.seq} title={t('ai.document.passage', {seq: chunk.seq})} content={chunk.content} />)}
        </Modal>
    );
};

export const Found = ({space, graph, question, onClose}) => {
    const {t} = useTranslation();
    const load = useCallback(() => api.ai.searchDocuments(space, graph, question), [graph, question, space]);
    const {data, loading} = useLoad(load);
    return (
        <Modal open width={820} title={t('ai.document.found', {text: question})} loading={loading} footer={null} onCancel={onClose}>
            {data?.words_only && <Alert type='info' showIcon className={c.notice} title={data.words_only} />}
            {data?.found.length === 0 && <Empty description={t('ai.document.nothing_found')} />}
            {data?.found.map(one => (
                <Passage key={`${one.document_id}-${one.seq}`} title={`${one.document}, ${t('ai.document.passage', {seq: one.seq})}`} content={one.content} />
            ))}
        </Modal>
    );
};
