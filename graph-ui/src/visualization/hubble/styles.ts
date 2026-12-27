/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with this
 * work for additional information regarding copyright ownership. The ASF
 * licenses this file to You under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations
 * under the License.
 */

import type {GraphStyle} from '../model/types';
import {resolveIconName} from '../../utils/config/iconNames';
import {KIND_COLORS, inkOn} from '../../styles/palette';
import theme from '../../styles/theme';

export type HubbleStyle = Record<string, unknown>;
const nodeSizes = new Map([['TINY', 16], ['SMALL', 26], ['NORMAL', 36], ['BIG', 46], ['HUGE', 58]]);
const edgeSizes = new Map([['THICK', 0.8], ['NORMAL', 1.4], ['FINE', 2.4]]);
const largest = (size: number | number[]): number => Array.isArray(size) ? Math.max(...size) : size;
export const normalizeIcon = (value: unknown): string | undefined => resolveIconName(value, '') || undefined;
export const asRecord = (value: unknown): Record<string, unknown> =>
    value !== null && typeof value === 'object' && !Array.isArray(value) ? value as Record<string, unknown> : {};
const number = (value: unknown, fallback: number): number =>
    typeof value === 'number' && Number.isFinite(value) ? value : fallback;
/** Chữ trên hình cùng phông với cả trang, nếu không dấu tiếng Việt trên hình trông khác hẳn. */
const FONT = theme.token.fontFamily;
const text = (value: unknown, fallback: string): string => typeof value === 'string' ? value : fallback;
const sizes = (value: unknown, fallback: number): number | number[] => {
    if (Array.isArray(value) && value.length > 0 && value.every(item => typeof item === 'number' && Number.isFinite(item))) {
        return value as number[];
    }
    return number(value, fallback);
};
const copyLabelStyle = (source: Record<string, unknown>, target: GraphStyle): void => {
    for (const [oldKey, newKey] of [['fill', 'labelFill'], ['fontSize', 'labelFontSize'],
        ['fontFamily', 'labelFontFamily'], ['fontWeight', 'labelFontWeight']] as const) {
        const value = source[oldKey];
        if (typeof value === 'string' || (typeof value === 'number' && Number.isFinite(value))) {
            target[newKey] = value;
        }
    }
};

/** Converts persisted Hubble/G6 4 presentation fields once, without editing the persisted record. */
export const nodeStyle = (persisted: HubbleStyle, customized: HubbleStyle, label: string): GraphStyle => {
    const oldStyle = asRecord(customized.style);
    const labelConfig = asRecord(customized.labelCfg);
    const icon = asRecord(customized.icon);
    const size = sizes(customized.size, nodeSizes.get(text(persisted.size, 'NORMAL')) ?? 36);
    const fill = text(oldStyle.fill, text(persisted.color, KIND_COLORS[0]));
    // Hình tròn đặc màu, viền trắng để tách khỏi cạnh và khỏi hình bên cạnh.
    const style: GraphStyle = {
        size,
        fill,
        stroke: text(oldStyle.stroke, '#ffffff'),
        lineWidth: number(oldStyle.lineWidth, 2),
        fillOpacity: number(oldStyle.fillOpacity, 1),
        strokeOpacity: number(oldStyle.strokeOpacity, 1),
        labelText: label,
        labelPlacement: text(labelConfig.position, 'bottom'),
        labelFill: '#16282b',
        labelFontFamily: FONT,
        labelFontSize: 12,
        labelFontWeight: 500,
        iconFontSize: number(icon.fontSize, Math.round(largest(size) / 2)),
        iconFill: text(icon.fill, inkOn(fill)),
    };
    copyLabelStyle(asRecord(labelConfig.style), style);
    return style;
};

export const edgeStyle = (persisted: HubbleStyle, customized: HubbleStyle, label: string): GraphStyle => {
    const oldStyle = asRecord(customized.style);
    const labelConfig = asRecord(customized.labelCfg);
    const width = edgeSizes.get(text(persisted.thickness, 'NORMAL')) ?? 1.6;
    const arrow = oldStyle.endArrow;
    const style: GraphStyle = {
        stroke: text(oldStyle.stroke, text(persisted.color, '#8aa0a3')),
        strokeOpacity: number(oldStyle.strokeOpacity, 0.6),
        lineWidth: number(oldStyle.lineWidth, width),
        endArrow: arrow === undefined ? persisted.with_arrow === true : arrow !== false && arrow !== null,
        labelText: label,
        labelFill: '#4a6064',
        labelFontFamily: FONT,
        labelFontSize: 11,
        labelAutoRotate: true,
        labelBackground: true,
        labelBackgroundFill: '#ffffff',
        labelPadding: [1, 7, 1, 7],
    };
    const dash = oldStyle.lineDash;
    if (Array.isArray(dash) && dash.every(item => typeof item === 'number' && Number.isFinite(item))) {
        style.lineDash = dash as number[];
    }
    else if (dash === false) {
        style.lineDash = [];
    }
    else if (persisted.line_type === 'DASHED' || persisted.line_type === 'DASH') {
        style.lineDash = [5, 5];
    }
    copyLabelStyle(asRecord(labelConfig.style), style);
    return style;
};

const nodeShapes = new Set(['circle', 'rect', 'diamond', 'triangle', 'star', 'ellipse', 'hexagon']);
export const nodeShape = (value: unknown): string => typeof value === 'string' && nodeShapes.has(value) ? value : 'circle';
