import {useCallback, useRef, useState} from 'react';
import {useTranslation} from 'react-i18next';
import * as api from '../../../api';

/**
 * Các bảng đã tải lên. Mỗi file là một bảng, file Excel thì mỗi trang tính là một bảng. Tải lần lượt từng file, vì trình duyệt chỉ mở được
 * vài đường truyền một lúc. Thả lại file cùng tên thì bảng mới thay bảng cũ.
 *
 * @param changed gọi mỗi khi danh sách bảng đổi, vì phương án đang xem không còn đúng nữa
 */
const useFiles = (space, changed) => {
    const {t} = useTranslation();
    const [tables, setTables] = useState([]);
    const [uploading, setUploading] = useState(null);
    const [failed, setFailed] = useState([]);
    const queue = useRef(Promise.resolve());
    const waiting = useRef(0);
    const tell = useRef(changed);
    tell.current = changed;

    const send = useCallback(async file => {
        setUploading({percent: 0});
        try {
            const answer = await api.ingest.uploadTables(space, file, percent => setUploading({percent}));
            if (answer?.status !== 200) throw new Error(answer?.message);
            // Tên trang tính thì để nguyên, tên file thì bỏ phần đuôi.
            const fresh = answer.data.map(table => ({...table, from: file.name, title: table.file_name === file.name ? file.name.replace(/\.[^.]*$/, '') : table.file_name}));
            setTables(old => [...old.filter(one => !fresh.some(({title}) => title === one.title)), ...fresh]);
            setFailed(old => old.filter(one => one.file !== file.name));
            tell.current();
        }
        catch (error) {
            const reason = error?.response?.data?.message || error?.message || t('ingest.quick.failed');
            setFailed(old => [...old.filter(one => one.file !== file.name), {file: file.name, reason}]);
        }
        finally {
            waiting.current--;
            if (waiting.current === 0) setUploading(null);
        }
    }, [space, t]);

    const add = useCallback(file => {
        waiting.current++;
        queue.current = queue.current.then(() => send(file));
    }, [send]);
    const remove = useCallback(table => {
        setTables(old => old.filter(one => one !== table));
        tell.current();
    }, []);
    return {tables, uploading, failed, add, remove};
};

export default useFiles;
