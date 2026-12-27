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

export const GREMLIN_EXECUTES_MODE = {
    QUERY: 'query',
    TASK: 'task',
};

export const GRAPH_STATUS = {
    STANDBY: 'standby',
    LOADING: 'loading',
    SUCCESS: 'success',
    FAILED: 'failed',
    UPLOAD_FAILED: 'uploadFailed',
};


export const ANALYSIS_TYPE = {
    GREMLIN: 'Gremlin',
    ALGORITHM: 'Algorithms',
    CYPHER: 'Cypher',
    TEXT2GQL: 'Text2GQL',
    ASYNC_CYPHER: 'Async_Cypher',
    ASYNC_GREMLIN: 'Async_Gremlin',
};

export const EDGE_TYPE = [
    'line',
    'runningLine',
    'quadratic',
    'runningQuadratic',
    'loop',
    'runningLoop',
];

export const PANEL_TYPE = {
    CLOSED: 0,
    LAYOUT: 1,
    SETTING: 2,
    STATISTICS: 3,
};

export const EDGELABEL_TYPE = {
    PARENT: 'PARENT',
    SUB: 'SUB',
    NORMAL: 'NORMAL',
};

export const Async_Task_Type = {
    '': 'analysis.async_task.type.all',
    gremlin: 'analysis.async_task.type.gremlin',
    remove_schema: 'analysis.async_task.type.remove_schema',
    create_index: 'analysis.async_task.type.create_index',
    remove_index: 'analysis.async_task.type.remove_index',
    rebuild_index: 'analysis.async_task.type.rebuild_index',
    olap_property_key_create: 'analysis.async_task.type.olap_property_key_create',
    olap_property_key_clear: 'analysis.async_task.type.olap_property_key_clear',
    cypher: 'analysis.async_task.type.cypher',
    algorithm: 'analysis.async_task.type.algorithm',
    import: 'analysis.async_task.type.import',
    document: 'analysis.async_task.type.document',
    extract: 'analysis.async_task.type.extract',
    backup: 'analysis.async_task.type.backup',
    restore: 'analysis.async_task.type.restore',
    compact: 'analysis.async_task.type.compact',
};

export const Async_Taskt_Status = {
    UNKNOWN: 'UNKNOW',
    NEW: 'new',
    SCHEDULING: 'scheduling',
    SCHEDULED: 'scheduled',
    QUEUED: 'queued',
    RUNNING: 'running',
    RESTORING: 'restoring',
    SUCCESS: 'success',
    FAILED: 'failed',
    CANCELLED: 'cancelled',
    CANCELLING: 'cancelling',
    HANGING: 'hanging',
    PENDING: 'pending',
    DELETING: 'deleting',
};

export const Async_Taskt_Status_Name = {
    '': 'analysis.async_task.status.all',
    UNKNOWN: 'analysis.async_task.status.unknown',
    new: 'analysis.async_task.status.new',
    scheduling: 'analysis.async_task.status.scheduling',
    scheduled: 'analysis.async_task.status.scheduled',
    queued: 'analysis.async_task.status.queued',
    running: 'analysis.async_task.status.running',
    restoring: 'analysis.async_task.status.restoring',
    success: 'analysis.async_task.status.success',
    failed: 'analysis.async_task.status.failed',
    cancelled: 'analysis.async_task.status.cancelled',
    cancelling: 'analysis.async_task.status.cancelling',
    hanging: 'analysis.async_task.status.hanging',
    pending: 'analysis.async_task.status.pending',
    deleting: 'analysis.async_task.status.deleting',
};

export const Filter_Task_Status = {
    '': Async_Taskt_Status_Name[''],
    new: Async_Taskt_Status_Name.new,
    running: Async_Taskt_Status_Name.running,
    success: Async_Taskt_Status_Name.success,
    failed: Async_Taskt_Status_Name.failed,
    cancelled: Async_Taskt_Status_Name.cancelled,
};

export const Async_Task_Manipulations = {
    abort: 'analysis.async_task.action.abort',
    aborting: 'analysis.async_task.action.aborting',
    delete: 'analysis.async_task.action.delete',
    check_result: 'analysis.async_task.action.check_result',
    check_reason: 'analysis.async_task.action.check_reason',
};

const translateMap = (t, map) => Object.entries(map)
    .reduce((result, [key, value]) => ({
        ...result,
        [key]: t(value),
    }), {});

export const getTranslatedAsyncTaskConstants = t => ({
    taskTypeNames: translateMap(t, Async_Task_Type),
    taskStatusNames: translateMap(t, Async_Taskt_Status_Name),
    taskManipulations: translateMap(t, Async_Task_Manipulations),
});

export const Status_Color = {
    new: 'processing',
    scheduling: 'processing',
    scheduled: 'processing',
    queued: 'processing',
    running: 'processing',
    restoring: 'processing',
    deleting: 'processing',
    hanging: 'processing',
    success: 'success',
    cancelling: 'default',
    cancelled: 'default',
    async_task_success: 'success',
    failed: 'error',
    async_task_failed: 'error',
    UNKNOWN: 'warning',
};

export const GRAPH_ANALYSIS_MODULE = {
    GREMLIN: 'gremlin',
    ALGORITHMS: 'algorithms',
    ASYNCTASKS: 'asyncTasks',
};

export const FAVORITE_TYPE = {
    Gremlin: 'GREMLIN',
    Algorithms: 'ALGORITHM',
    Cypher: 'CYPHER',
};

export const EXECUTION_LOGS_TYPE = {
    Gremlin: '6',
    Algorithms: '1',
    Cypher: '7',
    Async_Cypher: '4',
    Async_Gremlin: '5',
};

export const SUPPORTED_LAYOUT_TYPE = {
    FORCE: 'force',
    CIRCULAR: 'circular',
    CONCENTRIC: 'concentric',
    DAGRE: 'dagre',
    CUSTOMGRID: 'customGrid',
    RADIAL: 'radial',
};

export const GRAPH_RENDER_MODE = {
    CANVAS2D: '2D',
    CANVAS3D: '3D',
};
