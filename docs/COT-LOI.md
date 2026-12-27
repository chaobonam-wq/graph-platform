# Cốt lõi của nền tảng đồ thị

Ngày 23/12/2026. Tài liệu này mô tả phần lõi: dữ liệu nằm trên đĩa ra sao, đọc và ghi thế nào, các phần khác dựa vào lõi thế nào. Các miền, tính năng và cách dùng Spring nằm ở [THIET-KE.md](THIET-KE.md), thứ tự làm theo pha nằm ở [KE-HOACH.md](KE-HOACH.md).

Xem [bản đồ mã nguồn](README.md) để lần theo một lần đọc hoặc ghi từ giao diện xuống RocksDB.

## 1. Cốt lõi là gì

Cơ sở dữ liệu đồ thị phải trả lời thật nhanh một câu hỏi: **đỉnh này nối với những đỉnh nào?** Tìm bạn của bạn, tìm đường ngắn nhất, tính PageRank hay vẽ đồ thị lên màn hình đều là câu hỏi đó lặp lại nhiều lần.

Cốt lõi là phần trả lời câu hỏi ấy. Nó xếp dữ liệu sao cho mọi cạnh của một đỉnh nằm liền nhau. Muốn biết An nối với ai thì nhảy tới đúng chỗ của An rồi đọc một mạch, không phải dò cả bảng.

Lõi gồm năm phần, xếp thành tầng:

```
         algorithm
             │
           query
             │
          element
        ┌────┴────┐
     schema     store
        │         │
 H2/PostgreSQL  RocksDB
```

| Tầng | Việc | Trạng thái |
|---|---|---|
| `algorithm` | Đường ngắn nhất, PageRank, tìm cộng đồng… | Đã viết và kiểm thử |
| `query` | Hiểu và chạy câu Gremlin, Cypher | Đã viết và kiểm thử |
| `graphdata` | Đổi đỉnh và cạnh thành byte rồi đổi ngược lại, giữ chỉ mục luôn khớp dữ liệu | Đã viết và kiểm thử |
| `schema` | Quy định có những loại đỉnh, loại cạnh, thuộc tính và chỉ mục nào | Đã viết và kiểm thử |
| `store` | Đọc và ghi an toàn xuống đĩa | Đã viết và kiểm thử |

Đăng nhập, quản lý người dùng, nhập dữ liệu, giám sát và giao diện là phần vỏ. Chúng cần có, nhưng đổi thế nào cũng không đụng tới lõi.

## 2. Dữ liệu gồm những gì

Tài liệu dùng chung một ví dụ:

```
                quen, từ 2020
  An, 30 tuổi ─────────────────▶ Bình, 27 tuổi
       │
       │ làm ở, từ 2023
       ▼
    Sao Mai (công ty)
```

| Khái niệm | Trong ví dụ | Tên trong mã |
|---|---|---|
| Đỉnh | An, Bình, Sao Mai | `Vertex` |
| Cạnh, luôn có chiều | An quen Bình | `Edge` |
| Thuộc tính | tuổi, từ năm | `PropertyKey` |
| Loại đỉnh | người, công ty | `VertexLabel` |
| Loại cạnh | quen, làm ở | `EdgeLabel` |
| Chỉ mục | tìm người theo tuổi | `Index` |

Bốn dòng cuối gọi chung là **schema**, phải khai báo trước khi thêm dữ liệu. Nhờ vậy, ghi chữ vào ô tuổi hay gõ sai tên thuộc tính thì bị từ chối ngay.

**ID của đỉnh** có ba cách đặt, chọn cho từng loại đỉnh:

- Khóa chính: ghép số hiệu của loại với giá trị thuộc tính, ví dụ `1:An`. Thêm An lần nữa là ghi đè, không sinh ra An thứ hai.
- Tự sinh: hệ thống cấp một số.
- Tự đặt: người dùng đưa vào chuỗi, số hoặc UUID.

**Cạnh** được nhận ra bằng đỉnh nguồn, loại cạnh và đỉnh đích. Muốn nối nhiều lần giữa hai đỉnh, như An chuyển tiền cho Bình nhiều lần, thì khai báo thêm khóa sắp xếp, ví dụ thời điểm chuyển.

## 3. Nằm trên đĩa ra sao

### RocksDB lo gì, mình lo gì

RocksDB là thư viện lưu khóa–giá trị, chạy ngay trong ứng dụng Java, không phải cài thêm máy chủ. Nó lo ba việc:

- giữ mọi khóa theo thứ tự byte, nên đọc "từ khóa này đến khóa kia" rất nhanh;
- ghi nhiều khóa một lúc theo kiểu được hết hoặc không được gì;
- nén, đệm và dọn file.

Nó không biết đỉnh, cạnh hay tuổi là gì. Toàn bộ ý nghĩa nằm ở cách mình đặt khóa.

### Bảy bảng

