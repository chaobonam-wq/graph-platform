-- Kho bán hàng mẫu cho PostgreSQL, cùng dữ liệu với kho-ban-hang.xlsx. Dữ liệu bịa.
-- Hai dòng "references" là khóa ngoại: nhờ chúng mà máy biết đơn hàng nối tới khách hàng và sản phẩm.

create table khach_hang (
    ma_khach_hang varchar(10) primary key,
    ten           varchar(50) not null,
    tinh          varchar(50),
    tuoi          integer
);

create table san_pham (
    ma_san_pham varchar(10) primary key,
    ten         varchar(50) not null,
    nhom        varchar(50),
    gia         bigint
);

create table don_hang (
    ma_don_hang   varchar(10) primary key,
    ma_khach_hang varchar(10) not null references khach_hang,
    ma_san_pham   varchar(10) not null references san_pham,
    so_luong      integer,
    ngay          date
);

insert into khach_hang values
    ('KH01', 'An', 'Huế', 25),
    ('KH02', 'Bình', 'Hà Nội', 30),
    ('KH03', 'Chi', 'Đà Nẵng', 28),
    ('KH04', 'Dũng', 'Huế', 41),
    ('KH05', 'Giang', 'Hà Nội', 35),
    ('KH06', 'Hà', 'Cần Thơ', 22),
    ('KH07', 'Khánh', 'Đà Nẵng', 47),
    ('KH08', 'Lan', 'Hà Nội', 33),
    ('KH09', 'Minh', 'Huế', 19),
    ('KH10', 'Nga', 'Cần Thơ', 52);

insert into san_pham values
    ('SP01', 'Bút', 'Văn phòng phẩm', 5000),
    ('SP02', 'Vở', 'Văn phòng phẩm', 12000),
    ('SP03', 'Thước', 'Văn phòng phẩm', 8000),
    ('SP04', 'Sách toán', 'Sách', 60000),
    ('SP05', 'Sách văn', 'Sách', 55000),
    ('SP06', 'Balo', 'Đồ dùng', 320000),
    ('SP07', 'Máy tính bỏ túi', 'Đồ dùng', 450000),
    ('SP08', 'Bình nước', 'Đồ dùng', 90000);

insert into don_hang values
    ('DH01', 'KH01', 'SP01', 3, '2026-12-01'),
    ('DH02', 'KH01', 'SP02', 1, '2026-12-02'),
    ('DH03', 'KH02', 'SP01', 2, '2026-12-02'),
    ('DH04', 'KH02', 'SP04', 1, '2026-12-03'),
    ('DH05', 'KH03', 'SP02', 5, '2026-12-03'),
    ('DH06', 'KH03', 'SP06', 1, '2026-12-04'),
    ('DH07', 'KH04', 'SP01', 10, '2026-12-05'),
    ('DH08', 'KH04', 'SP02', 10, '2026-12-05'),
    ('DH09', 'KH04', 'SP03', 4, '2026-12-05'),
    ('DH10', 'KH05', 'SP07', 1, '2026-12-06'),
    ('DH11', 'KH05', 'SP04', 2, '2026-12-07'),
    ('DH12', 'KH06', 'SP05', 1, '2026-12-07'),
    ('DH13', 'KH06', 'SP02', 3, '2026-12-08'),
    ('DH14', 'KH07', 'SP06', 2, '2026-12-09'),
    ('DH15', 'KH07', 'SP08', 2, '2026-12-09'),
    ('DH16', 'KH08', 'SP04', 1, '2026-12-10'),
    ('DH17', 'KH08', 'SP05', 1, '2026-12-10'),
    ('DH18', 'KH08', 'SP01', 6, '2026-12-11'),
    ('DH19', 'KH09', 'SP02', 4, '2026-12-12'),
    ('DH20', 'KH09', 'SP07', 1, '2026-12-12'),
    ('DH21', 'KH10', 'SP08', 1, '2026-12-14'),
    ('DH22', 'KH05', 'SP06', 1, '2026-12-15'),
    ('DH23', 'KH03', 'SP04', 1, '2026-12-16'),
    ('DH24', 'KH07', 'SP07', 1, '2026-12-18');
