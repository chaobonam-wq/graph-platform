-- task: đã bắt đầu chạy bao nhiêu lần mà chưa lần nào kết thúc, để việc làm sập máy chủ không được chạy lại mãi
alter table task add column attempts int default 0 not null;