| Bảng | Khóa | Giá trị | Để trả lời |
|---|---|---|---|
| `VERTEX` | ID đỉnh | loại, thuộc tính | Đỉnh này có gì? |
| `OUT` | đỉnh nguồn, loại cha, loại cạnh, khóa sắp xếp, đỉnh đích | thuộc tính của cạnh | Đỉnh này nối tới đâu? |
| `IN` | đỉnh đích, loại cha, loại cạnh, khóa sắp xếp, đỉnh nguồn | như `OUT` | Những đỉnh nào nối tới đỉnh này? |
| `LABEL` | loại, ID | trống | Có những đỉnh nào thuộc loại này? |
| `INDEX` | chỉ mục, giá trị, ID | trống | Ai 30 tuổi? |
| `EXPIRY` | giờ hết hạn, ID | trống | Cái nào đã hết hạn, cần dọn? |
| `OLAP` | số hiệu lần chạy, thứ tự hoặc ID đỉnh | kết quả tính toán | Điểm PageRank của đỉnh này là bao nhiêu? |

Mỗi cạnh được ghi hai lần, một ở `OUT` và một ở `IN`. Tốn gấp đôi chỗ, đổi lại đi ngược chiều cũng nhanh như đi xuôi.

Ngoài bảy bảng còn hai bảng phụ không chứa đỉnh hay cạnh: `NOTE` nhớ việc nhập đã đọc tới đâu, `CHANGE` giữ những thay đổi đang chờ gửi ra Kafka. Chúng nằm chung kho để được ghi cùng giao dịch với dữ liệu.

Loại cha đứng trước loại cạnh trong khóa, nên hỏi theo loại cha cũng chỉ là đọc một đoạn liền nhau. Loại không có cha thì chỗ đó ghi chính số hiệu của nó.

### Ví dụ khi đã ghi xuống

Đây là đồ thị ở mục 2, đúng theo thứ tự RocksDB đang giữ, bỏ bớt cột loại cha cho dễ nhìn. Trên đĩa, tên loại và tên chỉ mục được thay bằng số hiệu 4 byte cho ngắn.

```
VERTEX   1:An                               người, tuổi 30
VERTEX   1:Bình                             người, tuổi 27
VERTEX   2:Sao Mai                          công ty

OUT      1:An        quen    1:Bình         từ 2020
OUT      1:An        làm ở   2:Sao Mai      từ 2023

IN       1:Bình      quen    1:An           từ 2020
IN       2:Sao Mai   làm ở   1:An           từ 2023

INDEX    người_theo_tuổi   27   1:Bình
INDEX    người_theo_tuổi   30   1:An
```

Hai cạnh đi ra từ An nằm sát nhau trong `OUT`. Dù đồ thị có một tỷ cạnh khác, đọc các cạnh của An vẫn chỉ là đọc hai dòng này.

### Vì sao phải tự đổi giá trị thành byte

RocksDB chỉ so sánh từng byte. Java lưu số -1 thành `FF FF FF FF`, so theo byte thì lại lớn hơn 30, nên câu "nhiệt độ dưới 30" sẽ bỏ sót mọi ngày âm độ. `ByteWriter` viết giá trị theo cách khác, để thứ tự byte trùng với thứ tự thật:

| Giá trị | Byte ghi xuống |
|---|---|
| -1 | `03 7F FF FF FF FF FF FF FF` |
| 27 | `03 80 00 00 00 00 00 00 1B` |
| 30 | `03 80 00 00 00 00 00 00 1E` |
| An | `08 41 6E 00` |
| Anh | `08 41 6E 68 00` |

Byte đầu là kiểu: 3 là số nguyên, 8 là chữ. Số được đảo bit dấu để số âm đứng trước. Chữ kết thúc bằng byte 0 để "An" đứng trước "Anh".

### Mỗi đồ thị một kho

Mỗi đồ thị là một thư mục RocksDB riêng. Đồ thị nào dùng thư mục nào thì ghi trong cơ sở dữ liệu quan hệ. Nhờ vậy:

- xóa trắng là tạo thư mục mới rồi đổi dòng đó, xong mới xóa thư mục cũ;
- nhân bản và sao lưu là chép thư mục, trong lúc chép vẫn đọc ghi bình thường;
- khôi phục là chép bản sao lưu ra thư mục mới rồi đổi dòng đó.

Việc đổi chỉ là một câu SQL nên không có trạng thái nửa cũ nửa mới.

## 4. Đọc

| Câu hỏi | Đọc ở đâu | Phải đọc bao nhiêu |
|---|---|---|
| Đỉnh `1:An` có gì | `VERTEX`, đúng một khóa | 1 dòng |
| An quen những ai | `OUT`, các khóa bắt đầu bằng `1:An`, quen | số người An quen |
| Những ai quen Bình | `IN`, các khóa bắt đầu bằng `1:Bình`, quen | số người quen Bình |
| Ai từ 25 đến dưới 30 tuổi | `INDEX`, từ tuổi 25 đến trước tuổi 30 | số người trong khoảng đó |
| Có những người nào | `LABEL`, các khóa bắt đầu bằng người | số người |
| Điều kiện không có chỉ mục nào giúp được | quét hết `VERTEX` rồi lọc | toàn bộ đỉnh |

