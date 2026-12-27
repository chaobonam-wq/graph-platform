/** Hình vẽ nhỏ của vài đỉnh và cạnh, để xem ngay cạnh nội dung khác. Muốn sửa hay mở rộng thì dùng trang truy vấn. */

import {useMemo} from 'react';
import {useTranslation} from 'react-i18next';
import {adaptAnalysisGraph} from '../../utils/graph/analysisGraphData';
import {readable, writeField} from '../../utils/graph/vertexText';
import {GraphCanvas} from '../../visualization/react';
import c from './index.module.scss';

/** Khung này rộng hơn cao, nên kéo các đỉnh về đường nằm ngang mạnh hơn. Để đều thì vài đỉnh có khi xếp thành cột dọc bé tí. */
const LAYOUT = {type: 'd3-force', options: {x: {strength: 0.04}, y: {strength: 0.2}}};

const Tip = ({data: {raw}}) => (
    <>
        <strong>{readable(raw.label)}</strong>
        {Object.entries(raw.properties ?? {}).map(([key, value]) => <div key={key}>{readable(key)}: {writeField(key, value)}</div>)}
    </>
);

/** Hình nằm giữa trang: lăn chuột là để cuộn trang, nên muốn phóng to thì giữ thêm Ctrl. Không vậy thì trang kẹt lại còn hình co mất. */
const letPageScroll = event => {
    if (!event.ctrlKey && !event.metaKey) event.stopPropagation();
};

/**
 * @param graph các đỉnh và cạnh, đúng như máy chủ trả về
 * @param tall hình có nhiều thứ, cần chỗ rộng hơn
 * @param onPick nhận đỉnh vừa được bấm vào
 * @param labels các loại đỉnh và loại cạnh, để vẽ đúng màu và chữ mà người dùng đã chọn trong schema
 * @param focus ID của đỉnh cần tô nổi, là đỉnh mà người dùng đang xem
 */
const GraphPicture = ({graph, labels, id, tall, focus, onPick}) => {
    const {t} = useTranslation();
    const data = useMemo(() => adaptAnalysisGraph({vertices: graph.vertices ?? [], edges: graph.edges ?? []},
        {vertexMeta: labels?.vertices, edgeMeta: labels?.edges}, {}, {startNodes: focus === undefined ? [] : [focus]}), [focus, graph, labels]);
    return (
        <div className={`${c.picture} ${tall ? c.tall : ''}`} onWheelCapture={letPageScroll}>
            <GraphCanvas
                data={data}
                datasetKey={id}
                layout={LAYOUT}
                preset='interactive'
                style={{height: '100%'}}
                tooltip={event => <Tip data={event.data} />}
                onClick={onPick && (event => event.kind === 'node' && onPick(event.data.raw))}
                aria-label={t('analysis.canvas.graph_canvas')}
            />
            <span className={c.hint}>{t('analysis.canvas.picture_hint')}</span>
        </div>
    );
};

export default GraphPicture;
