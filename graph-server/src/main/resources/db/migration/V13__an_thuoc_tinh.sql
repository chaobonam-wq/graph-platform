-- auth: một dòng quyền có thể cho xem đỉnh và cạnh nhưng giấu vài thuộc tính, ví dụ lương hoặc số điện thoại
alter table role_grant add column hidden_properties text;
