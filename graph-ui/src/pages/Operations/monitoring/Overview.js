/** Máy chủ đang khỏe hay yếu: vài con số lúc này và bốn đường của một giờ gần nhất. */

import {useCallback, useEffect, useMemo, useState} from 'react';
import {Alert, Button, Segmented, Skeleton, Table} from 'antd';
import {ReloadOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import {Link} from 'react-router-dom';
import * as api from '../../../api';
import LoadFailed from '../../../components/LoadFailed';
import useLoad from '../../../customHook/request/useLoad';
import LineChart from './LineChart';
import {number, percent, size, span} from '../../../utils/format/units';
import {writeExactTime} from '../../../utils/format/moment';
import c from '../index.module.scss';

const EVERY = 10_000;

const Tile = ({title, value, note}) => <div className={c.tile}><span>{title}</span><strong>{value}</strong><small>{note}</small></div>;

const Overview = () => {
    const {t, i18n} = useTranslation();
    const {language} = i18n;
    const [view, setView] = useState('chart');
    const load = useCallback(() => api.operations.getOverview(), []);
    const overview = useLoad(load);
    const {data, failed, loading, reload} = overview;

    useEffect(() => {
        const timer = window.setInterval(() => document.visibilityState === 'visible' && reload(), EVERY);
        return () => window.clearInterval(timer);
    }, [reload]);

    const charts = useMemo(() => [
        {key: 'cpu', format: value => percent(value, language), max: 1},
        {key: 'heap', format: value => size(value, language), max: data ? Number(data.heap_max) : undefined},
        {key: 'requests', format: value => number(value, language)},
        {key: 'milliseconds', format: value => `${number(value, language)} ms`},
    ], [data, language]);
    const samples = useMemo(() => data?.samples ?? [], [data]);
    const points = useMemo(() => Object.fromEntries(charts.map(({key}) => [key, samples.map(sample => [sample.time.replace(' ', 'T'), Number(sample[key])])])), [charts, samples]);

    if (!data) {
        return failed ? <LoadFailed load={overview} /> : <Skeleton active />;
    }
    const last = samples.at(-1);
    const {disk, database, tasks} = data;
    const databaseName = database.product.split(' ')[0];

    return (
        <>
            <div className={c.bar}>
                <Segmented
                    value={view}
                    onChange={setView}
                    options={['chart', 'table'].map(value => ({value, label: t(`admin.monitor.${value}`)}))}
                />
                <span className={c.push}>{t('admin.monitor.uptime', {time: span(data.uptime, t), java: data.java.split('+')[0]})}</span>
                <Button icon={<ReloadOutlined />} loading={loading} onClick={reload}>{t('admin.refresh')}</Button>
            </div>
            {failed && <Alert type='warning' showIcon title={t('admin.monitor.stale')} style={{marginBottom: 16}} />}
            {!database.alive && <Alert type='error' showIcon title={t('admin.monitor.database_down')} style={{marginBottom: 16}} />}
            {data.heap_kept > 0.8 && <Alert type='warning' showIcon title={t('admin.monitor.memory_low', {part: percent(data.heap_kept, language)})} style={{marginBottom: 16}} />}
            {disk.free < disk.total * 0.1 && <Alert type='warning' showIcon title={t('admin.monitor.disk_low', {free: size(disk.free, language)})} style={{marginBottom: 16}} />}
            <div className={c.tiles}>
                <Tile title={t('admin.monitor.cpu')} value={last ? percent(last.cpu, language) : '…'} note={t('admin.monitor.processors', {count: data.processors})} />
                <Tile title={t('admin.monitor.heap')} value={size(data.heap, language)} note={t('admin.monitor.of', {total: size(data.heap_max, language)})} />
                <Tile title={t('admin.monitor.disk')} value={size(disk.free, language)} note={t('admin.monitor.of', {total: size(disk.total, language)})} />
                <Tile title={t('admin.monitor.running')} value={data.running} note={t('admin.monitor.tasks', {running: tasks.RUNNING, waiting: tasks.NEW})} />
                <Tile title={t('admin.monitor.failed_tasks')} value={tasks.FAILED} note={tasks.FAILED > 0 ? <Link to='/operations/running'>{t('admin.monitor.see_failed')}</Link> : t('admin.monitor.last_day')} />
                <Tile title={t('admin.monitor.graphs')} value={data.graphs} note={t('admin.monitor.database', {name: databaseName, ms: database.milliseconds})} />
            </div>
            {view === 'chart' ? (
                <div className={c.charts}>
                    {charts.map(({key, format, max}) => (
                        <section key={key}>
                            <h3>{t(`admin.monitor.${key}`)}</h3>
                            <p>{t(`admin.monitor.${key}_note`)}</p>
                            <LineChart points={points[key]} format={format} max={max} label={t(`admin.monitor.${key}`)} />
                        </section>
                    ))}
                </div>
            ) : (
                <Table
                    size='small'
                    rowKey='time'
                    dataSource={samples.toReversed()}
                    pagination={{pageSize: 12}}
                    columns={[
                        {title: t('admin.audit.time'), dataIndex: 'time', render: writeExactTime},
                        ...charts.map(({key, format}) => ({title: t(`admin.monitor.${key}`), dataIndex: key, align: 'right', render: format})),
                        {title: t('admin.monitor.errors'), dataIndex: 'errors', align: 'right'},
                        {title: t('admin.monitor.running'), dataIndex: 'running', align: 'right'},
                    ]}
                />
            )}
        </>
    );
};

export default Overview;
