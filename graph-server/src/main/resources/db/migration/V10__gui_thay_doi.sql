-- graph: có gửi mỗi lần đổi đỉnh, cạnh cho hệ thống khác không. OFF, IDS (chỉ báo cái gì đổi) hoặc FULL (kèm thuộc tính).
alter table graph add column changes varchar(10) default 'OFF' not null;
