/** Làm lần lượt những việc của phương án: khai báo cấu trúc, lưu nguồn, lưu việc nhập, rồi chạy. */

import * as api from '../../../api';

const done = async asked => {
    const answer = await asked;
    if (answer?.status !== 200) throw new Error(answer?.message);
    return answer.data;
};

const two = number => String(number).padStart(2, '0');

/** Tên nguồn và tên việc không được trùng, nên kèm lúc nhập; nhìn lại cũng biết ngay là lần nào. */
export const named = (name, at) => `${name} – ${two(at.getDate())}/${two(at.getMonth() + 1)} ${two(at.getHours())}:${two(at.getMinutes())}:${two(at.getSeconds())}`;

/**
 * @param work kết quả của write trong plan.js
 * @param onStep được gọi với tên của bước sắp làm
 * @return id của việc nhập vừa chạy
 */
const create = async ({space, graph, file, work, onStep}) => {
    onStep('structure');
    for (const form of work.properties) await done(api.manage.addMetaProperty(space, graph, form));
    for (const form of work.vertices) await done(api.manage.addMetaVertex(space, graph, form));
    for (const {name, form} of work.changes) await done(api.manage.updateMetaVertex(space, graph, name, form));
    for (const form of work.edges) await done(api.manage.addMetaEdge(space, graph, form));
    onStep('import');
    const name = named(file.name, new Date());
    // Một file chỉ thuộc về một nguồn, nên lần bấm sau phải dùng lại nguồn đã lưu ở lần trước.
    file.source ??= (await done(api.ingest.saveDatasource(space, undefined, {name, type: 'FILE', config: file.config, password: null}))).id;
    const job = await done(api.ingest.saveImport(space, graph, undefined, {
        name, datasource_id: file.source, mapping: work.mapping, only_new: false, schedule: 'MANUAL', cron: null, enabled: false,
    }));
    onStep('run');
    await done(api.ingest.runImport(space, graph, job.id, false));
    return job.id;
};

export default create;
