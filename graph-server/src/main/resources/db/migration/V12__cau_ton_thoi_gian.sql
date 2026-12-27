-- Thống kê câu tốn thời gian: mỗi lần chạy ghi thêm đã đọc bao nhiêu đỉnh và cạnh, và dạng chung của câu.
-- Dạng chung là câu đã bỏ đi các giá trị cụ thể, nhờ vậy "tìm người có mã 1" và "tìm người có mã 2" được đếm chung một dòng.
alter table query_history add column reads bigint default 0 not null;
alter table query_history add column shape varchar(1000) default '' not null;
create index query_history_time on query_history (created_at);
