import {useState} from 'react';
import {useNavigate} from 'react-router-dom';
import useTarget from '../../../customHook/graph/useTarget';
import ProposalForm from './editor/ProposalForm';
import SchemaForm from './editor/SchemaForm';

/**
 * Hai hộp thoại cùng làm việc trên một văn bản: nhờ AI đọc, và nhờ AI gợi ý cấu trúc rồi đọc tiếp chính văn bản đó.
 *
 * @param status AI đang dùng được những gì
 * @param first văn bản cần đọc ngay khi mở trang
 * @returns {{read: Function, design: Function, dialogs: JSX.Element}} read và design nhận văn bản chọn sẵn, đúng tên các ô của TextFields
 */
const useReading = (status, first) => {
    const {space, graph, query} = useTarget();
    const navigate = useNavigate();
    const [reading, read] = useState(first);
    const [designing, design] = useState();
    const dialogs = (
        <>
            {reading && (
                <ProposalForm
                    space={space}
                    graph={graph}
                    start={reading}
                    onClose={created => {
                        read(undefined);
                        if (created) navigate(`/proposals/${created.id}${query}`);
                    }}
                />
            )}
            {designing && (
                <SchemaForm
                    space={space}
                    graph={graph}
                    start={designing}
                    onClose={text => {
                        design(undefined);
                        if (text && status?.extract.available) read(text);
                    }}
                />
            )}
        </>
    );
    return {read, design, dialogs};
};

export default useReading;