Với một câu truy vấn, lõi thử lần lượt: theo ID, theo chỉ mục, theo loại, cuối cùng mới quét hết.

"Bạn của bạn An" là đọc các cạnh của An, rồi với mỗi người tìm được lại đọc các cạnh của người đó. Thời gian phụ thuộc vào số cạnh đi qua, gần như không phụ thuộc vào độ lớn của đồ thị.

Câu "An quen những ai" viết bằng tầng `graphdata`:

```java
List<Object> quen = data.read(graph, view ->
        view.edges("1:An", Direction.OUT, List.of("quen")).map(Edge::target).toList());
```

- `read` mở một **ảnh chụp**: từ đầu đến cuối chỉ thấy dữ liệu của cùng một thời điểm, dù người khác đang ghi.
- `edges` trả về một `Stream` đọc tới đâu lấy tới đó. Đỉnh có một triệu cạnh mà chỉ cần mười cạnh đầu thì chỉ đọc mười dòng.
- Bên trong, `ElementCodec.edgesOf` ghép phần đầu khóa thành byte, còn `KeyRangeScan` của tầng `store` chạy qua những khóa bắt đầu bằng phần đó.

Chỉ `ElementCodec` biết byte được xếp thế nào. Những chỗ khác làm việc với `Vertex` và `Edge`.

## 5. Ghi

Từ đây "khóa" vẫn là key, còn giữ chỗ để người khác không sửa được thì gọi là lock.

Thêm cạnh "An quen Bình" gồm năm bước, tất cả trong một giao dịch:

1. Mở giao dịch.
2. Giữ lock chung trên hai đỉnh An và Bình, đồng thời kiểm tra chúng có thật và đúng loại. Lock chung thì nhiều người cùng giữ được, chỉ chặn người muốn sửa hoặc xóa đỉnh.
3. Kiểm tra thuộc tính theo schema.
4. Ghi vào `OUT`, `IN` và các bảng phụ (`LABEL`, `INDEX`, `EXPIRY`) nếu loại cạnh này có dùng.
5. Chốt. RocksDB ghi mọi thay đổi vào nhật ký, chờ ổ đĩa báo xong rồi mới trả lời là thành công.

Chỗ dễ sai nhất là bảng phụ bị lệch với dữ liệu chính, ví dụ An đã 31 tuổi mà chỉ mục vẫn ghi 30. Vì vậy chỉ có **một hàm** liệt kê mọi dòng phụ của một đỉnh hoặc cạnh. Thêm, sửa, xóa và dựng lại chỉ mục đều dùng hàm đó. Khi sửa thì so danh sách trước với danh sách sau, rồi xóa dòng thừa và thêm dòng thiếu. Hàm đó là `ElementRows.of`.

Xóa đỉnh thì xóa luôn mọi cạnh ở cả hai chiều. Riêng đỉnh có quá nhiều cạnh phải xóa theo từng đợt, nên giữa chừng có thể thấy đỉnh còn mà một phần cạnh đã mất.

| Tình huống | Kết quả | Đã thử chưa |
|---|---|---|
| Lỗi giữa chừng khi đang ghi | Không dòng nào được ghi | Rồi |
| 8 luồng cùng sửa một giá trị | Không lần sửa nào bị mất | Rồi |
| Hai giao dịch chờ lock của nhau | Một bên bị hủy rồi tự chạy lại, không treo | Rồi |
| Đang đọc thì có người ghi thêm | Người đang đọc vẫn thấy dữ liệu của lúc bắt đầu | Rồi |
| Tắt ứng dụng rồi mở lại | Dữ liệu còn đủ | Rồi |
| Mất điện đột ngột | Việc đã báo thành công thì còn nguyên, việc dở dang thì có đủ hoặc không có gì | Chưa, đang dựa vào cam kết của RocksDB |
| Xóa An trong lúc người khác nối cạnh vào An | Người đến sau phải chờ. Kết quả là cạnh bị xóa theo An, hoặc người nối được báo An không còn | Rồi |
| Hàng nghìn thao tác ngẫu nhiên từ nhiều luồng, xen lẫn thêm và bỏ chỉ mục | Bảy bảng khớp nhau từng dòng | Rồi |

## 6. Schema và chỉ mục

Schema nằm trong cơ sở dữ liệu quan hệ (H2 hoặc PostgreSQL), không nằm trong RocksDB. Nó nhỏ, ít đổi, và là chỗ luyện Spring Data, giao dịch và Flyway. Khi chạy, schema được giữ sẵn trong bộ nhớ và chỉ đọc lại khi có thay đổi.

Có năm kiểu chỉ mục:

