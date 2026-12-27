/** Một đại lượng thay đổi theo thời gian. Mỗi biểu đồ một đường, nên không cần chú giải. */

import {useEffect, useRef} from 'react';
import * as echarts from 'echarts/core';
import {LineChart as Line} from 'echarts/charts';
import {GridComponent, TooltipComponent} from 'echarts/components';
import {SVGRenderer} from 'echarts/renderers';
import c from '../index.module.scss';

echarts.use([Line, GridComponent, TooltipComponent, SVGRenderer]);

const COLOR = '#0b6e75';
const INK = '#4a6064';
const GRID = '#e3ecec';

/**
 * @param points các cặp [thời điểm, giá trị]
 * @param format cách viết giá trị ở trục và ở khung chú thích
 * @param max trần của trục dọc, bỏ trống thì tự chọn
 */
const LineChart = ({points, format, max, label}) => {
    const element = useRef(null);
    const chart = useRef(null);

    useEffect(() => {
        chart.current = echarts.init(element.current, null, {renderer: 'svg'});
        const resize = new ResizeObserver(() => chart.current?.resize());
        resize.observe(element.current);
        return () => {
            resize.disconnect();
            chart.current.dispose();
            chart.current = null;
        };
    }, []);

    useEffect(() => {
        chart.current.setOption({
            animation: false,
            grid: {left: 4, right: 12, top: 14, bottom: 4, containLabel: true},
            tooltip: {trigger: 'axis', valueFormatter: format, axisPointer: {type: 'line', lineStyle: {color: INK}}},
            xAxis: {type: 'time', splitNumber: 4, minInterval: 60_000, axisLabel: {color: INK, hideOverlap: true, formatter: '{HH}:{mm}'}, axisLine: {lineStyle: {color: GRID}}, axisTick: {show: false}},
            yAxis: {type: 'value', min: 0, max, interval: max && max / 4, splitNumber: 3, axisLabel: {color: INK, formatter: format}, splitLine: {lineStyle: {color: GRID}}},
            series: [{type: 'line', name: label, data: points, showSymbol: points.length < 2, symbolSize: 8, lineStyle: {width: 2, color: COLOR}, itemStyle: {color: COLOR}, areaStyle: {color: COLOR, opacity: 0.08}}],
        });
    }, [format, label, max, points]);

    return <div ref={element} className={c.chart} role='img' aria-label={label} />;
};

export default LineChart;
