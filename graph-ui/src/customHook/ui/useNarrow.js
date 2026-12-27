import {useSyncExternalStore} from 'react';

const NARROW = '(max-width: 900px)';

const query = () => window.matchMedia?.(NARROW);

const listen = onChange => {
    const media = query();
    media?.addEventListener?.('change', onChange);
    return () => media?.removeEventListener?.('change', onChange);
};

/** Màn hình hẹp như điện thoại hoặc cửa sổ kéo nhỏ: menu bên trái không còn chỗ để đứng yên. */
const useNarrow = () => useSyncExternalStore(listen, () => Boolean(query()?.matches));

export default useNarrow;
