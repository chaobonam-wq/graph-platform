-- Bỏ phần nói chuyện theo giao thức của HugeGraph: những khai báo quyền theo kiểu của nó, và các cột chỉ phục vụ nó.
-- Vai trò đã được dựng từ các khai báo đó thì giữ lại như vai trò thường, để không ai tự nhiên mất quyền đang có.
drop table compat_person;
drop table compat_project;
drop table compat_default_role;
drop table compat_belong;
drop table compat_access;
drop table compat_target;
drop table compat_group;

alter table role drop column managed;

delete from api_token where login;
alter table api_token drop column login;
