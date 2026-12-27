package vn.graphplatform.shared.paging;

/** Trang muốn xem. Cỡ trang -1 là lấy hết. Tham số để trống thì lấy trang đầu, mỗi trang 10 dòng. */
public record Paging(Integer page, Integer size) {
    public Paging {
        page = page == null || page < 1 ? 1 : page;
        size = size == null || size == 0 ? 10 : size;
    }

    public boolean all() {
        return size < 0;
    }

    public long offset() {
        return all() ? 0 : (page - 1L) * size;
    }
}
