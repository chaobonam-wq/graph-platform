import {useEffect, useRef} from 'react';
import {isEditableShortcutTarget} from '../../components/ShortcutHelp';

/** Bấm một phím ở bất cứ đâu, trừ lúc đang gõ chữ, thì con trỏ nhảy vào ô được gắn ref này. */
const useHotkey = key => {
    const target = useRef(null);
    useEffect(() => {
        const listen = event => {
            if (event.key !== key || event.ctrlKey || event.metaKey || event.altKey || event.isComposing || isEditableShortcutTarget(event.target)) return;
            event.preventDefault();
            target.current?.focus();
        };
        document.addEventListener('keydown', listen);
        return () => document.removeEventListener('keydown', listen);
    }, [key]);
    return target;
};

export default useHotkey;
