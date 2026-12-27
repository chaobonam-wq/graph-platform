/** Phần 3D nặng nên nằm riêng, chỉ tải khi người dùng mở. Cảnh do {@link openScene} dựng, ở đây chỉ lo chữ và chú giải. */

import {useEffect, useMemo, useRef} from 'react';
import {Button} from 'antd';
import {CompressOutlined, ExpandOutlined} from '@ant-design/icons';
import {useTranslation} from 'react-i18next';
import useFullScreen from '../../../customHook/ui/useFullScreen';
import {EDGELABEL_TYPE} from '../../../utils/config/constants';
import {readable} from '../../../utils/graph/vertexText';
import c from './index.module.scss';
import {openScene} from './scene';
import {detailsHtml, escapeTooltipHtml} from './utils';

const DEFAULT_COLOR = '#0a9aa6';

/** Mỗi loại đỉnh một dòng, loại nhiều đỉnh nhất đứng trước. */
const kindsOf = nodes => {
    const kinds = new Map();
    nodes.forEach(({itemType, style}) => {
        const kind = kinds.get(itemType) ?? {name: readable(itemType), color: style?.fill ?? DEFAULT_COLOR, count: 0};
        kind.count += 1;
        kinds.set(itemType, kind);
    });
    return [...kinds.values()].filter(({name}) => name).sort((one, other) => other.count - one.count);
};

const tipsFor = t => {
    const html = (title, tag, properties) => `<div class="${c.tooltip}"><strong>${escapeTooltipHtml(title)}</strong>`
        + `${tag ? `<small>${escapeTooltipHtml(tag)}</small>` : ''}${detailsHtml(properties, title)}</div>`;
    const family = {[EDGELABEL_TYPE.PARENT]: 'parent', [EDGELABEL_TYPE.SUB]: 'sub'};
    return {
        node: ({label, itemType, properties}) => html(label, readable(itemType), properties),
        link: ({label, edgeLabelType, properties}) => html(readable(label),
            family[edgeLabelType] && t(`analysis.canvas.canvas_3d.edge_label_type.${family[edgeLabelType]}`), properties),
    };
};

const Renderer = ({data}) => {
    const {t} = useTranslation();
    const night = useRef(null);
    const stage = useRef(null);
    const [full, toggleFull] = useFullScreen(night);
    const kinds = useMemo(() => kindsOf(data.nodes), [data]);

    useEffect(() => {
        // Thư viện ghi tọa độ và nối thẳng đối tượng vào dữ liệu, nên đưa cho nó bản riêng.
        const nodes = data.nodes.map(node => ({...node}));
        const links = data.edges.map(({metaConfig = {}, ...edge}) => ({...edge,
            hasArrow: Boolean(metaConfig.style?.with_arrow), edgeLabelType: metaConfig.edgelabel_type}));
        const still = globalThis.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
        return openScene(stage.current, {nodes, links}, tipsFor(t), still);
    }, [data, t]);

    return (
        <div className={c.night} ref={night}>
            <div className={c.stage} ref={stage} />
            {kinds.length > 0 && (
                <ul className={c.kinds}>
                    {kinds.map(({name, color, count}) => (
                        <li key={name}><i style={{background: color, boxShadow: `0 0 8px ${color}`}} />{name}<b>{count}</b></li>
                    ))}
                </ul>
            )}
            <Button className={c.full} type='text' icon={full ? <CompressOutlined /> : <ExpandOutlined />} onClick={toggleFull}
                aria-label={t(`analysis.canvas.canvas_3d.${full ? 'exit_full_screen' : 'full_screen'}`)}
                title={t(`analysis.canvas.canvas_3d.${full ? 'exit_full_screen' : 'full_screen'}`)} />
            <span className={c.guide}>{t('analysis.canvas.canvas_3d.guide')}</span>
        </div>
    );
};

export default Renderer;
