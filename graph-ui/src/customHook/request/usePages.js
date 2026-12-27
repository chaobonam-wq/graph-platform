import {useCallback, useState} from 'react';

const SIZES = [10, 50, 100];

/** Trang đang xem và số dòng mỗi trang của một bảng mà máy chủ cắt trang. */
const usePages = () => {
    const [{page, size}, setAt] = useState({page: 1, size: SIZES[0]});
    return {
        page,
        size,
        first: useCallback(() => setAt(old => ({...old, page: 1})), []),
        /** Phần pagination của Table. Ít dòng quá thì không cần thanh chia trang. */
        of: total => total > SIZES[0] && {
            current: page,
            pageSize: size,
            total,
            showSizeChanger: true,
            pageSizeOptions: SIZES,
            onChange: (next, rows) => setAt({page: rows === size ? next : 1, size: rows}),
        },
    };
};

export default usePages;
