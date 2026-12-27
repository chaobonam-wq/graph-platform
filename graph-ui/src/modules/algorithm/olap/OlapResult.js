/** Xem các lần chạy thuật toán trên toàn đồ thị: tiến độ, tóm tắt, từng trang kết quả và hình của trang đó. */

import {useCallback, useContext, useEffect, useMemo, useState} from 'react';
import {Alert, Button, Empty, Progress, Select, Spin, Table} from 'antd';
import {DownloadOutlined} from '@ant-design/icons';
import {format} from 'date-fns';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../../api';
import {adaptHubbleGraph} from '../../../visualization/hubble/adapter';
import {GraphCanvas} from '../../../visualization/react';
import {took} from '../../../utils/format/units';
import {plainNumbers} from '../../../utils/format/plainNumbers';
import {nameOf, readable} from '../../../utils/graph/vertexText';
import GraphAnalysisContext from '../../Context';
import {olapAlgorithm} from '../algorithmsForm/algorithms';
import {explain} from '../algorithmsForm/request';
import {readableId} from '../algorithmsForm/runText';
import c from './index.module.scss';
import {byLabel} from '../../../utils/query/search';
import {KIND_COLORS} from '../../../styles/palette';

const TEXT = 'analysis.algorithm.olap';
const PAGE_SIZE = 20;
const AGAIN_AFTER = 1000;
const LAYOUT = {type: 'force'};
/** Tám màu mà người mù màu cũng phân biệt được. Từ nhóm thứ chín thì tô xám, vì thêm màu nữa sẽ lẫn với màu đã có. */
const GROUP_COLORS = KIND_COLORS.slice(0, 8);
const OTHER_COLOR = '#9fb0b2';

/** Kết quả là vector cho máy so sánh, không có dòng nào để người đọc. */
const VECTORS = 'fastrp';

const running = run => ['NEW', 'RUNNING'].includes(run?.status);
const show = (number, language = 'en-US') => number.toLocaleString(language, Number.isInteger(number) ? undefined : {maximumSignificantDigits: 6});

/**
 * Một giá trị viết cho người đọc. Danh sách là đường đi, trừ khi mỗi đỉnh một dòng: khi đó nó là các nhóm của đỉnh.
 *
 * @param named đổi ID của đỉnh thành tên. Nhóm cũng được gọi theo ID của một đỉnh trong nhóm
 */
export const showValue = (value, {on_vertices: onVertices, summary} = {}, named = String, language) => {
    if (typeof value === 'number') return show(value, language);
    if (!Array.isArray(value)) return named(value);
    if (summary?.columns) return value.map((id, i) => `${summary.columns[i]}: ${named(id)}`).join(', ');
    return value.map(named).join(onVertices ? ', ' : ' → ');
};

/** Tên của các đỉnh có trong hình; đỉnh khác thì đành viết ID. */
export const namesIn = (view, kinds = []) => {
    const names = new Map((view?.vertices ?? []).map(vertex => (
        [String(vertex.id), nameOf(vertex, kinds.find(({name}) => name === vertex.label))])));
    return id => names.get(String(id)) ?? readableId(id);
};

/** Mỗi đỉnh kèm danh sách những đỉnh giống nó: nối chúng lại, nếu không thì hình chỉ là các chấm rời rạc. */
const link = ({vertices, edges}, records, label) => {
    const ids = new Map(vertices.map(({id}) => [String(id), id]));
    const pairs = new Map(records.flatMap(({vertex, value}) => [value].flat().map(other => [String(vertex), String(other)]))
        .filter(pair => pair.every(id => ids.has(id))).map(pair => [[...pair].sort().join('\n'), pair]));
    return {vertices, edges: [...edges, ...[...pairs].map(([key, [from, to]]) => (
        {id: `${label} ${key}`, label, source: ids.get(from), target: ids.get(to), properties: {}}))]};
};

/** Đỉnh có số thì to nhỏ theo số; đỉnh có tên nhóm thì tô màu theo nhóm. */
export const picture = (view, records, run, named = String, {language, like} = {}) => {
    const graph = view || {vertices: [], edges: []};
    if (run?.on_vertices && olapAlgorithm(run.algorithm)?.column) return adaptHubbleGraph(link(graph, records, like));
    const data = adaptHubbleGraph(graph);
    if (!run?.on_vertices) return data;
    const values = new Map(records.map(({vertex, value}) => [String(vertex), value]));
    const numbers = [...values.values()].filter(value => typeof value === 'number');
    const least = Math.min(...numbers);
    const range = Math.max(...numbers) - least;
    const groups = [...new Set([...values.values()].filter(value => typeof value !== 'number').map(String))];
    return {...data, nodes: data.nodes.map(node => {
        const value = values.get(String(node.data.raw.id));
        const style = {...node.style, labelText: `${named(node.data.raw.id)}\n${showValue(value, run, named, language)}`};
        if (typeof value === 'number') style.size = 24 + (range > 0 ? 40 * (value - least) / range : 0);
        else style.fill = GROUP_COLORS[groups.indexOf(String(value))] ?? OTHER_COLOR;
        return {...node, style};
    })};
};

