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

import {StreamLanguage} from '@codemirror/language';

const CLAUSES = ['MATCH', 'OPTIONAL MATCH', 'WHERE', 'WITH', 'RETURN', 'UNWIND', 'UNION', 'UNION ALL', 'ORDER BY',
    'SKIP', 'LIMIT', 'CREATE', 'MERGE', 'ON CREATE SET', 'ON MATCH SET', 'SET', 'REMOVE', 'DELETE', 'DETACH DELETE', 'FOREACH', 'CALL', 'YIELD'];
const WORDS = ['AND', 'OR', 'XOR', 'NOT', 'IN', 'AS', 'IS NULL', 'IS NOT NULL', 'STARTS WITH', 'ENDS WITH', 'CONTAINS',
    'DISTINCT', 'ASC', 'DESC', 'CASE', 'WHEN', 'THEN', 'ELSE', 'END', 'EXISTS', 'true', 'false', 'null'];
const FUNCTIONS = ['count', 'sum', 'avg', 'min', 'max', 'collect', 'id', 'labels', 'type', 'startNode', 'endNode',
    'properties', 'keys', 'nodes', 'relationships', 'length', 'size', 'isEmpty', 'head', 'last', 'tail', 'reverse', 'range',
    'reduce', 'all', 'any', 'none', 'single', 'toString', 'toInteger', 'toFloat', 'toBoolean', 'toUpper', 'toLower',
    'trim', 'substring', 'left', 'right', 'replace', 'split', 'abs', 'sign', 'round', 'ceil', 'floor', 'sqrt', 'exp', 'log',
    'rand', 'randomUUID', 'date', 'datetime', 'timestamp', 'coalesce', 'search', 'shortestPath', 'allShortestPaths',
    'db.labels', 'db.relationshipTypes', 'db.propertyKeys'];

const hint = [
    ...CLAUSES.map(label => ({label, type: 'keyword', boost: 1})),
    ...WORDS.map(label => ({label, type: 'keyword'})),
    ...FUNCTIONS.map(label => ({label, type: 'function', apply: `${label}()`})),
];
const keywords = new Set([...CLAUSES, ...WORDS].flatMap(label => label.toUpperCase().split(' ')));

// Names can contain any letter, for example Vietnamese ones, which the stock Cypher mode splits into pieces.
const parser = {
    name: 'cypher',
    startState: () => ({comment: false, after: ''}),
    token(stream, state) {
        if (state.comment || stream.match('/*')) {
            state.comment = !stream.match(/^.*?\*\//);
            if (state.comment) {
                stream.skipToEnd();
            }
            return 'comment';
        }
        if (stream.eatSpace()) {
            return null;
        }
        if (stream.match('//')) {
            stream.skipToEnd();
            return 'comment';
        }
        if (stream.match(/^'(?:[^'\\]|\\.)*'?/) || stream.match(/^"(?:[^"\\]|\\.)*"?/)) {
            return 'string';
        }
        const before = state.after;
        const word = stream.match(/^[\p{L}_][\p{L}\p{M}\p{N}_]*/u) || stream.match(/^`[^`]*`?/);
        if (word) {
            state.after = '';
            // After a dot or a colon a word is a name, even when it looks like a keyword.
            if (before === '.' || before === ':') {
                return 'propertyName';
            }
            return keywords.has(word[0].toUpperCase()) ? 'keyword' : null;
        }
        state.after = stream.next();
        return null;
    },
    languageData: {commentTokens: {line: '//', block: {open: '/*', close: '*/'}}},
};

const language = StreamLanguage.define(parser);

export {hint, language, parser};
