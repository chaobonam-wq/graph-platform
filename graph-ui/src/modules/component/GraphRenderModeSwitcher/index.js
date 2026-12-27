/** Nút chuyển giữa hình phẳng và hình 3D, luôn nằm trên thanh công cụ của hình. */

import {Segmented} from 'antd';
import {useTranslation} from 'react-i18next';
import {GRAPH_RENDER_MODE} from '../../../utils/config/constants';

const {CANVAS2D, CANVAS3D} = GRAPH_RENDER_MODE;

const GraphRenderModeSwitcher = ({disabled, value = CANVAS2D, onChange}) => {
    const {t} = useTranslation();
    return (
        <Segmented
            aria-label={t('analysis.canvas.render_mode')}
            disabled={disabled}
            value={value}
            options={[{label: '2D', value: CANVAS2D}, {label: '3D', value: CANVAS3D}]}
            onChange={onChange}
        />
    );
};

export default GraphRenderModeSwitcher;
