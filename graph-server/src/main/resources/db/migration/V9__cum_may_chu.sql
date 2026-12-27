-- cluster: máy chủ nào đang được ghi vào các bảng này. Luôn có đúng một dòng; chạy một máy thì không ai đọc.
create table cluster_leader (
    server varchar(300) not null,
    turn   bigint      not null
);
insert into cluster_leader (server, turn) values ('', 0);
