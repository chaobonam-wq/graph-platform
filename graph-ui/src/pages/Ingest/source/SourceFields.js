/** Những ô cần điền của từng loại nguồn. */

import {useCallback, useState} from 'react';
import {Alert, Button, Form, Input, InputNumber, Radio, Select, Space, Switch} from 'antd';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';
import DropFile from '../../../components/DropFile';
import GraphSelect from '../../../components/GraphSelect';
import * as rules from '../../../utils/form/rules';
import {size} from '../../../utils/format/units';
import useLabels from '../../../customHook/graph/useLabels';
import useSend from '../../../customHook/request/useSend';
import {byLabel} from '../../../utils/query/search';
import c from '../index.module.scss';

const PORTS = {POSTGRESQL: 5432, MYSQL: 3306, SQLSERVER: 1433, ORACLE: 1521};
const CHARSETS = ['UTF-8', 'UTF-16', 'windows-1258', 'windows-1252'];

const at = name => ['config', name];

const Address = ({port}) => {
    const {t} = useTranslation();
    return (
        <div className={c.address}>
            <Form.Item name={at('host')} label={t('ingest.source.host')} rules={[rules.required()]}><Input placeholder='10.0.0.5' /></Form.Item>
            <Form.Item name={at('port')} label={t('ingest.source.port')} initialValue={port} rules={[rules.required()]}><InputNumber min={1} max={65535} precision={0} controls={false} /></Form.Item>
        </div>
    );
};

const Tls = () => {
    const {t} = useTranslation();
    return <Form.Item name={at('tls')} label={t('ingest.source.tls')} extra={t('ingest.source.tls_note')} valuePropName='checked'><Switch /></Form.Item>;
};

const Password = ({saved}) => {
    const {t} = useTranslation();
    return <Form.Item name='password' label={t('ingest.source.password')} extra={saved ? t('ingest.source.password_kept') : undefined}><Input.Password autoComplete='new-password' /></Form.Item>;
};

/** File, HDFS và Kafka đều chứa chữ, nên phải nói rõ đọc chữ đó thế nào. */
const FormatFields = () => {
    const {t} = useTranslation();
    const format = name => ['config', 'format', name];
    const kind = Form.useWatch(format('kind')) ?? 'CSV';
    const header = Form.useWatch(format('header')) ?? true;
    return (
        <>
            <div className={c.fields}>
                <Form.Item name={format('kind')} label={t('ingest.format.kind')} initialValue='CSV'><Radio.Group optionType='button' options={['CSV', 'JSON']} /></Form.Item>
                <Form.Item name={format('charset')} label={t('ingest.format.charset')} initialValue='UTF-8'><Select options={CHARSETS.map(value => ({value, label: value}))} /></Form.Item>
                {kind === 'CSV' && (
                    <>
                        <Form.Item name={format('delimiter')} label={t('ingest.format.delimiter')} initialValue=','>
                            <Select options={[',', ';', '\t', '|'].map(value => ({value, label: value === '\t' ? 'Tab' : value}))} />
                        </Form.Item>
                        <Form.Item name={format('quotes')} label={t('ingest.format.quotes')} initialValue valuePropName='checked'><Switch /></Form.Item>
                        <Form.Item name={format('header')} label={t('ingest.format.header')} initialValue valuePropName='checked'><Switch /></Form.Item>
                    </>
                )}
            </div>
            {kind === 'CSV' && !header && (
                <Form.Item name={format('columns')} label={t('ingest.format.columns')} extra={t('ingest.format.columns_note')} rules={[rules.required()]}>
                    <Select mode='tags' open={false} tokenSeparators={[',', ';']} />
                </Form.Item>
            )}
            {kind === 'JSON' && <p className={c.note}>{t('ingest.format.json_note')}</p>}
        </>
    );
};