| Kiểu | Dùng cho | Ví dụ |
|---|---|---|
| `SECONDARY` | so sánh bằng | thành phố là Huế |
| `RANGE` | lớn hơn, nhỏ hơn, trong khoảng | tuổi từ 25 đến 35 |
| `SHARD` | bằng, rồi so sánh | thành phố là Huế và tuổi trên 25 |
| `SEARCH` | có chứa từ | gõ "nguyen" ra cả "Nguyễn" |
| `UNIQUE` | cấm trùng | số điện thoại |

Cả năm kiểu nằm chung bảng `INDEX`, khóa luôn là số hiệu chỉ mục, các giá trị, rồi tới ID.

**Thêm chỉ mục khi đã có dữ liệu** chạy ở nền, theo bốn bước:

1. Lưu chỉ mục với trạng thái "đang dựng". Từ lúc này mọi lần ghi mới đều ghi cả vào chỉ mục.
2. Báo cho kho biết schema đã sang phiên bản mới, và chờ những lần ghi theo bản cũ chạy xong. Lần ghi nào còn cầm bản cũ thì phải làm lại theo bản mới.
3. Quét dữ liệu cũ, mỗi đợt vài trăm dòng, bổ sung vào chỉ mục.
4. Đổi trạng thái thành "sẵn sàng". Đến lúc này câu truy vấn mới được dùng chỉ mục.

Làm đúng thứ tự này thì vừa dựng vừa ghi vẫn không sót dòng nào.

## 7. Những phần dựa trên lõi

### Gremlin và Cypher

Gremlin là ngôn ngữ truy vấn đồ thị của Apache TinkerPop. Câu "bạn của bạn An" viết là:

```
g.V('1:An').out('quen').out('quen')
```

TinkerPop có sẵn phần đọc câu và chạy từng bước. Phần tự viết là cầu nối (mẫu thiết kế **Adapter**): khi nó hỏi "các cạnh `quen` đi ra từ `1:An`" thì `graphdata` đọc bảng `OUT`. Thêm một phần tối ưu nữa: điều kiện như `has('tuổi', gt(25))` được đổi thành đọc chỉ mục, thay vì quét hết rồi lọc.

Cypher là ngôn ngữ của Neo4j. Cùng câu trên viết là:

```
MATCH (:người {tên: 'An'})-[:quen]->()-[:quen]->(b) RETURN b
```

Bộ máy Cypher tự viết từ đầu, không dịch sang Gremlin. Thư viện dịch có sẵn, `cypher-for-gremlin`, ra bản cuối từ tháng 11/2019. Tự viết thì luyện được nhiều hơn, và lỗi báo ra đúng chỗ người dùng gõ. Một câu đi qua năm chặng:

| Chặng | File | Việc | Tên kỹ thuật |
|---|---|---|---|
| 1 | `Token` | Cắt câu thành từng từ, nhớ vị trí để báo lỗi | Lexer |
| 2 | `CypherParser` | Ghép các từ thành cây cú pháp | Recursive Descent Parser, Abstract Syntax Tree |
| 3 | `SemanticChecker` | Soát tên biến, tên loại, tên thuộc tính trước khi chạy | Semantic Analysis |
| 4 | `MatchPlan` | Chọn đỉnh nào để bắt đầu tìm và đi theo thứ tự nào cho đỡ phải đọc nhiều | Query Planner |
| 5 | `Interpreter`, `PatternMatcher` | Chạy từng mệnh đề, thử từng cách ghép mẫu, sai thì quay lui | Interpreter, Backtracking |

Chặng 4 quyết định tốc độ. Ở câu trên có thể bắt đầu từ An hoặc từ `b`. Bắt đầu từ An thì chỉ tìm một khóa rồi đi theo cạnh, còn bắt đầu từ `b` thì phải thử mọi đỉnh. `MatchPlan` chấm điểm từng cách: có ID là rẻ nhất, rồi tới khóa chính, chỉ mục, loại, cuối cùng là quét hết.

Cả hai ngôn ngữ dùng chung một mức giới hạn thời gian và số lần đọc. Câu nào cũng chạy thử ở chế độ chỉ đọc trước; gặp lệnh ghi đầu tiên thì dừng và chạy lại từ đầu trong một giao dịch ghi. Nhờ vậy câu đọc không bao giờ phải giữ khóa của ai.

Câu Cypher chỉ đọc mà nặng thì nhiều nhân cùng làm. `ParallelSegment` cắt phần dữ liệu đầu tiên thành nhiều khúc, `ParallelExecutor` giao khúc cho luồng rảnh rồi trả kết quả về đúng thứ tự, nên kết quả y hệt khi chạy một luồng. Cách này tên là **Morsel-Driven Parallelism**, số đo ở [THIET-KE.md](THIET-KE.md), mục 5.

### Thuật toán

Có hai nhóm, viết theo hai cách khác hẳn nhau.

**Đi từ vài đỉnh**, như đường ngắn nhất, các đỉnh trong k bước, vòng kín: đọc thẳng từ kho, trong một ảnh chụp. Mọi thuật toán nhóm này đi qua `GraphWalker`, nơi lọc cạnh theo loại và thuộc tính, bỏ đỉnh có quá nhiều cạnh và đếm số đỉnh đã ghé.

