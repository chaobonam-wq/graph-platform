/*
 *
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

import {useContext, useEffect, useMemo, useState} from 'react';
import {useTranslation} from 'react-i18next';
import {readable} from '../../../utils/graph/vertexText';
import {GraphContext} from '../Context';
import c from './index.module.scss';

/** Tên loại cạnh đã viết sẵn trên từng cạnh, nên nhiều hơn thế này thì gấp lại cho khỏi che hình. */
const MANY = 4;

const groupsOf = elements => {
    const groups = new Map();
    for (const element of elements ?? []) {
        const label = element.data.legend;
        if (label === undefined) continue;
        if (!groups.has(label)) groups.set(label, []);
        groups.get(label).push(element);
    }
    return [...groups].map(([label, members]) => ({label, members}));
};

/** Chú giải trên góc hình: mỗi loại một nút, rê vào thì làm nổi loại đó, bấm thì giấu hoặc hiện lại. */
const Legend = () => {
    const {t} = useTranslation();
    const {controller, snapshot, run, showLegend = true} = useContext(GraphContext);
    const [open, setOpen] = useState(false);
    const nodes = useMemo(() => groupsOf(snapshot?.data.nodes), [snapshot?.data.nodes]);
    const edges = useMemo(() => groupsOf(snapshot?.data.edges), [snapshot?.data.edges]);
    useEffect(() => {
        if (!controller || !showLegend) return undefined;
        return () => { run(() => controller.highlight([])); };
    }, [controller, run, showLegend]);
    if (!showLegend || !(nodes.length + edges.length)) return null;
    const ready = Boolean(controller && snapshot?.status === 'ready');
    const highlight = ids => { if (ready) run(() => controller.highlight(ids)); };
    const entry = (edge, {label, members}) => {
        const ids = members.map(element => element.id);
        const hidden = members.every(element => element.style?.visibility === 'hidden');
        // The outline of a vertex may mark it as a start or an end; its fill always belongs to the type.
        const {fill, stroke} = members[0].style || {};
        const color = (edge ? stroke || fill : fill || stroke) || '#64797d';
        return (
            <button key={label} type="button" disabled={!ready} aria-pressed={!hidden}
                title={t(hidden ? 'analysis.canvas.legend.show' : 'analysis.canvas.legend.hide')}
                onPointerEnter={() => highlight(ids)} onPointerLeave={() => highlight([])}
                onFocus={() => highlight(ids)} onBlur={() => highlight([])}
                onClick={() => run(() => controller.hide(ids, !hidden))}>
                <span aria-hidden="true" className={edge ? c.line : c.dot} style={{background: color}} />
                {readable(label)}
            </button>
        );
    };
    const folds = edges.length > MANY;
    return (
        <div role="group" aria-label={t('analysis.canvas.legend.title')} className={c.legend}>
            {nodes.map(group => entry(false, group))}
            {folds && (
                <button type="button" className={c.fold} aria-expanded={open} onClick={() => setOpen(!open)}>
                    {t(open ? 'analysis.canvas.legend.fold' : 'analysis.canvas.legend.edges', {count: edges.length})}
                </button>
            )}
            {(!folds || open) && edges.map(group => entry(true, group))}
        </div>
    );
};

export default Legend;
