/** Cấu trúc AI vừa gợi ý, vẽ và viết ra để người không đọc được câu lệnh cũng duyệt được. */

import {useMemo} from 'react';
import GraphPicture from '../../../../components/GraphPicture';
import {readable} from '../../../../utils/graph/vertexText';
import c from '../../index.module.scss';

const list = names => names.map(readable).join(', ');

/** Mỗi loại đỉnh là một chấm. Loại đã có sẵn mà cạnh mới nối tới cũng được vẽ, để thấy cạnh nối vào đâu. */
const draw = ({vertices, edges}) => {
    const names = [...new Set([...vertices.map(({name}) => name), ...edges.flatMap(({from, to}) => [from, to])])];
    return {
        vertices: names.map(name => ({id: readable(name), label: name, properties: {}})),
        edges: edges.map(({name, from, to}) => ({
            id: `${from}>${name}>${to}`, label: name, source: readable(from), target: readable(to), properties: {},
        })),
    };
};

const Suggestion = ({value}) => {
    const graph = useMemo(() => draw(value), [value]);
    return (
        <>
            <GraphPicture id='suggestion' graph={graph} />
            <ul className={c.kinds}>
                {value.vertices.map(({name, properties}) => (
                    <li key={name}><strong>{readable(name)}</strong>{properties.length > 0 && `: ${list(properties)}`}</li>
                ))}
                {value.edges.map(({name, from, to, properties}) => (
                    <li key={`${from}>${name}>${to}`}>
                        {readable(from)} → <strong>{readable(name)}</strong> → {readable(to)}{properties.length > 0 && `: ${list(properties)}`}
                    </li>
                ))}
            </ul>
        </>
    );
};

export default Suggestion;