**Trên toàn đồ thị**, như PageRank, Louvain, đếm tam giác: phải đi qua mọi cạnh nhiều lần, nên đọc kho từng lần thì quá chậm. Các bước:

1. Đánh số lại các đỉnh thành 0, 1, 2… và đếm số cạnh của từng đỉnh.
2. Tính bộ nhớ cần dùng. Không đủ thì từ chối ngay.
3. Nạp cạnh vào hai mảng số. Mảng thứ nhất ghi hàng xóm của các đỉnh nối tiếp nhau, mảng thứ hai ghi mỗi đỉnh bắt đầu ở đâu trong mảng thứ nhất. Cách xếp này tên là **Compressed Sparse Row** (CSR).
4. Chạy thuật toán trên hai mảng đó, chia cho nhiều nhân máy, vừa chạy vừa báo tiến độ.
5. Ghi kết quả vào bảng `OLAP` dưới số hiệu của lần chạy.

Kết quả của các nhân máy được cộng theo một thứ tự cố định. Nếu không, số thập phân cộng theo thứ tự khác nhau sẽ lệch ở chữ số cuối, và hai lần chạy ra hai kết quả.

**Tìm đỉnh giống nhau** cũng thuộc nhóm này. `fastrp` đổi mỗi đỉnh thành một vector rồi cất vào bảng `OLAP`. Lúc người dùng bấm **Tìm người giống**, `SimilarService` đọc lần lượt vector của mọi đỉnh cùng loại, giữ lại những đỉnh gần nhất, rồi `VertexProfile` đọc dữ liệu thật để nói vì sao giống.

### Một lần bấm chuột đi qua những đâu

Bấm vào An trên hình để xem An nối với ai:

| Bước | Nơi xử lý | Việc |
|---|---|---|
| 1 | Trình duyệt | Gửi yêu cầu mở rộng đỉnh `1:An` |
| 2 | `auth` | Phiên đăng nhập còn hạn không, có được xem đồ thị này không |
| 3 | `catalog` | Đồ thị này dùng kho nào |
| 4 | `schema` | Lấy schema, thường đã có sẵn trong bộ nhớ |
| 5 | `graphdata` | Mở ảnh chụp, hỏi các cạnh của `1:An` |
| 6 | `store` | Đọc đoạn khóa bắt đầu bằng `1:An` trong `OUT` và `IN` |
| 7 | `graphdata` | Đổi byte thành `Vertex` và `Edge` |
| 8 | Trình duyệt | Nhận JSON, vẽ thêm Bình và Sao Mai |

## 8. Đọc mã từ đâu

Phần Java có khoảng 45.000 dòng. Riêng lõi, tức sáu phần dưới đây, chừng 19.600 dòng. Nên đọc từ dưới lên, theo năm lượt. Mở một miền mới thì xem `package-info.java` rồi tới thư mục `api` trước, đó là tất cả những gì miền đó cho nơi khác dùng.

**Lượt 1: `store`**, đọc và ghi byte an toàn.

| File | Nội dung | Luyện được gì |
|---|---|---|
| [Table](../graph-server/src/main/java/vn/graphplatform/store/model/Table.java) | Bảy bảng dữ liệu và hai bảng phụ | `enum` |
| [GraphStoreTest](../graph-server/src/test/java/vn/graphplatform/store/engine/GraphStoreTest.java) | Cách dùng kho, nên xem trước khi đọc phần bên trong | JUnit, kiểm thử nhiều luồng |
| [ByteWriter](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteWriter.java), [ByteReader](../graph-server/src/main/java/vn/graphplatform/store/bytes/ByteReader.java) | Đổi giá trị thành byte và ngược lại | `switch` theo kiểu, thao tác bit, UTF-8 |
| [GraphStore](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStore.java) | Cửa vào của kho: đọc, ghi, chép, dọn | lambda, `ReentrantReadWriteLock`, chạy lại khi đụng nhau |
| [StoreSessions](../graph-server/src/main/java/vn/graphplatform/store/session/StoreSessions.java) | Tạo ảnh chụp, chốt giao dịch, thử lại và phát lại nhật ký | `try` với tài nguyên |
| [StoreReader](../graph-server/src/main/java/vn/graphplatform/store/session/StoreReader.java), [SnapshotReader](../graph-server/src/main/java/vn/graphplatform/store/session/SnapshotReader.java), [StoreTransaction](../graph-server/src/main/java/vn/graphplatform/store/session/StoreTransaction.java) | Đọc trên ảnh chụp; đọc và ghi trong giao dịch | `sealed class`, kế thừa |
| [KeyRangeScan](../graph-server/src/main/java/vn/graphplatform/store/session/KeyRangeScan.java) | Con trỏ chạy qua một đoạn khóa | `AutoCloseable`, `try (...)` |
| [StoreEngine](../graph-server/src/main/java/vn/graphplatform/store/engine/StoreEngine.java), [StoreProperties](../graph-server/src/main/java/vn/graphplatform/store/config/StoreProperties.java) | Cấu hình RocksDB: bộ nhớ đệm, nén, thời gian chờ | `record`, `@ConfigurationProperties` |
| [GraphStores](../graph-server/src/main/java/vn/graphplatform/store/engine/GraphStores.java) | Tạo, mở, chép, xóa kho của từng đồ thị | `@Component`, `ConcurrentHashMap` |