/** Chỗ thả file. Máy chủ nhận xong thì đoán luôn định dạng. @param value tên file đang dùng */
const FilePicker = ({space, value}) => {
    const {t, i18n: {language}} = useTranslation();
    const form = Form.useFormInstance();
    const [upload, setUpload] = useState(null);

    const send = async file => {
        setUpload({percent: 0});
        try {
            const answer = await api.ingest.uploadFile(space, file, percent => setUpload({percent}));
            if (answer?.status !== 200) return;
            const {file: id, file_name: fileName, format} = answer.data;
            form.setFieldsValue({name: form.getFieldValue('name') || fileName, config: {file: id, file_name: fileName, format}});
            setUpload({size: answer.data.size});
        }
        finally {
            setUpload(old => (old?.size === undefined ? null : old));
        }
    };

    return (
        <DropFile
            title={value}
            note={upload?.size === undefined ? t('ingest.source.drop_note') : size(upload.size, language)}
            percent={upload?.percent}
            disabled={upload?.percent !== undefined}
            onPick={send}
        />
    );
};

/** File Excel được máy chủ đọc thẳng, không có gì để người dùng chọn. */
const isExcel = name => /\.xls[xm]$/i.test(name);

const FileFields = ({space}) => {
    const {t} = useTranslation();
    const name = Form.useWatch(at('file_name'));
    return (
        <>
            <Form.Item name={at('file_name')} rules={[{required: true, message: t('ingest.source.file_required')}]}><FilePicker space={space} /></Form.Item>
            {name && (isExcel(name) ? <p className={c.note}>{t('ingest.source.excel_note')}</p> : <FormatFields />)}
        </>
    );
};

const HdfsFields = () => {
    const {t} = useTranslation();
    return (
        <>
            <p className={c.note}>{t('ingest.source.hdfs_note')}</p>
            <Address port={9870} />
            <Form.Item name={at('path')} label={t('ingest.source.path')} rules={[rules.required()]}><Input placeholder='/data/giao-dich/2026' /></Form.Item>
            <div className={c.fields}>
                <Form.Item name={at('username')} label={t('ingest.source.username')}><Input autoComplete='off' /></Form.Item>
                <Tls />
            </div>
            <FormatFields />
        </>
    );
};

/** Nối tới cơ sở dữ liệu nào, bằng tài khoản nào. */
export const ConnectionFields = ({saved}) => {
    const {t} = useTranslation();
    const form = Form.useFormInstance();
    return (
        <>
            <div className={c.fields}>
                <Form.Item name={at('kind')} label={t('ingest.source.database_kind')} initialValue='POSTGRESQL'>
                    <Select
                        options={Object.keys(PORTS).map(value => ({value, label: t(`ingest.source.kinds.${value}`)}))}
                        onChange={kind => form.setFieldValue(at('port'), PORTS[kind])}
                    />
                </Form.Item>
                <Form.Item name={at('database')} label={t('ingest.source.database')} rules={[rules.required()]}><Input /></Form.Item>
            </div>
            <Address port={PORTS.POSTGRESQL} />
            <div className={c.fields}>
                <Form.Item name={at('username')} label={t('ingest.source.username')}><Input autoComplete='off' /></Form.Item>
                <Password saved={saved} />
            </div>
            <Tls />
        </>
    );
};

const DatabaseFields = ({space, source, readForm}) => {
    const {t} = useTranslation();
    const form = Form.useFormInstance();
    const [tables, setTables] = useState(null);
    const {busy, problem, send} = useSend();
    const whole = (Form.useWatch('reading', form) ?? 'table') === 'table';

    const list = () => send('list', () => api.ingest.getTables(space, source?.id, readForm()), setTables);
    const choose = index => {
        const {schema, table} = tables[index];
        form.setFieldsValue({config: {schema, table}});
    };

    return (
        <>
            <ConnectionFields saved={source?.has_password} />
            <Form.Item name='reading' initialValue='table'>
                <Radio.Group options={['table', 'query'].map(value => ({value, label: t(`ingest.source.by_${value}`)}))} />
            </Form.Item>
            {whole ? (
                <>
                    <Space className={c.bar}>
                        <Button onClick={list} loading={busy === 'list'}>{t('ingest.source.list_tables')}</Button>
                        {tables && (
                            <Select
                                showSearch={byLabel}
                                style={{minWidth: 300}}
                                placeholder={t('ingest.source.tables_found', {count: tables.length})}
                                options={tables.map(({schema, table}, value) => ({value, label: schema ? `${schema}.${table}` : table}))}
                                onChange={choose}
                            />
                        )}
                    </Space>
                    {problem && <Alert type='error' showIcon className={c.bar} title={problem} />}
                    <div className={c.fields}>
                        <Form.Item name={at('schema')} label={t('ingest.source.schema')} extra={t('ingest.source.schema_note')}><Input /></Form.Item>
                        <Form.Item name={at('table')} label={t('ingest.source.table')} rules={[rules.required()]}><Input /></Form.Item>
                    </div>
                </>
            ) : <Form.Item name={at('query')} label={t('ingest.source.query')} rules={[rules.required()]}><Input.TextArea rows={4} placeholder='SELECT ...' /></Form.Item>}
            <Form.Item name={at('order_by')} label={t('ingest.source.order_by')} extra={t(whole ? 'ingest.source.order_by_note' : 'ingest.source.order_by_query_note')}>
                <Select mode='tags' open={false} tokenSeparators={[',']} />
            </Form.Item>
        </>
    );
};

