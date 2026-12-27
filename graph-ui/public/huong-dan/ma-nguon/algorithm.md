# algorithm: những câu hỏi mà một câu truy vấn không trả lời được

"An quen những ai" là một câu truy vấn. "Ai là người quan trọng nhất trong cả mạng" thì không: phải xem **mọi** mối quan hệ rồi tính toán. Module này chứa sẵn những phép tính như vậy.

Bạn không cần biết trước thuật toán nào. Trang này giải thích đủ để đọc code, và mỗi file có phần giảng ý tưởng của thuật toán trong đó.

## Hai kiểu thuật toán, hai cách chạy

| | Từ vài đỉnh (`oltp`) | Cả đồ thị (`olap`) |
|---|---|---|
| Câu hỏi mẫu | Đường ngắn nhất từ An tới Bình | Xếp hạng mọi người trong mạng |
| Đọc dữ liệu | Đọc tới đâu tính tới đó, từ ổ đĩa | Nạp hết vào bộ nhớ rồi mới tính |
| Người dùng | Ngồi chờ, trong 30 giây | Xem thanh tiến độ, có thể đóng máy đi về |
| Kết quả | Hình vẽ và bảng, trả về ngay | Lưu lại, xem sau, tải CSV, dùng trong câu Cypher |
| Chặn quá tải bằng | Số lần đọc ([`ExecutionBudget`](execution/hop-dong.md#executionbudgetjava)) | Số bộ nhớ ([`AlgorithmMemory`](algorithm/may-toan-do-thi.md#algorithmmemoryjava)) |
| Một thuật toán là | [`LocalAlgorithm`](algorithm/may-duyet.md#localalgorithmjava) | [`GlobalAlgorithm`](algorithm/may-toan-do-thi.md#globalalgorithmjava) |

Hai tên `oltp` và `olap` lấy theo HugeGraph. Trong sách, *OLTP* là việc ngắn làm liên tục, *OLAP* là phân tích trên khối dữ liệu lớn.

## Bản đồ thư mục

```text
algorithm/
  package-info.java
  application/
    AlgorithmService.java
    AlgorithmTask.java
    SimilarService.java
    StartVertices.java
  domain/
    AlgorithmParameters.java
    centrality/
      Centrality.java
      PageRank.java
      ShortestPathCounter.java
    community/
      Components.java
      CutPoints.java
      GroupRefiner.java
      LabelPropagation.java
      Louvain.java
      Triangles.java
    embedding/
      ActivityFeatures.java
      CategoryColumn.java
      Embedding.java
      EmbeddingLayout.java
      FastRp.java
      NumberColumn.java
      TypedGraph.java
    engine/
      AdjacencyArray.java
      AlgorithmMemory.java
      AlgorithmOutcome.java
      AlgorithmRun.java
      BreadthFirstSearch.java
      CypherFilter.java
      GlobalAlgorithm.java
      GlobalAlgorithms.java
      GraphLoader.java
      InMemoryGraph.java
      UnionFind.java
    path/
      Distances.java
      FilteredPaths.java
      RandomWalks.java
    structure/
      GraphSummary.java
      LabelCounts.java
      Similarities.java
      SpanningTree.java
      SubgraphMatch.java
  oltp/
    CommonNeighbors.java
    FusiformSearch.java
    Neighborhood.java
    NeighborhoodSize.java
    PatternPaths.java
    PersonalizedRanking.java
    RingsAndRays.java
    Similarity.java
    UnweightedPaths.java
    WeightedPaths.java
    engine/
      GraphWalker.java
      LocalAlgorithm.java
      LocalAlgorithms.java
      PathCollector.java
      PathSearch.java
      TraversalResult.java
      TraversalStep.java
      TraversedPath.java
  similar/
    SimilarityAspect.java
    SimilarityScorer.java
    SimilarResult.java
    SimilarSearch.java
    VertexProfile.java
  web/
    AlgorithmController.java
    SimilarController.java
```

## Đường đi của một lần chạy từ vài đỉnh

Người dùng chọn "Đường đi ngắn nhất", gõ An và Bình, bấm chạy:

```text
POST …/algorithms/oltp/shortestPath   {"source": "An", "target": "Bình", "max_depth": 10}
   │
AlgorithmController        kiểm quyền (@Allow), nhận JSON
   │
AlgorithmService.run       tên có đúng không? ghi lịch sử, xin một chỗ chạy (execution)
   │
StartVertices.resolve      "An" → "1:An". Có hai An thì báo lỗi, không đoán
   │
LocalAlgorithms.run        tìm hàm theo tên, phát cho nó một Walker mới
   │
UnweightedPaths.shortest             ◄── thuật toán, chỉ vài chục dòng
   │  walker.near(đỉnh)        mỗi lần đọc đều đếm vào giới hạn
   ▼
TraversalResult.show       giữ lại vừa đủ để vẽ, tính điểm, gửi về
```

## Đường đi của một lần chạy trên cả đồ thị

```text
POST …/algorithms/olap/pagerank      trả lời ngay: "tác vụ số 42"
   │
AlgorithmService.submit    gửi việc sang module task
   ·
   ·  (một lúc sau, trên luồng của task)
   ▼
AlgorithmTask.run
   │
GlobalAlgorithms.run       mở một AlgorithmRun
   │   AlgorithmRun.load            đếm đỉnh, cạnh → xin bộ nhớ → nạp          tiến độ  0–20 %
   │   PageRank.run        tính, nhiều luồng                          tiến độ 20–90 %
   │   → Outcome           "đỉnh số 7 được 0,031 điểm"…
   ▼
AlgorithmResults.save      ghi vào RocksDB, đổi số 7 thành ID thật     tiến độ 90–99 %
   │
AlgorithmRun.close                  trả bộ nhớ, dừng luồng
```

Sau đó người dùng mở lại kết quả lúc nào cũng được: `rows` cho bảng, `csv` cho Excel, và Cypher đọc được điểm của từng đỉnh.

## Vì sao nạp cả đồ thị mà không tốn nhiều bộ nhớ

Trong lúc tính, không còn đỉnh nào mang tên. An là 0, Bình là 1, Cúc là 2. Mọi cạnh nằm trong **hai mảng số**:

```text
An→Bình, An→Cúc, Bình→Cúc

start = [0, 2, 3, 3]
to    = [1, 2, 2]

Hàng xóm của An (0):    to từ vị trí 0 tới trước 2   = 1, 2   = Bình, Cúc
Hàng xóm của Bình (1):  to từ vị trí 2 tới trước 3   = 2      = Cúc
Hàng xóm của Cúc (2):   to từ vị trí 3 tới trước 3   = không có
```

Mỗi cạnh tốn 4 byte cho mỗi chiều. Cách cất này tên là *CSR*, giải thích từng dòng ở [`AdjacencyArray`](algorithm/may-toan-do-thi.md#adjacencyarrayjava). Hiểu được hình trên là đọc được mọi file trong thư mục `olap`.

## Bao nhiêu luồng cũng ra một kết quả

Chạy hai lần mà ra hai bảng xếp hạng khác nhau thì không ai tin. Bốn quy tắc giữ cho kết quả cố định:

1. Chia việc theo **khúc cố định** 1024 đỉnh, không chia theo số luồng.
2. Cộng số thực theo đúng thứ tự khúc, vì cộng khác thứ tự thì chữ số cuối khác.
3. "Ngẫu nhiên" luôn có **hạt giống** tính từ dữ liệu, nên lần nào cũng ra dãy y như nhau.
4. Bằng điểm thì xếp theo số thứ tự hoặc ID.

## Có những gì, trả lời câu hỏi nào

Tên trong ngoặc là tên dùng trong địa chỉ web.

**Từ vài đỉnh**

| Câu hỏi | Thuật toán | File |
|---|---|---|
| Ai cách An đúng 2 bước? Trong vòng 2 bước? | `kout`, `kneighbor` (và bản `_post`) | [`Neighborhood`](algorithm/tu-vai-dinh.md#neighborhoodjava) |
| Cho xem cả vùng quanh An | `egonet` | [`Neighborhood`](algorithm/tu-vai-dinh.md#neighborhoodjava) |
| Có bao nhiêu người trong 3 bước? | `count` | [`NeighborhoodSize`](algorithm/tu-vai-dinh.md#neighborhoodsizejava) |
| An nối với Bình qua ai? | `shortestPath`, `allshortestpaths`, `paths`, `advancedPaths`, `multinodeshortestpath` | [`UnweightedPaths`](algorithm/tu-vai-dinh.md#unweightedpathsjava) |
| Đường nào rẻ nhất? | `weightedshortestpath`, `singlesourceshortestpath` | [`WeightedPaths`](algorithm/tu-vai-dinh.md#weightedpathsjava) |
| Đường đi theo mẫu "gọi điện, rồi chuyển tiền"? | `customizedpaths`, `templatepaths`, `customizedcrosspoints` | [`PatternPaths`](algorithm/tu-vai-dinh.md#patternpathsjava) |
| Tiền có quay vòng về không? | `rings` | [`RingsAndRays`](algorithm/tu-vai-dinh.md#ringsandraysjava) |
| Đi tới tận cùng thì tới đâu? Hai người gặp nhau ở đâu? | `rays`, `crosspoints` | [`RingsAndRays`](algorithm/tu-vai-dinh.md#ringsandraysjava) |
| Bạn chung là ai, nhiều hay ít? | `sameNeighbors`, `sameneighborsbatch`, `jaccardSimilarity`, `adamicadar`, `resourceallocation` | [`CommonNeighbors`](algorithm/tu-vai-dinh.md#commonneighborsjava) |
| Ai có mối quan hệ giống An? | `jaccardSimilarity_post`, `fusiformsimilarity` | [`CommonNeighbors`](algorithm/tu-vai-dinh.md#commonneighborsjava), [`Similarity`](algorithm/tu-vai-dinh.md#similarityjava) |
| Nên gợi ý gì cho An? | `personalrank`, `neighborrank` | [`PersonalizedRanking`](algorithm/tu-vai-dinh.md#personalizedrankingjava) |

**Cả đồ thị**

| Câu hỏi | Thuật toán | File |
|---|---|---|
| Đồ thị này trông thế nào? | `subgraph_stat`, `vertex_count`, `edge_count` | [`GraphSummary`](algorithm/duong-di-va-cau-truc.md#graphsummaryjava), [`LabelCounts`](algorithm/duong-di-va-cau-truc.md#labelcountsjava) |
| Ai quan trọng? | `pagerank`, `ppr`, `hits` | [`PageRank`](algorithm/toan-do-thi.md#pagerankjava) |
| Ai quan trọng, theo nghĩa khác? | `degree`, `closeness_centrality`, `betweenness_centrality`, `stress_centrality`, `eigenvector_centrality` | [`Centrality`](algorithm/toan-do-thi.md#centralityjava) |
| Có những nhóm nào? | `louvain`, `leiden`, `lpa`, `slpa` | [`Louvain`](algorithm/toan-do-thi.md#louvainjava), [`LabelPropagation`](algorithm/toan-do-thi.md#labelpropagationjava) |
| Mảnh nào rời hẳn ra? | `wcc`, `scc` | [`Components`](algorithm/toan-do-thi.md#componentsjava) |
| Mất ai thì mạng đứt đôi? | `articulation_points`, `bridges` | [`CutPoints`](algorithm/toan-do-thi.md#cutpointsjava) |
| Mạng dày hay thưa, lõi ở đâu? | `triangle_count`, `clustering_coefficient`, `kcore`, `jaccard` | [`Triangles`](algorithm/toan-do-thi.md#trianglesjava) |
| Mọi đỉnh cách An bao xa? | `sssp`, `kout`, `depth` | [`Distances`](algorithm/duong-di-va-cau-truc.md#distancesjava) |
| Nối mọi nơi sao cho rẻ nhất? | `minimum_spanning_tree` | [`SpanningTree`](algorithm/duong-di-va-cau-truc.md#spanningtreejava) |
| Tiền có chạy vòng, có đi theo chuỗi không? | `cycle_detection`, `links` | [`FilteredPaths`](algorithm/duong-di-va-cau-truc.md#filteredpathsjava) |
| Hình này xuất hiện ở đâu? | `subgraph_match` | [`SubgraphMatch`](algorithm/duong-di-va-cau-truc.md#subgraphmatchjava) |
| Ai giống ai? | `node_similarity`, `fusiform_similarity`, `fastrp` | [`Similarities`](algorithm/duong-di-va-cau-truc.md#similaritiesjava), [`Embedding`](algorithm/giong-nhau.md#embeddingjava) |
| Dữ liệu cho máy học | `random_walk` | [`RandomWalks`](algorithm/duong-di-va-cau-truc.md#randomwalksjava) |

## "Người giống người này" hoạt động ra sao

Đây là phần riêng của dự án, nằm ở `olap/embedding` và `similar`. Gồm hai bước:

**Bước 1, chạy nền một lần.** Mỗi người thành một dãy số ([`Embedding`](algorithm/giong-nhau.md#embeddingjava)), ghép từ ba phần:

| Phần | Nói lên | Lớp tính |
|---|---|---|
| Quan hệ | Quen ai, ở đâu, học đâu | [`FastRp`](algorithm/giong-nhau.md#fastrpjava) |
| Hoạt động | Gọi bao nhiêu, chuyển trung bình bao nhiêu tiền | [`ActivityFeatures`](algorithm/giong-nhau.md#activityfeaturesjava) |
| Thông tin | Tuổi, thu nhập, nghề | [`TypedGraph`](algorithm/giong-nhau.md#typedgraphjava) đọc, [`NumberColumn`](algorithm/giong-nhau.md#numbercolumnjava) và [`CategoryColumn`](algorithm/giong-nhau.md#categorycolumnjava) đổi thành số |

**Bước 2, trả lời ngay khi hỏi.** [`SimilarService`](algorithm/dich-vu.md#similarservicejava) so dãy số của An với dãy số của **mọi** người cùng loại, lấy người điểm cao nhất. Rồi đọc lại đồ thị để giải thích bằng lời: "cùng ở Hà Nội, cùng gọi cho Cúc".

Một ý quan trọng là **đồ của mình**. An có tài khoản, tài khoản chuyển tiền. Không xử lý gì thì An chẳng có giao dịch nào, vì giao dịch là của tài khoản. [`TypedGraph.findOwners`](algorithm/giong-nhau.md#typedgraphfindowners) nhìn dữ liệu để đoán "tài khoản thuộc về người", rồi tính mọi giao dịch đó cho An.

## Muốn thêm một thuật toán

Ví dụ thêm "đếm bạn của bạn", chạy từ một đỉnh:

1. Viết hàm trong một lớp có sẵn của `oltp`, hoặc tạo lớp mới:

   ```java
   @Component
   class FriendsOfFriends implements LocalAlgorithm.Group {
       public Map<String, LocalAlgorithm> algorithms() {
           return Map.of("friendsoffriends", FriendsOfFriends::count);
       }

       private static TraversalResult count(GraphWalker walker, Params params) {
           Object source = params.vertex("source");
           Step step = Step.from(params);
           Set<Object> found = new LinkedHashSet<>();
           for (Object friend : walker.neighbors(source, step, true)) {
               found.addAll(walker.neighbors(friend, step, true));
           }
           found.remove(source);
           return new TraversalResult().vertex(source).with("found", List.copyOf(found));
       }
   }
   ```

   Không phải đăng ký ở đâu. `@Component` làm Spring tìm thấy lớp, [`LocalAlgorithms`](algorithm/may-duyet.md#localalgorithmsjava) tự gom vào bảng tên.

2. Có ô chọn đỉnh mang tên mới thì thêm tên vào `FIELDS` của [`StartVertices`](algorithm/dich-vu.md#startverticesjava).
3. Bên giao diện: thêm một dòng vào `algorithms.js`, và tên hiển thị vào file chữ.
4. Thêm bài kiểm thử vào `LocalAlgorithmsTest` (hoặc `GlobalAlgorithmsTest`) với một đồ thị nhỏ mà bạn tính tay được đáp án.

Thuật toán cả đồ thị thì làm y hệt với [`GlobalAlgorithm`](algorithm/may-toan-do-thi.md#globalalgorithmjava), nhận `AlgorithmRun job` và bắt đầu bằng `InMemoryGraph network = job.load();`.

## Năm cái bẫy

1. **Vòng lặp dài mà quên báo tiến độ.** `job.progress(…)` vừa vẽ thanh tiến độ vừa là chỗ biết người dùng đã bấm hủy. Quên thì bấm hủy không có tác dụng. Bên `oltp`, chỗ tương ứng là `walker.step()`.
2. **Chia việc theo số luồng.** Máy 4 lõi và máy 8 lõi sẽ ra hai kết quả.
3. **Mảng riêng cho mỗi luồng.** Một mảng `double` cho một triệu đỉnh là 8 MB, nhân 16 luồng là 128 MB. Mảng như vậy phải được tính vào phần xin bộ nhớ ở [`AlgorithmRun`](algorithm/may-toan-do-thi.md#algorithmrunjava).
4. **Lời gọi đệ quy.** Đi sâu một triệu đỉnh bằng đệ quy thì tràn ngăn xếp. Xem cách viết bằng vòng lặp ở [`Components.strong`](algorithm/toan-do-thi.md#componentsstrong).
5. **Lấy các dòng kết quả sau khi `AlgorithmRun` đã đóng.** Các dòng được tính lười. Phải dùng hết bên trong `use` của [`GlobalAlgorithms.run`](algorithm/may-toan-do-thi.md#globalalgorithmsrun).

## Kiểm thử

| File | Kiểm gì |
|---|---|
| `algorithm/oltp/LocalAlgorithmsTest` | Từng thuật toán từ vài đỉnh, trên đồ thị nhỏ có đáp án tính tay |
| `algorithm/olap/GlobalAlgorithmsTest` | Từng thuật toán cả đồ thị |
| `algorithm/olap/embedding/…` | Dãy số của các đỉnh |
| `algorithm/application/SimilarVerticesTest` | Tìm người giống nhau và lời giải thích |
| `algorithm/web/CsvCellTest` | Ô CSV không chạy được công thức |
| `AlgorithmApiTest` | Đi qua địa chỉ web thật, có quyền, có lưu kết quả |

## Mã nguồn từng dòng

- [API, dịch vụ và tham số](algorithm/dich-vu.md): 8 file, thư mục `algorithm`, `algorithm/web`, `algorithm/application`, `algorithm/domain`.
- [Thuật toán đi từ vài đỉnh](algorithm/tu-vai-dinh.md): 10 file, thư mục `algorithm/oltp`.
- [Máy đi trên đồ thị](algorithm/may-duyet.md): 8 file, thư mục `algorithm/oltp/engine`.
- [Quan trọng và cộng đồng](algorithm/toan-do-thi.md): 9 file, thư mục `algorithm/olap/centrality`, `algorithm/olap/community`.
- [Đường đi và cấu trúc](algorithm/duong-di-va-cau-truc.md): 8 file, thư mục `algorithm/olap/path`, `algorithm/olap/structure`.
- [Máy chạy toàn đồ thị](algorithm/may-toan-do-thi.md): 11 file, thư mục `algorithm/olap/engine`.
- [Vector và tìm mục giống](algorithm/giong-nhau.md): 12 file, thư mục `algorithm/olap/embedding`, `algorithm/similar`.
