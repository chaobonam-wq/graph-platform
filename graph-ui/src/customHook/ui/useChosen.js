import {useState} from 'react';
import {Modal} from 'antd';
import {useTranslation} from 'react-i18next';
import {reasonOf} from '../../utils/form/publicError';

/** Danh sách dài thì cuộn bên trong, để nút đóng luôn nhìn thấy. */
const LIST = {maxHeight: '40vh', margin: 0, paddingInlineStart: 18, overflow: 'auto'};

/** Lý do bị từ chối, hoặc null nếu làm được. */
const refusal = async (asked, fallback) => {
    try {
        const answer = await asked;
        return answer?.status === 200 ? null : reasonOf(answer, fallback);
    }
    catch (error) {
        return reasonOf(error, fallback);
    }
};

/**
 * Chọn nhiều dòng của một bảng rồi làm cùng một việc cho từng dòng. Chọn ở trang này rồi sang trang khác thì vẫn giữ.
 *
 * @param able dòng này có được chọn không
 * @param after gọi khi đã làm xong một lượt
 */
const useChosen = (able, after) => {
    const {t} = useTranslation();
    const [rows, setRows] = useState([]);
    const [busy, setBusy] = useState(false);

    /** Làm lần lượt từng dòng, dòng tạo trước làm trước. Dòng bị từ chối không làm dừng các dòng sau, và vẫn được chọn để người dùng thấy còn sót gì. */
    const each = async act => {
        setBusy(true);
        const refused = [];
        for (const row of [...rows].sort((one, other) => one.id - other.id)) {
            const reason = await refusal(act(row), t('request.failed'));
            if (reason !== null) refused.push({row, reason});
        }
        setBusy(false);
        setRows(refused.map(({row}) => row));
        after();
        if (refused.length > 0) {
            Modal.warning({
                title: t('common.chosen.refused', {count: refused.length, total: rows.length}),
                width: 560,
                content: <ul style={LIST}>{refused.map(({row, reason}) => <li key={row.id}>{!reason.includes(row.name) && <b>{row.name}: </b>}{reason}</li>)}</ul>,
            });
        }
    };

    return {
        rows,
        busy,
        each,
        clear: () => setRows([]),
        /** Phần rowSelection của Table. */
        table: {
            selectedRowKeys: rows.map(row => row.id),
            preserveSelectedRowKeys: true,
            onChange: (_, next) => setRows(next.filter(Boolean)),
            getCheckboxProps: row => ({disabled: !able(row), 'aria-label': row.name}),
        },
    };
};

export default useChosen;