const KafkaFields = ({source}) => {
    const {t} = useTranslation();
    const login = Form.useWatch(at('login')) ?? 'NONE';
    return (
        <>
            <Form.Item name={at('servers')} label={t('ingest.source.servers')} extra={t('ingest.source.servers_note')} rules={[rules.required()]}><Input placeholder='10.0.0.5:9092, 10.0.0.6:9092' /></Form.Item>
            <Form.Item name={at('topic')} label='Topic' rules={[rules.required()]}><Input /></Form.Item>
            <Form.Item name={at('new_only')} label={t('ingest.source.start_at')} initialValue={false}>
                <Radio.Group options={[false, true].map(value => ({value, label: t(value ? 'ingest.source.new_messages' : 'ingest.source.all_messages')}))} />
            </Form.Item>
            <div className={c.fields}>
                <Form.Item name={at('login')} label={t('ingest.source.login')} initialValue='NONE'>
                    <Select options={['NONE', 'PLAIN', 'SCRAM_SHA_256', 'SCRAM_SHA_512'].map(value => ({value, label: value === 'NONE' ? t('ingest.source.no_login') : value.replaceAll('_', '-')}))} />
                </Form.Item>
                <Tls />
            </div>
            {login !== 'NONE' && (
                <div className={c.fields}>
                    <Form.Item name={at('username')} label={t('ingest.source.username')} rules={[rules.required()]}><Input autoComplete='off' /></Form.Item>
                    <Password saved={source?.has_password} />
                </div>
            )}
            <FormatFields />
        </>
    );
};

const GraphFields = ({space}) => {
    const {t} = useTranslation();
    const form = Form.useFormInstance();
    const graph = Form.useWatch(at('graph'), form);
    const edges = Form.useWatch(at('edges'), form) ?? false;
    const {data} = useLabels(space, graph);
    const forget = useCallback(() => form.setFieldValue(at('label'), undefined), [form]);
    return (
        <>
            <Form.Item name={at('graph')} label={t('ingest.source.graph')} rules={[rules.required()]}><GraphSelect space={space} /></Form.Item>
            <Form.Item name={at('edges')} initialValue={false}>
                <Radio.Group onChange={forget} options={[false, true].map(value => ({value, label: t(value ? 'ingest.rule.edge' : 'ingest.rule.vertex')}))} />
            </Form.Item>
            <Form.Item name={at('label')} label={t('ingest.source.label')} rules={[rules.required()]}>
                <Select showSearch={byLabel} options={(edges ? data?.edges : data?.vertices)?.map(({name}) => ({value: name, label: name}))} />
            </Form.Item>
        </>
    );
};

const FIELDS = {FILE: FileFields, HDFS: HdfsFields, DATABASE: DatabaseFields, KAFKA: KafkaFields, GRAPH: GraphFields};

export const TYPES = Object.keys(FIELDS);
/** Nối ra máy chủ khác thì chỉ quản trị không gian khai báo được. */
export const CONNECTING = ['HDFS', 'DATABASE', 'KAFKA'];

const SourceFields = ({type, ...rest}) => {
    const Fields = FIELDS[type];
    return <Fields {...rest} />;
};

export default SourceFields;