**Lượt 2: `schema`**, khai báo và luật.

| File | Nội dung | Luyện được gì |
|---|---|---|
| [Schema](../graph-server/src/main/java/vn/graphplatform/schema/model/Schema.java), [VertexLabel](../graph-server/src/main/java/vn/graphplatform/schema/model/VertexLabel.java), [EdgeLabel](../graph-server/src/main/java/vn/graphplatform/schema/model/EdgeLabel.java) | Schema của một đồ thị, không sửa được sau khi tạo | `record`, `sealed interface` |
| [SchemaDraft](../graph-server/src/main/java/vn/graphplatform/schema/domain/SchemaDraft.java) | Mọi luật SCH nằm ở đây, không dính tới cơ sở dữ liệu nên kiểm thử rất nhanh | Tách luật nghiệp vụ khỏi hạ tầng |
| [SchemaService](../graph-server/src/main/java/vn/graphplatform/schema/application/SchemaService.java) | Mở giao dịch, sửa bản nháp, lưu phần thay đổi, phát sự kiện | `@Transactional`, Spring Data JDBC, sự kiện của Spring |
| [SchemaScript](../graph-server/src/main/java/vn/graphplatform/schema/script/SchemaScript.java) | Đọc câu lệnh khai báo schema | Tự viết bộ đọc cú pháp |

**Lượt 3: `graphdata`**, đỉnh và cạnh.

| File | Nội dung | Luyện được gì |
|---|---|---|
| [ElementCodec](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementCodec.java) | Cách xếp byte của từng bảng | Thiết kế khóa |
| [ElementRows](../graph-server/src/main/java/vn/graphplatform/graphdata/storage/ElementRows.java) | Mọi dòng của một đỉnh hoặc cạnh ở bảy bảng | Một nguồn duy nhất cho dữ liệu phụ |
| [GraphSessions](../graph-server/src/main/java/vn/graphplatform/graphdata/session/GraphSessions.java) | Cửa vào: đọc trên ảnh chụp, ghi trong giao dịch, làm lại khi schema đổi | Lambda, chạy lại an toàn |
| [ReadSession](../graph-server/src/main/java/vn/graphplatform/graphdata/session/ReadSession.java), [WriteSession](../graph-server/src/main/java/vn/graphplatform/graphdata/session/WriteSession.java) | Mặt tiền: nhìn vào là biết làm được gì, còn việc nằm ở các lớp dưới | Mẫu Facade, ghép lớp thay cho kế thừa |
| [VertexReader](../graph-server/src/main/java/vn/graphplatform/graphdata/read/VertexReader.java), [LabelReader](../graph-server/src/main/java/vn/graphplatform/graphdata/read/LabelReader.java), [AdjacencyReader](../graph-server/src/main/java/vn/graphplatform/graphdata/read/AdjacencyReader.java) | Đọc theo ID, tìm theo điều kiện, đi quanh một đỉnh | `Stream` đọc tới đâu lấy tới đó |
| [ElementVisibility](../graph-server/src/main/java/vn/graphplatform/graphdata/read/ElementVisibility.java) | Cái gì còn sống, ai được thấy | Gom một luật về một chỗ |
| [IndexPlanner](../graph-server/src/main/java/vn/graphplatform/graphdata/index/IndexPlanner.java), [IndexLookup](../graph-server/src/main/java/vn/graphplatform/graphdata/index/IndexLookup.java) | Chọn chỉ mục, rồi đi theo nó | `switch` trên `enum`, tách quyết định khỏi việc làm |
| [VertexWriter](../graph-server/src/main/java/vn/graphplatform/graphdata/write/VertexWriter.java), [EdgeWriter](../graph-server/src/main/java/vn/graphplatform/graphdata/write/EdgeWriter.java) | Thêm, sửa, gộp, xóa | Lock trước rồi mới đọc |
| [ElementRowWriter](../graph-server/src/main/java/vn/graphplatform/graphdata/write/ElementRowWriter.java) | Chỗ duy nhất đổi dòng trong kho | Giữ bảy bảng luôn khớp nhau |
| [SchemaChangeListener](../graph-server/src/main/java/vn/graphplatform/graphdata/maintenance/SchemaChangeListener.java), [IndexBuildJob](../graph-server/src/main/java/vn/graphplatform/graphdata/maintenance/IndexBuildJob.java) | Dựng và dọn chỉ mục ở nền | Nghe sự kiện, tác vụ chạy lại được |
| [RandomOperationsTest](../graph-server/src/test/java/vn/graphplatform/graphdata/RandomOperationsTest.java) | Hàng nghìn thao tác ngẫu nhiên rồi đối chiếu bảy bảng | Kiểm thử ngẫu nhiên, nhiều luồng |

