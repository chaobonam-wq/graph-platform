/** Danh sách thuật toán theo nhóm, mỗi thuật toán một khung nhập tham số. */

import {useCallback, useContext, useMemo, useState} from 'react';
import {Button, Empty} from 'antd';
import {
    ApartmentOutlined, ClusterOutlined, DeploymentUnitOutlined, NodeIndexOutlined, RiseOutlined, ShareAltOutlined, SwapOutlined,
} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import GraphAnalysisContext from '../../Context';
import AlgorithmNameHeader from './AlgorithmNameHeader';
import AlgorithmPanel, {AlgorithmPanelGroup, useOpenPanel} from './AlgorithmPanel';
import {AlgorithmPersistenceContext} from './algorithmFormPersistence';
import {Fields, More} from './Field';
import Form from './PersistentForm';
import {startValues, toRequest} from './request';
import c from './AlgorithmForms.module.scss';

const ICONS = {
    neighbors: <DeploymentUnitOutlined />, paths: <NodeIndexOutlined />, similarity: <SwapOutlined />, importance: <RiseOutlined />,
    communities: <ClusterOutlined />, distance: <ApartmentOutlined />, structure: <ShareAltOutlined />,
};

/** Bỏ dấu và chữ hoa, để gõ "duong di" cũng tìm được "Đường đi". */
const plain = text => text.normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/gi, 'd').toLowerCase();

const AlgorithmForm = ({id, algorithm, title, about, icon, search, schema, selected, onRun}) => {
    const {t} = useTranslation();
    const {graph} = useContext(GraphAnalysisContext);
    const [form] = Form.useForm();
    const open = useOpenPanel();
    const [running, setRunning] = useState(false);
    const {fields, more} = algorithm;
    const start = useMemo(() => startValues([...fields, ...more]), [fields, more]);

    const submit = useCallback(async values => {
        setRunning(true);
        try {
            await onRun(algorithm, toRequest([...fields, ...more], values));
        } finally {
            setRunning(false);
        }
    }, [algorithm, fields, more, onRun]);
    const run = useCallback(event => {
        event.stopPropagation();
        form.submit();
    }, [form]);

    return (
        <AlgorithmPanel forceRender title={(
            <AlgorithmNameHeader icon={icon} name={title} search={search} description={about} isRunning={running} isDisabled={!graph}
                onRun={run} selected={selected} />
        )}
        >
            <p className={c.about}>{about}</p>
            <Form name={id} form={form} layout='vertical' initialValues={start} onFinish={submit} onFinishFailed={open}
                isDisabled={!graph} isRunning={running}
            >
                <Fields fields={fields} schema={schema} />
                <More fields={more} schema={schema} />
                {/* Không để htmlType='submit': nhấn Enter để chọn một đỉnh sẽ chạy luôn khi chưa nhập xong. */}
                <Button type='primary' block onClick={form.submit} loading={running} disabled={!graph}>{t('analysis.algorithm.run')}</Button>
            </Form>
        </AlgorithmPanel>
    );
};

/**
 * @param engine `oltp` là chạy từ vài đỉnh, `olap` là tính trên toàn đồ thị
 * @param opened tên thuật toán có khung mở sẵn
 */
const AlgorithmForms = ({engine, groups, search, schema, current, opened, onRun}) => {
    const {t} = useTranslation();
    const text = (kind, name) => t(`analysis.algorithm.${engine}.${kind}.${name}`);
    const wanted = plain(search.trim());
    const shown = groups
        .map(group => ({...group, items: group.items.filter(({name}) => plain(`${name} ${text('name', name)}`).includes(wanted))}))
        .filter(group => group.items.length > 0);

    if (shown.length === 0) return <Empty description={t('analysis.algorithm.no_match')} />;
    return shown.map(({key, items}) => (
        <div key={key}>
            <div className={c.group}>{t(`analysis.algorithm.group.${key}`)}</div>
            <AlgorithmPanelGroup className={c.forms} first={opened && `${engine}.${opened}`}>
                {items.map(algorithm => (
                    <AlgorithmPersistenceContext.Provider key={algorithm.name} value={`${engine}.${algorithm.name}`}>
                        <AlgorithmForm id={`${engine}-${algorithm.name}`} algorithm={algorithm} icon={ICONS[key]} title={text('name', algorithm.name)}
                            about={text('about', algorithm.name)} search={search} schema={schema}
                            selected={current === algorithm.name} onRun={onRun} />
                    </AlgorithmPersistenceContext.Provider>
                ))}
            </AlgorithmPanelGroup>
        </div>
    ));
};

export default AlgorithmForms;
