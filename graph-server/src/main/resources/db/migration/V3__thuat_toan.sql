-- query: lịch sử và câu lưu sẵn giờ gồm cả thuật toán
alter table query_history alter column language set data type varchar(16);
alter table saved_query alter column language set data type varchar(16);
