/** Duyệt một đề xuất: xem từng đỉnh và cạnh cùng câu làm căn cứ, sửa chỗ sai, rồi nhận hoặc loại. */

import {useCallback, useMemo, useState} from 'react';
import {Alert, Button, Modal, Segmented, Skeleton, Space} from 'antd';
import {useTranslation} from 'react-i18next';
import {Link, useNavigate, useParams} from 'react-router-dom';
import * as api from '../../../../api';
import LoadFailed from '../../../../components/LoadFailed';
import PageHeader from '../../../../components/PageHeader';
import useLoad from '../../../../customHook/request/useLoad';
import useRepeat from '../../../../customHook/request/useRepeat';
import useTarget from '../../../../customHook/graph/useTarget';
import {readable} from '../../../../utils/graph/vertexText';
import useStatus from '../../useStatus';
import ItemForm from '../editor/ItemForm';
import Items, {titleOf} from './Items';
import NothingFound from './NothingFound';
import ReadingState from '../ReadingState';
import useReading from '../useReading';
import c from '../../index.module.scss';

const STATUSES = ['PENDING', 'ACCEPTED', 'REJECTED'];

const ProposalDetail = () => {
    const {t} = useTranslation();
    const {id} = useParams();
    const navigate = useNavigate();
    const {space, graph, query} = useTarget();
    const load = useCallback(() => (space && graph ? api.ai.getProposal(space, graph, id) : null), [graph, id, space]);
    const found = useLoad(load);
    const {data: proposal, failed, reload} = found;
    const {data: status} = useStatus(space, graph);
    const writable = Boolean(status?.proposals.writable);
    const {read, design, dialogs} = useReading(status);
    const reading = proposal?.status === 'READING';
    const nothing = proposal?.status === 'READY' && proposal.items.length === 0;
    useRepeat(reading, reload);
    const [shown, setShown] = useState('PENDING');
    const [chosen, setChosen] = useState([]);
    const [editing, setEditing] = useState(null);
    const [busy, setBusy] = useState(false);
    const [refused, setRefused] = useState([]);
    const items = useMemo(() => (proposal?.items ?? []).filter(item => item.status === shown), [proposal, shown]);
    const names = useMemo(() => new Map((proposal?.items ?? []).map(item => [item.id, item.name])), [proposal]);
    const titles = useMemo(() => new Map((proposal?.items ?? []).map(item => [item.id, titleOf(item, names)])), [names, proposal]);
    // Duyệt xong thì chỉ luôn chỗ xem: đỉnh đầu tiên thường là nhân vật chính của văn bản.
    const first = proposal?.status === 'READY' && proposal.pending === 0 ? proposal.items.find(item => item.kind === 'VERTEX' && item.status === 'ACCEPTED') : undefined;

    const decide = async (decision, wanted) => {
        setBusy(true);
        try {
            const answer = await api.ai.decide(space, graph, id, decision, wanted);
            if (answer?.status !== 200) return;
            setRefused(answer.data.failed);
            setChosen([]);
            reload();
        }
        finally {
            setBusy(false);
        }
    };
    const acceptAll = () => Modal.confirm({
        title: t('ai.proposal.accept_all_title', {count: proposal.pending}),
        content: t('ai.proposal.accept_all_note'),
        okText: t('ai.proposal.accept'),
        onOk: () => decide('ACCEPT', null),
    });
    const resume = async () => {
        const answer = await api.ai.resumeProposal(space, graph, id);
        if (answer?.status === 200) reload();
    };

    return (
        <>
            <PageHeader
                title={proposal?.name ?? t('ai.proposal.title')}
                onBack={() => navigate(`/proposals${query}`)}
                extra={proposal && <ReadingState proposal={proposal} />}
            />
            <div className={c.page}>
                <LoadFailed load={found} className={c.notice} />
                {!proposal && !failed && <Skeleton active />}
                {reading && <Alert type='info' showIcon className={c.notice} title={t('ai.waiting')} />}
                {proposal?.message && (
                    <Alert
                        type={proposal.status === 'STOPPED' ? 'warning' : 'info'}
                        showIcon
                        className={c.notice}
                        title={proposal.message}
                        action={writable && proposal.status === 'STOPPED' && <Button size='small' onClick={resume}>{t('ai.proposal.resume')}</Button>}
                    />
                )}
                {first && (
                    <Alert
                        type='success'
                        showIcon
                        className={c.notice}
                        title={t('ai.proposal.done_title', {count: proposal.accepted})}
                        action={<Link to={`/explore?${new URLSearchParams({space, graph, id: first.element_id, type: first.label})}`}>{t('ai.proposal.see', {name: first.name})}</Link>}
                    />
                )}
                {refused.length > 0 && (
                    <Alert
                        type='warning'
                        showIcon
                        closable={{onClose: () => setRefused([])}}
                        className={c.notice}
                        title={t('ai.proposal.refused', {count: refused.length})}
                        description={<ul className={c.refused}>{refused.slice(0, 10).map(one => <li key={one.id}>{titles.get(one.id)}. {readable(one.problem)}</li>)}</ul>}
                    />
                )}
                {nothing && <NothingFound proposal={proposal} status={status} onRead={read} onDesign={design} />}
                {proposal && !nothing && (
                    <>
                        <div className={c.bar}>
                            <Segmented
                                value={shown}
                                onChange={next => {
                                    setShown(next);
                                    setChosen([]);
                                }}
                                options={STATUSES.map(value => ({value, label: `${t(`ai.proposal.status.${value}`)} (${proposal[value.toLowerCase()]})`}))}
                            />
                            {writable && shown === 'PENDING' && (
                                <Space wrap>
                                    {chosen.length > 0 && <Button type='primary' loading={busy} onClick={() => decide('ACCEPT', chosen)}>{t('ai.proposal.accept_chosen', {count: chosen.length})}</Button>}
                                    {chosen.length > 0 && <Button disabled={busy} onClick={() => decide('REJECT', chosen)}>{t('ai.proposal.reject_chosen', {count: chosen.length})}</Button>}
                                    {chosen.length === 0 && <Button disabled={proposal.pending === 0 || reading} loading={busy} onClick={acceptAll}>{t('ai.proposal.accept_all')}</Button>}
                                </Space>
                            )}
                        </div>
                        <Items items={items} names={names} shown={shown} writable={writable} busy={busy} chosen={chosen} onChoose={setChosen} onDecide={decide} onEdit={setEditing} />
                    </>
                )}
            </div>
            {dialogs}
            {editing && (
                <ItemForm
                    space={space}
                    graph={graph}
                    proposal={id}
                    item={editing}
                    title={titles.get(editing.id)}
                    onClose={saved => {
                        setEditing(null);
                        if (saved) reload();
                    }}
                />
            )}
        </>
    );
};

export default ProposalDetail;
