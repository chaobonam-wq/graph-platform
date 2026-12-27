/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

jest.mock('i18next', () => ({t: key => key, language: 'vi-VN'}));

import {
    detailsHtml,
    escapeTooltipHtml,
    observeCanvasSize,
} from './utils';

test('escapes graph-controlled tooltip content', () => {
    expect(escapeTooltipHtml('<img src=x onerror="alert(1)"> & \'x\''))
        .toBe('&lt;img src=x onerror=&quot;alert(1)&quot;&gt; &amp; &#39;x&#39;');
    expect(detailsHtml({'<key>': '<script>x</script>'}))
        .toBe('<div><span>&lt;key&gt;:</span> &lt;script&gt;x&lt;/script&gt;</div>');
});

test('tooltip lists a few readable facts and does not repeat the title', () => {
    expect(detailsHtml({họ_tên: 'An', năm_sinh: 1990, trống: ''}, 'An')).toBe('<div><span>năm sinh:</span> 1990</div>');
    const many = Object.fromEntries(Array.from({length: 20}, (_, i) => [`k${i}`, i + 1]));
    expect(detailsHtml(many).match(/<div>/g)).toHaveLength(8);
    expect(detailsHtml(undefined)).toBe('');
});

test('resizes the graph with its container and disconnects on cleanup', () => {
    let callback;
    const observer = {observe: jest.fn(), disconnect: jest.fn()};
    const ResizeObserverClass = jest.fn(fn => {
        callback = fn;
        return observer;
    });
    const graph = {
        width: jest.fn().mockReturnThis(),
        height: jest.fn().mockReturnThis(),
    };
    const element = {};

    const onSize = jest.fn();
    const cleanup = observeCanvasSize(element, graph, ResizeObserverClass, onSize);
    callback([{contentRect: {width: 960, height: 540}}]);

    expect(observer.observe).toHaveBeenCalledWith(element);
    expect(graph.width).toHaveBeenCalledWith(960);
    expect(graph.height).toHaveBeenCalledWith(540);
    expect(onSize).toHaveBeenCalledWith(540);
    cleanup();
    expect(observer.disconnect).toHaveBeenCalled();
});

test('ignores resize callbacks after graph teardown', () => {
    let callback;
    const observer = {observe: jest.fn(), disconnect: jest.fn()};
    const ResizeObserverClass = jest.fn(fn => {
        callback = fn;
        return observer;
    });
    const graph = {
        destroyed: true,
        width: jest.fn(),
        height: jest.fn(),
    };

    observeCanvasSize({}, graph, ResizeObserverClass);
    callback([{contentRect: {width: 960, height: 540}}]);

    expect(graph.width).not.toHaveBeenCalled();
    expect(graph.height).not.toHaveBeenCalled();
});
