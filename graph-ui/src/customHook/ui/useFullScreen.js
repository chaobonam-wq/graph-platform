import {useCallback, useEffect, useState} from 'react';
import screenfull from 'screenfull';

/**
 * Phóng một khung ra toàn màn hình.
 *
 * @param frame ref của khung
 * @returns [đang toàn màn hình hay không, hàm bật tắt]
 */
const useFullScreen = frame => {
    const [full, setFull] = useState(false);
    useEffect(() => {
        const follow = () => setFull(Boolean(frame.current) && document.fullscreenElement === frame.current);
        document.addEventListener('fullscreenchange', follow);
        return () => document.removeEventListener('fullscreenchange', follow);
    }, [frame]);
    const toggle = useCallback(() => {
        if (!screenfull.isEnabled) return;
        // Trình duyệt có quyền từ chối, khi đó khung vẫn nằm nguyên trong trang.
        screenfull.toggle(frame.current).catch(() => {});
    }, [frame]);
    return [full, toggle];
};

export default useFullScreen;
