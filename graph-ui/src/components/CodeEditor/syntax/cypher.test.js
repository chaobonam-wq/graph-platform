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

import {hint, parser} from './cypher';

// The smallest part of the CodeMirror stream that the parser needs.
const tokens = lines => {
    const state = parser.startState();
    return lines.flatMap(line => {
        let at = 0;
        const stream = {
            next: () => line[at++],
            eatSpace: () => {
                const start = at;
                while (/\s/.test(line[at] ?? '')) at++;
                return at > start;
            },
            skipToEnd: () => {
                at = line.length;
            },
            match: pattern => {
                const rest = line.slice(at);
                const found = typeof pattern === 'string' ? rest.startsWith(pattern) && [pattern] : rest.match(pattern);
                at += found ? found[0].length : 0;
                return found;
            },
        };
        const found = [];
        while (at < line.length) {
            const start = at;
            const style = parser.token(stream, state);
            if (style) found.push([line.slice(start, at), style]);
        }
        return found;
    });
};

test('colours keywords, names, strings and comments', () => {
    expect(tokens(['match (n:người {tên: \'An \\\' match\'}) // RETURN', 'RETURN n.limit AS `where`'])).toEqual([
        ['match', 'keyword'], ['người', 'propertyName'], ['\'An \\\' match\'', 'string'], ['// RETURN', 'comment'],
        ['RETURN', 'keyword'], ['limit', 'propertyName'], ['AS', 'keyword'],
    ]);
});

test('keeps words with accents whole and follows a comment over several lines', () => {
    expect(tokens(['WITH tuổi_in, hoàn', '/* RETURN', 'SET */ LIMIT 1'])).toEqual([
        ['WITH', 'keyword'], ['/* RETURN', 'comment'], ['SET */', 'comment'], ['LIMIT', 'keyword'],
    ]);
});

test('completes functions with their parentheses', () => {
    expect(hint.find(item => item.label === 'collect').apply).toBe('collect()');
    expect(hint.find(item => item.label === 'MATCH').apply).toBeUndefined();
});
