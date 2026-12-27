package vn.graphplatform.graphdata.api;

import java.util.stream.Stream;

/**
 * Một khúc của một kết quả tìm kiếm lớn. Mỗi khúc đọc riêng được, trên luồng nào cũng được, miễn là phiên đọc còn mở;
 * đọc lần lượt các khúc thì được đúng kết quả đó, đúng cả thứ tự.
 */
@FunctionalInterface
public interface ResultPart<T> {
    /** @param each được gọi mỗi lần đọc một dòng */
    Stream<T> open(Runnable each);
}
