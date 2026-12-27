package vn.graphplatform.query.cypher.run;

import vn.graphplatform.query.cypher.match.MatchPlace;
import vn.graphplatform.query.cypher.value.Row;

/**
 * Một nhánh còn phải làm tiếp của {@link ParallelSegment}.
 *
 * @param clause đang ở mệnh đề thứ mấy của đoạn
 * @param place đang ở chỗ nào của lệnh MATCH đó
 */
record Branch(int clause, MatchPlace place) {
    /** Bắt đầu mệnh đề này với dòng này. */
    static Branch startOf(int clause, Row row) {
        return new Branch(clause, MatchPlace.start(row));
    }

    Row row() {
        return place.row();
    }
}
