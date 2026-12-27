/** Phải có quá nửa số máy đang chạy thì cụm mới đọc ghi được. spare là còn mất thêm được mấy máy. */
export const safety = servers => {
    const alive = servers.filter(server => server.alive).length;
    const needed = Math.floor(servers.length / 2) + 1;
    return {alive, spare: Math.max(0, alive - needed)};
};