**Lượt 4: `execution` và `query`**, chạy có giới hạn và hai ngôn ngữ truy vấn.

| File | Nội dung | Luyện được gì |
|---|---|---|
| [ExecutionEngine](../graph-server/src/main/java/vn/graphplatform/execution/runtime/ExecutionEngine.java) | Chạy một câu: hàng chờ, giới hạn, đọc trước rồi mới ghi | `ThreadPoolExecutor`, `Future` |
| [ExecutionBudget](../graph-server/src/main/java/vn/graphplatform/execution/session/ExecutionBudget.java), [TimeoutInterrupter](../graph-server/src/main/java/vn/graphplatform/execution/runtime/TimeoutInterrupter.java) | Đếm số lần đọc; hết giờ thì ngắt câu đang chạy | `Thread.interrupt`, `synchronized` |
| [Token](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/Token.java), [Expr](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/Expr.java), [CypherParser](../graph-server/src/main/java/vn/graphplatform/query/cypher/syntax/CypherParser.java) | Từ câu chữ tới cây cú pháp | `sealed interface`, `record`, đệ quy |
| [MatchPlan](../graph-server/src/main/java/vn/graphplatform/query/cypher/plan/MatchPlan.java), [PatternMatcher](../graph-server/src/main/java/vn/graphplatform/query/cypher/match/PatternMatcher.java) | Chọn thứ tự tìm rồi đi tìm | Quay lui, chọn đường rẻ nhất |
| [Evaluator](../graph-server/src/main/java/vn/graphplatform/query/cypher/eval/Evaluator.java), [Interpreter](../graph-server/src/main/java/vn/graphplatform/query/cypher/run/Interpreter.java) | Tính biểu thức, chạy từng mệnh đề | `switch` theo kiểu, mẫu Interpreter |
| [GremlinGraph](../graph-server/src/main/java/vn/graphplatform/query/gremlin/GremlinGraph.java), [SearchStrategy](../graph-server/src/main/java/vn/graphplatform/query/gremlin/SearchStrategy.java) | Nối kho của mình vào TinkerPop; đổi `has()` thành đọc chỉ mục | Mẫu Adapter, mở rộng một thư viện lớn |
| [RandomPatternTest](../graph-server/src/test/java/vn/graphplatform/query/cypher/RandomPatternTest.java), [GremlinTest](../graph-server/src/test/java/vn/graphplatform/query/gremlin/GremlinTest.java) | So với cách thử hết mọi khả năng, so với TinkerGraph | Kiểm thử bằng một chuẩn độc lập |

**Lượt 5: `algorithm`**, thuật toán.

| File | Nội dung | Luyện được gì |
|---|---|---|
| [GraphWalker](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/engine/GraphWalker.java), [UnweightedPaths](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/UnweightedPaths.java) | Đi theo cạnh; tìm đường | Duyệt theo chiều rộng, đi từ hai đầu gặp nhau ở giữa |
| [WeightedPaths](../graph-server/src/main/java/vn/graphplatform/algorithm/oltp/WeightedPaths.java) | Đường ngắn nhất theo trọng số | Dijkstra, `PriorityQueue` |
| [InMemoryGraph](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/InMemoryGraph.java), [AlgorithmMemory](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmMemory.java) | Nạp cả đồ thị vào mảng số; xin bộ nhớ trước khi chạy | Cấu trúc dữ liệu gọn trong bộ nhớ |
| [AlgorithmRun](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/engine/AlgorithmRun.java) | Chia việc cho nhiều nhân máy, báo tiến độ, hủy | Chạy song song mà kết quả không đổi |
| [PageRank](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/centrality/PageRank.java), [Louvain](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Louvain.java), [Triangles](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/community/Triangles.java) | Ba thuật toán nên đọc trước | Thuật toán đồ thị kinh điển |
| [ParallelExecutor](../graph-server/src/main/java/vn/graphplatform/execution/session/ParallelExecutor.java), [ParallelSegment](../graph-server/src/main/java/vn/graphplatform/query/cypher/run/ParallelSegment.java) | Chia một câu Cypher cho nhiều luồng | `ReentrantLock`, `Condition`, chia việc cho đều |
| [FastRp](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/embedding/FastRp.java), [TypedGraph](../graph-server/src/main/java/vn/graphplatform/algorithm/olap/embedding/TypedGraph.java), [SimilarService](../graph-server/src/main/java/vn/graphplatform/algorithm/application/SimilarService.java) | Đổi đỉnh thành vector, tìm đỉnh giống nhau | Node embedding, độ giống cosine |

Cách chạy máy chủ và giao diện nằm ở [README.md](../README.md).

## 9. So với HugeGraph và Neo4j

