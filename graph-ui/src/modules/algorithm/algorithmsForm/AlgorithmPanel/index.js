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

import {createContext, use, useCallback, useEffect, useRef, useState} from 'react';
import {Collapse} from 'antd';
import {AlgorithmPersistenceContext} from '../algorithmFormPersistence';

const ExpandedAlgorithmContext = createContext(null);

/**
 * Trong một nhóm, mỗi lúc chỉ mở một khung.
 *
 * @param first khung mở sẵn
 */
export const AlgorithmPanelGroup = ({children, className, first = null}) => {
    const [active, setActive] = useState(first);
    return <ExpandedAlgorithmContext value={{active, setActive}}>
        <div className={className}>{children}</div>
    </ExpandedAlgorithmContext>;
};

/** Mở khung của thuật toán này, chẳng hạn khi bấm chạy mà còn ô chưa nhập. */
export const useOpenPanel = () => {
    const algorithm = use(AlgorithmPersistenceContext);
    const {setActive} = use(ExpandedAlgorithmContext);
    return useCallback(() => setActive(algorithm), [algorithm, setActive]);
};

const AlgorithmPanel = ({title, children, forceRender = false}) => {
    const algorithm = use(AlgorithmPersistenceContext);
    const {active, setActive} = use(ExpandedAlgorithmContext);
    const panel = useRef(null);
    const openedFirst = useRef(active === algorithm);
    useEffect(() => {
        if (openedFirst.current) panel.current?.scrollIntoView?.({block: 'center'});
    }, []);
    return <div ref={panel}><Collapse ghost activeKey={active === algorithm ? [algorithm] : []}
        onChange={keys => setActive(keys.length > 0 ? algorithm : null)}
        items={[{key: algorithm, label: title, children, forceRender}]} /></div>;
};

export default AlgorithmPanel;