/**
 * @param kinds các loại đỉnh, để biết thuộc tính nào là tên
 * @param onEnd gọi khi một lần chạy đang theo dõi vừa kết thúc
 */
const OlapResult = ({taskId, onSelect, kinds, onEnd}) => {
    const {t, i18n: {language}} = useTranslation();
    const {graphSpace, graph} = useContext(GraphAnalysisContext);
    const [runs, setRuns] = useState();
    const [run, setRun] = useState();
    const [page, setPage] = useState(1);
    const [rows, setRows] = useState();
    const [label, setLabel] = useState();
    const [error, setError] = useState();
    const [attempt, setAttempt] = useState(0);
    const id = taskId ?? runs?.[0]?.id;

    const showRun = useCallback(({algorithm, create_time: time, status}) => [
        t(`${TEXT}.name.${algorithm}`), format(new Date(time), 'dd/MM HH:mm:ss'), t(`${TEXT}.status.${status}`),
    ].join(' · '), [t]);

    useEffect(() => {
        if (!graphSpace || !graph) return undefined;
        let active = true;
        api.analysis.getOlapRuns(graphSpace, graph).then(response => {
            if (active) setRuns(response?.data?.records || []);
        }).catch(() => active && setRuns([]));
        return () => { active = false; };
    }, [graph, graphSpace, taskId, run?.status]);

    // Hỏi lại đều đặn cho tới khi việc kết thúc.
    useEffect(() => {
        setRun();
        setRows();
        setPage(1);
        setLabel();
        setError();
        if (!id) return undefined;
        let active = true;
        let timer;
        let followed = false;
        const load = async () => {
            try {
                const response = await api.analysis.getOlapRun(graphSpace, graph, id);
                if (!active) return;
                if (response?.status !== 200) throw new Error(response?.message);
                setRun(plainNumbers(response.data));
                if (running(response.data)) timer = setTimeout(load, AGAIN_AFTER);
                else if (followed) onEnd?.();
                followed = true;
            } catch (e) {
                if (active) setError(e.message || t(`${TEXT}.failed_to_load`));
            }
        };
        load();
        return () => {
            active = false;
            clearTimeout(timer);
        };
    }, [attempt, graph, graphSpace, id, onEnd, t]);

    // Vừa chuyển sang lần chạy khác thì `run` vẫn là lần cũ cho tới khi tải xong.
    const readableRows = run?.algorithm !== VECTORS && run?.rows > 0;
    const total = String(run?.id) === String(id) && readableRows ? run.rows : undefined;
    useEffect(() => {
        if (!total) return undefined;
        let active = true;
        api.analysis.getOlapRows(graphSpace, graph, id, {page_no: page, page_size: PAGE_SIZE, label}).then(response => {
            if (!active) return;
            if (response?.status === 200) setRows({view: response.data.graph_view, records: plainNumbers(response.data.page.records), total: response.data.page.total,
                number: page, label});
            else setError(response?.message);
        }).catch(e => active && setError(e.message));
        return () => { active = false; };
    }, [graph, graphSpace, id, label, page, total]);

    const kindOf = useMemo(() => new Map((rows?.view?.vertices ?? []).map(vertex => [String(vertex.id), readable(vertex.label)])), [rows]);
    // Đồ thị nhiều loại đỉnh thì bảng xếp hạng trộn lẫn hết, phải nói rõ và cho lọc.
    const mixed = Boolean(run?.on_vertices) && kinds?.length > 1;
    const named = useMemo(() => namesIn(rows?.view, kinds), [kinds, rows]);
    const data = useMemo(() => rows && picture(rows.view, rows.records, run, named, {language, like: t(`${TEXT}.similar`)}),
        [language, named, rows, run, t]);
    // Kết quả là chữ thì đó là tên nhóm, như ở Louvain; là số thì đó là điểm.
    const heading = olapAlgorithm(run?.algorithm)?.column;
    const grouped = Boolean(run?.on_vertices) && [rows?.records?.[0]?.value].flat().some(value => typeof value === 'string');
    const cancel = useCallback(async () => {
        await api.analysis.abortAsyncTask(graphSpace, graph, id);
        setAttempt(value => value + 1);
    }, [graph, graphSpace, id]);

    const columns = useMemo(() => [
        {title: '#', width: 64, render: (_, __, index) => (page - 1) * PAGE_SIZE + index + 1},
        ...(run?.on_vertices ? [{title: t(`${TEXT}.vertex`), dataIndex: 'vertex', render: named}] : []),
        ...(mixed ? [{title: t(`${TEXT}.kind`), key: 'kind', render: (_, {vertex}) => kindOf.get(String(vertex))}] : []),
        {title: t(`${TEXT}.${heading ?? (grouped ? 'group' : run?.on_vertices ? 'value' : 'path')}`), dataIndex: 'value',
            render: value => showValue(value, run, named, language)},
    ], [grouped, heading, kindOf, language, mixed, named, page, run, t]);

    const renderRun = () => {
        if (error) {
            return <Alert type='error' showIcon title={error} action={(
                <Button size='small' onClick={() => setAttempt(value => value + 1)}>{t(`${TEXT}.retry`)}</Button>
            )} />;
        }
        if (!run) return <Spin className={c.center} />;
        if (running(run)) {
            return (
                <div className={c.center}>
                    <Progress type='circle' percent={run.progress} />
                    <p>{t(`${TEXT}.${run.status === 'NEW' ? 'waiting' : 'computing'}`)}</p>
                    <Button onClick={cancel}>{t(`${TEXT}.cancel`)}</Button>
                </div>
            );
        }
        if (run.status !== 'SUCCESS') {
            return <Alert type={run.status === 'FAILED' ? 'error' : 'warning'} showIcon title={explain(run.message, olapAlgorithm(run.algorithm), t) || t(`${TEXT}.cancelled`)} />;
        }
        const {columns: _names, ...summary} = run.summary || {};
        const write = run.algorithm === VECTORS ? readable : String;
        const facts = [
            ...Object.entries(summary).map(([key, value]) => (
                [key, typeof value === 'boolean' ? t(`common.verify.${value ? 'yes' : 'no'}`) : showValue(value, run, write, language)])),
            ['duration', took(run.duration, t, language)],
        ];
        return (
            <>
                <dl className={c.facts}>
                    {facts.map(([key, value]) => <div key={key}><dt>{t(`${TEXT}.summary.${key}`)}</dt><dd>{value}</dd></div>)}
                </dl>
                {run.rows === null && <Alert type='warning' showIcon title={t(`${TEXT}.expired`)} />}
                {run.rows === 0 && <Empty description={t(`${TEXT}.empty`)} />}
                {run.algorithm === VECTORS && run.rows > 0 && (
                    <Alert type='success' showIcon title={t(`${TEXT}.vectors`)}
                        action={<Link to={`/explore?${new URLSearchParams({space: graphSpace, graph})}`}>{t(`${TEXT}.open_explore`)}</Link>} />
                )}
                {readableRows && (
                    <div className={c.panes}>
                        <Table size='small' rowKey={(_, index) => index} columns={columns} dataSource={rows?.records}
                            loading={rows?.number !== page || rows?.label !== label} scroll={{y: 'max(200px, calc(var(--analysis-result-height) - 260px))'}}
                            pagination={{current: page, pageSize: PAGE_SIZE, total: rows?.total ?? run.rows, onChange: setPage, showSizeChanger: false, size: 'small'}} />
                        <div className={c.canvas}>
                            {data && <GraphCanvas data={data} datasetKey={`${id}-${rows.label ?? ''}-${rows.number}`} preset='preview' layout={LAYOUT}
                                style={{height: '100%'}} />}
                        </div>
                    </div>
                )}
                {run.on_vertices && <p className={c.about}>{t(`${TEXT}.use_in_query`, {property: `~${run.algorithm}`})}</p>}
            </>
        );
    };

    if (!graph || runs?.length === 0 && !taskId) {
        return <div className={c.result}><Empty className={c.center} description={t('analysis.algorithm.olap.guide')} /></div>;
    }
    return (
        <div className={c.result}>
            <div className={c.header}>
                <Select className={c.runs} value={id} onChange={onSelect} aria-label={t(`${TEXT}.runs`)}
                    options={(runs || []).map(item => ({value: item.id, label: showRun(item.id === run?.id ? run : item)}))} />
                {readableRows && mixed && (
                    <Select showSearch={byLabel} className={c.kind} allowClear value={label} placeholder={t(`${TEXT}.every_kind`)} aria-label={t(`${TEXT}.kind`)}
                        options={kinds.map(({name}) => ({value: name, label: readable(name)}))}
                        onChange={value => { setLabel(value); setPage(1); }} />
                )}
                {readableRows && <Button icon={<DownloadOutlined />} href={api.analysis.olapCsvUrl(graphSpace, graph, id)}>
                    {t(`${TEXT}.download`)}
                </Button>}
            </div>
            {renderRun()}
        </div>
    );
};

export default OlapResult;
