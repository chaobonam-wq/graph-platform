import {useEffect} from 'react';

const EVERY = 1_500;

/** Tự hỏi lại đều đặn trong lúc còn việc đang chạy. */
const useRepeat = (active, reload) => {
    useEffect(() => {
        if (!active) return undefined;
        const timer = window.setInterval(reload, EVERY);
        return () => window.clearInterval(timer);
    }, [active, reload]);
};

export default useRepeat;
