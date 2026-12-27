import {useCallback, useEffect, useRef, useState} from 'react';

/**
 * Lấy dữ liệu khi mở màn hình và mỗi khi hàm lấy dữ liệu đổi. Hỏng thì `failed` bật lên, kèm lý do nếu máy chủ có nói, và
 * `denied` nếu hỏng vì thiếu quyền; màn hình đưa cả kết quả cho components/LoadFailed là đủ.
 *
 * @param load trả về Promise của câu trả lời, hoặc null nếu chưa đủ thông tin để hỏi
 */
const useLoad = load => {
    const [state, setState] = useState({data: null, loading: true, failed: false, denied: false, reason: ''});
    const latest = useRef(null);

    const reload = useCallback(async () => {
        const turn = {};
        latest.current = turn;
        const finish = next => {
            // Câu hỏi cũ trả lời sau câu hỏi mới thì bỏ qua.
            if (latest.current === turn) setState(old => ({...old, loading: false, ...next}));
        };
        const asked = load();
        if (!asked) {
            finish({data: null, failed: false});
            return;
        }
        setState(old => ({...old, loading: true}));
        try {
            const answer = await asked;
            finish(answer?.status === 200 ? {data: answer.data, failed: false} : {failed: true, denied: answer?.status === 403, reason: answer?.message});
        }
        catch (error) {
            finish({failed: true, denied: error?.response?.status === 403, reason: error?.response?.data?.message});
        }
    }, [load]);

    useEffect(() => {
        reload();
        return () => {
            latest.current = null;
        };
    }, [reload]);

    return {...state, reload};
};

export default useLoad;