| | HugeGraph | Bản này |
|---|---|---|
| Kho mặc định | RocksDB | RocksDB |
| Lưu cạnh | Hai lần, theo hai chiều | Hai lần, theo hai chiều |
| Chỉ mục | Năm kiểu, mỗi kiểu có bảng riêng | Năm kiểu, chung một bảng |
| Cách chia chương trình | Server, Hubble, Loader, Tools, Computer chạy riêng | Một ứng dụng Spring Boot |
| Ô Gremlin | Chạy được cả mã Groovy | Chỉ nhận câu Gremlin thuần |
| Cypher | Dịch sang Gremlin | Bộ máy riêng |
| Chạy cụm | Có, chia được một đồ thị ra nhiều máy | Có, mỗi máy giữ đủ dữ liệu |

Không chạy Groovy là cố ý. Cho phép Groovy nghĩa là ai truy vấn được cũng chạy được mã tùy ý trên máy chủ. HugeGraph chặn bằng SecurityManager, nhưng Java đã bỏ hẳn thứ này từ bản 24. Đổi lại, câu truy vấn không khai báo được biến, vòng lặp hay hàm riêng.

Bản này không chép mã của hai bên, chỉ học cách làm:

| Học từ | Những gì đã có |
|---|---|
| HugeGraph | Lưu trên RocksDB, mỗi cạnh ghi hai chiều; năm kiểu chỉ mục; thời hạn sống; thuộc tính tính sẵn (OLAP); 25 thuật toán đi từ vài đỉnh; màn hình Hubble; dựng đồ thị từ văn bản bằng AI |
| Neo4j Enterprise | Cypher tự chọn thứ tự rẻ nhất; `EXPLAIN` và `PROFILE`; nhớ sẵn số đỉnh và cạnh của từng loại; quyền tới từng thuộc tính; sao lưu khi đang chạy; nhiều đồ thị trên một máy chủ; báo mỗi thay đổi ra ngoài (qua Kafka); nhiều máy chủ dự phòng bằng Raft; một câu Cypher chạy trên nhiều nhân; tìm đỉnh giống nhau bằng vector (FastRP) |

Những thứ hai bên có mà bản này chưa có:

- Chia một đồ thị ra nhiều máy. HugeGraph làm được khi chạy với kho HStore. Neo4j chỉ có trong gói Infinigraph, không nằm trong bản Enterprise thường ([tài liệu của Neo4j](https://neo4j.com/docs/operations-manual/current/scalability/sharded-property-databases/overview/)).
- Đọc từ máy dự phòng. Hiện mọi câu đọc đều do máy chính trả lời.
- Giao thức Bolt, nên không dùng được trình kết nối của Neo4j. Chương trình khác gọi qua HTTP.
- Đăng nhập qua LDAP. Hiện có OpenID Connect.
- Một câu truy vấn chạy trên nhiều đồ thị cùng lúc.

## 10. Vì sao chọn RocksDB, và cái giá

| Cách | Được | Mất |
|---|---|---|
| **Tự viết trên RocksDB** (đang chọn) | Đi nhiều bước nhanh, có nhiều đồ thị, sao lưu khi đang chạy, giống HugeGraph nhất | Nhiều mã hơn, phải tự lo cho dữ liệu luôn đúng |
| PostgreSQL | Ít mã, có sẵn giao dịch, chỉ mục, sao lưu; sát việc Spring Boot hằng ngày | Mỗi bước đi thêm một phép nối bảng nên đi sâu thì chậm; phần lưu trữ không còn gì để tự viết |
| Neo4j Community | Có sẵn Cypher và lõi đồ thị tốt | Một đồ thị mỗi máy chủ, không sao lưu khi đang chạy, không chạy cụm |

Chọn RocksDB thì phải chấp nhận ba điều:

- RocksDB viết bằng C++. Dùng sai có thể làm sập cả ứng dụng chứ không chỉ báo lỗi. Vì vậy chỉ `store` được gọi nó.
- Mỗi kho chỉ một ứng dụng mở được, nên chạy nhiều máy chủ thì mỗi máy một kho, chép cho nhau qua Raft.
- Thuật toán toàn đồ thị cần đủ bộ nhớ. Chương trình tính 400 byte cho mỗi đỉnh và 48 byte cho mỗi cạnh, gồm cả phần dùng để tính, nên 10 triệu đỉnh và 100 triệu cạnh cần chừng 9 GB.

## 11. Khi nào thì lõi coi là xong

| Bước | Luyện được gì | Xong khi |
|---|---|---|
| 1. `store` | Đa luồng, byte, tài nguyên ngoài Java | Đã xong |
| 2. `schema` | `record`, Spring Data, `@Transactional`, Flyway | Đã xong |
| 3. `graphdata` | Cấu trúc dữ liệu, lock, kiểm thử ngẫu nhiên | Đã xong |
| 4. `query` | Nối vào một thư viện lớn, tự viết một ngôn ngữ, tối ưu truy vấn | Đã xong |
| 5. `algorithm` | Thuật toán đồ thị, chạy song song | Đã xong |

Giao diện đã nối vào cả năm bước.
