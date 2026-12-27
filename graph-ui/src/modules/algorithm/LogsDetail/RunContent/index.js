/** Một lần chạy thuật toán, viết bằng chữ: tên thuật toán và những ô đã nhập. */

import {useTranslation} from 'react-i18next';
import {Typography} from 'antd';
import {describe, readRun} from '../../algorithmsForm/runText';

const RunContent = ({content}) => {
    const {t} = useTranslation();
    const run = readRun(content);
    // Lần chạy gửi từ chương trình khác có thể dùng thuật toán mà giao diện không biết.
    if (!run) return <Typography.Text style={{overflowWrap: 'anywhere'}}>{content}</Typography.Text>;
    return (
        <>
            <strong>{t(`analysis.algorithm.${run.engine}.name.${run.algorithm.name}`)}</strong>
            {describe(run.algorithm, run.params, t).map(({label, text}) => (
                <div key={label}><Typography.Text type='secondary'>{label}: </Typography.Text>{text}</div>
            ))}
        </>
    );
};

export default RunContent;
