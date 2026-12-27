# Tra tên file và địa chỉ API

## Địa chỉ API

Mở thẻ **Network** của trình duyệt, thấy địa chỉ nào thì tìm ở đây để biết hàm Java nhận nó. Mọi địa chỉ bắt đầu bằng `/api/v1.3`, trong bảng viết gọn là `…`. `{s}` là tên không gian, `{g}` là tên đồ thị.

Có 199 địa chỉ. Cột *Ai gọi được* là nhãn quyền, xem [Từ điển annotation](annotation.md#quyền). Cột *Nhật ký* là tên việc được ghi lại.

### Module `catalog`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| GET | `…/graphspaces` | [`SpaceController.page`](catalog/dich-vu.md#spacecontrollerpage) | `Allow.User` |  |
| POST | `…/graphspaces` | [`SpaceController.create`](catalog/dich-vu.md#spacecontrollercreate) | `Allow.SuperAdmin` | Tạo không gian |
| DELETE | `…/graphspaces/{s}` | [`SpaceController.delete`](catalog/dich-vu.md#spacecontrollerdelete) | `Allow.SuperAdmin` | Xóa không gian |
| GET | `…/graphspaces/{s}` | [`SpaceController.get`](catalog/dich-vu.md#spacecontrollerget) | `Allow.SpaceMember` |  |
| PUT | `…/graphspaces/{s}` | [`SpaceController.update`](catalog/dich-vu.md#spacecontrollerupdate) | `Allow.SpaceAdmin` | Sửa không gian |
| GET | `…/graphspaces/{s}/graphs` | [`GraphController.page`](catalog/dich-vu.md#graphcontrollerpage) | `Allow.SpaceMember` |  |
| DELETE | `…/graphspaces/{s}/graphs/{g}` | [`GraphController.delete`](catalog/dich-vu.md#graphcontrollerdelete) | `Allow.SpaceAdmin` | Xóa đồ thị |
| POST | `…/graphspaces/{s}/graphs/{g}` | [`GraphController.create`](catalog/dich-vu.md#graphcontrollercreate) | `Allow.SpaceAdmin` | Tạo đồ thị |
| PUT | `…/graphspaces/{s}/graphs/{g}` | [`GraphController.rename`](catalog/dich-vu.md#graphcontrollerrename) | `Allow.SpaceAdmin` | Đổi tên đồ thị |
| POST | `…/graphspaces/{s}/graphs/{g}/clear` | [`GraphController.clear`](catalog/dich-vu.md#graphcontrollerclear) | `Allow.SpaceAdmin` | Xóa trắng đồ thị |
| POST | `…/graphspaces/{s}/graphs/{g}/clone` | [`GraphController.copy`](catalog/dich-vu.md#graphcontrollercopy) | `Allow.SpaceAdmin` | Nhân bản đồ thị |
| POST | `…/graphspaces/{s}/graphs/{g}/default` | [`GraphController.makeDefault`](catalog/dich-vu.md#graphcontrollermakedefault) | `Allow.SpaceAdmin` | Đặt đồ thị mặc định |
| GET | `…/graphspaces/{s}/graphs/{g}/get` | [`GraphController.get`](catalog/dich-vu.md#graphcontrollerget) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/graph_read_mode` | [`GraphController.readMode`](catalog/dich-vu.md#graphcontrollerreadmode) | `Allow.GraphReader` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/graph_read_mode` | [`GraphController.readMode`](catalog/dich-vu.md#graphcontrollerreadmode-2) | `Allow.GraphKeeper` | Bật tắt hiện kết quả thuật toán |
| GET | `…/graphspaces/{s}/graphs/{g}/variables` | [`GraphVariableController.all`](catalog/dich-vu.md#graphvariablecontrollerall) | `Allow.GraphReader` |  |
| DELETE | `…/graphspaces/{s}/graphs/{g}/variables/{name}` | [`GraphVariableController.delete`](catalog/dich-vu.md#graphvariablecontrollerdelete) | `Allow.GraphKeeper` | Xóa biến của đồ thị |
| GET | `…/graphspaces/{s}/graphs/{g}/variables/{name}` | [`GraphVariableController.get`](catalog/dich-vu.md#graphvariablecontrollerget) | `Allow.GraphReader` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/variables/{name}` | [`GraphVariableController.put`](catalog/dich-vu.md#graphvariablecontrollerput) | `Allow.GraphKeeper` | Đặt biến của đồ thị |
| GET | `…/graphspaces/{s}/graphs/default` | [`GraphController.defaultGraph`](catalog/dich-vu.md#graphcontrollerdefaultgraph) | `Allow.SpaceMember` |  |
| GET | `…/graphspaces/{s}/graphs/list` | [`GraphController.names`](catalog/dich-vu.md#graphcontrollernames) | `Allow.SpaceMember` |  |
| GET | `…/graphspaces/list` | [`SpaceController.names`](catalog/dich-vu.md#spacecontrollernames) | `Allow.User` |  |

### Module `schema`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| DELETE | `…/graphspaces/{s}/graphs/{g}/schema/edgelabels` | [`EdgeLabelController.removeEdgeLabels`](schema/dich-vu.md#edgelabelcontrollerremoveedgelabels) | `Allow.GraphKeeper` | Xóa loại cạnh |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/edgelabels` | [`EdgeLabelController.edgeLabels`](schema/dich-vu.md#edgelabelcontrolleredgelabels) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/edgelabels` | [`EdgeLabelController.addEdgeLabel`](schema/dich-vu.md#edgelabelcontrolleraddedgelabel) | `Allow.GraphKeeper` | Thêm loại cạnh |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/edgelabels/{name}` | [`EdgeLabelController.edgeLabel`](schema/dich-vu.md#edgelabelcontrolleredgelabel) | `Allow.GraphReader` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/schema/edgelabels/{name}` | [`EdgeLabelController.changeEdgeLabel`](schema/dich-vu.md#edgelabelcontrollerchangeedgelabel) | `Allow.GraphKeeper` | Sửa loại cạnh |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/graphview` | [`SchemaScriptController.picture`](schema/dich-vu.md#schemascriptcontrollerpicture) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/groovy` | [`SchemaScriptController.script`](schema/dich-vu.md#schemascriptcontrollerscript) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/groovy` | [`SchemaScriptController.run`](schema/dich-vu.md#schemascriptcontrollerrun) | `Allow.GraphKeeper` | Chạy câu lệnh schema |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/groovy/export` | [`SchemaScriptController.export`](schema/dich-vu.md#schemascriptcontrollerexport) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/propertyindexes` | [`PropertyIndexController.indexes`](schema/dich-vu.md#propertyindexcontrollerindexes) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/propertyindexes/{name}/rebuild` | [`PropertyIndexController.rebuildIndex`](schema/dich-vu.md#propertyindexcontrollerrebuildindex) | `Allow.GraphKeeper` | Dựng lại chỉ mục |
| DELETE | `…/graphspaces/{s}/graphs/{g}/schema/propertykeys` | [`PropertyKeyController.removePropertyKeys`](schema/dich-vu.md#propertykeycontrollerremovepropertykeys) | `Allow.GraphKeeper` | Xóa thuộc tính |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/propertykeys` | [`PropertyKeyController.propertyKeys`](schema/dich-vu.md#propertykeycontrollerpropertykeys) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/propertykeys` | [`PropertyKeyController.addPropertyKey`](schema/dich-vu.md#propertykeycontrolleraddpropertykey) | `Allow.GraphKeeper` | Thêm thuộc tính |
| PUT | `…/graphspaces/{s}/graphs/{g}/schema/propertykeys/{name}` | [`PropertyKeyController.changePropertyKey`](schema/dich-vu.md#propertykeycontrollerchangepropertykey) | `Allow.GraphKeeper` | Sửa thuộc tính |
| DELETE | `…/graphspaces/{s}/graphs/{g}/schema/propertykeys/{name}/values` | [`PropertyKeyController.clearPropertyKey`](schema/dich-vu.md#propertykeycontrollerclearpropertykey) | `Allow.GraphKeeper` | Xóa trắng thuộc tính |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/propertykeys/check_using` | [`PropertyKeyController.checkPropertyKeys`](schema/dich-vu.md#propertykeycontrollercheckpropertykeys) | `Allow.GraphKeeper` |  |
| DELETE | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels` | [`VertexLabelController.removeVertexLabels`](schema/dich-vu.md#vertexlabelcontrollerremovevertexlabels) | `Allow.GraphKeeper` | Xóa loại đỉnh |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels` | [`VertexLabelController.vertexLabels`](schema/dich-vu.md#vertexlabelcontrollervertexlabels) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels` | [`VertexLabelController.addVertexLabel`](schema/dich-vu.md#vertexlabelcontrolleraddvertexlabel) | `Allow.GraphKeeper` | Thêm loại đỉnh |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels/{name}` | [`VertexLabelController.vertexLabel`](schema/dich-vu.md#vertexlabelcontrollervertexlabel) | `Allow.GraphReader` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels/{name}` | [`VertexLabelController.changeVertexLabel`](schema/dich-vu.md#vertexlabelcontrollerchangevertexlabel) | `Allow.GraphKeeper` | Sửa loại đỉnh |
| GET | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels/{name}/link` | [`VertexLabelController.linkedEdgeLabels`](schema/dich-vu.md#vertexlabelcontrollerlinkededgelabels) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/schema/vertexlabels/check_using` | [`VertexLabelController.checkVertexLabels`](schema/dich-vu.md#vertexlabelcontrollercheckvertexlabels) | `Allow.GraphKeeper` |  |
| GET | `…/graphspaces/{s}/schematemplates` | [`SchemaTemplateController.page`](schema/dich-vu.md#schematemplatecontrollerpage) | `Allow.SpaceMember` |  |
| POST | `…/graphspaces/{s}/schematemplates` | [`SchemaTemplateController.create`](schema/dich-vu.md#schematemplatecontrollercreate) | `Allow.SpaceAdmin` | Tạo mẫu cấu trúc |
| DELETE | `…/graphspaces/{s}/schematemplates/{name}` | [`SchemaTemplateController.delete`](schema/dich-vu.md#schematemplatecontrollerdelete) | `Allow.SpaceAdmin` | Xóa mẫu cấu trúc |
| GET | `…/graphspaces/{s}/schematemplates/{name}` | [`SchemaTemplateController.get`](schema/dich-vu.md#schematemplatecontrollerget) | `Allow.SpaceMember` |  |
| PUT | `…/graphspaces/{s}/schematemplates/{name}` | [`SchemaTemplateController.update`](schema/dich-vu.md#schematemplatecontrollerupdate) | `Allow.SpaceAdmin` | Sửa mẫu cấu trúc |

### Module `graphdata`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| DELETE | `…/graphspaces/{s}/graphs/{g}/edge` | [`EdgeController.remove`](graphdata/dich-vu.md#edgecontrollerremove) | `Allow.GraphReader` | Xóa cạnh |
| GET | `…/graphspaces/{s}/graphs/{g}/edge` | [`EdgeController.edge`](graphdata/dich-vu.md#edgecontrolleredge) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/edge` | [`EdgeController.add`](graphdata/dich-vu.md#edgecontrolleradd) | `Allow.GraphReader` | Thêm cạnh |
| PUT | `…/graphspaces/{s}/graphs/{g}/edge` | [`EdgeController.update`](graphdata/dich-vu.md#edgecontrollerupdate) | `Allow.GraphReader` | Sửa cạnh |
| GET | `…/graphspaces/{s}/graphs/{g}/edgelabel/{label}` | [`EdgeController.fields`](graphdata/dich-vu.md#edgecontrollerfields) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/gremlin-query` | [`StatisticsController.totals`](graphdata/dich-vu.md#statisticscontrollertotals) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/import` | [`GraphFileController.add`](graphdata/dich-vu.md#graphfilecontrolleradd) | `Allow.GraphReader` | Nhập đỉnh và cạnh từ file |
| GET | `…/graphspaces/{s}/graphs/{g}/statistics` | [`StatisticsController.statistics`](graphdata/dich-vu.md#statisticscontrollerstatistics) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/statistics` | [`StatisticsController.refresh`](graphdata/dich-vu.md#statisticscontrollerrefresh) | `Allow.GraphReader` |  |
| DELETE | `…/graphspaces/{s}/graphs/{g}/vertex` | [`VertexController.remove`](graphdata/dich-vu.md#vertexcontrollerremove) | `Allow.GraphReader` | Xóa đỉnh |
| GET | `…/graphspaces/{s}/graphs/{g}/vertex` | [`VertexController.vertex`](graphdata/dich-vu.md#vertexcontrollervertex) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/vertex` | [`VertexController.add`](graphdata/dich-vu.md#vertexcontrolleradd) | `Allow.GraphReader` | Thêm đỉnh |
| PUT | `…/graphspaces/{s}/graphs/{g}/vertex` | [`VertexController.update`](graphdata/dich-vu.md#vertexcontrollerupdate) | `Allow.GraphReader` | Sửa đỉnh |
| GET | `…/graphspaces/{s}/graphs/{g}/vertexlabel/{label}` | [`VertexController.fields`](graphdata/dich-vu.md#vertexcontrollerfields) | `Allow.GraphReader` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/vertices/olap` | [`VertexController.writeOlap`](graphdata/dich-vu.md#vertexcontrollerwriteolap) | `Allow.GraphReader` | Ghi kết quả tính toán |

### Module `task`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| DELETE | `…/graphspaces/{s}/graphs/{g}/async-tasks` | [`TaskController.delete`](task/tac-vu.md#taskcontrollerdelete) | `Allow.GraphReader` | Xóa tác vụ |
| GET | `…/graphspaces/{s}/graphs/{g}/async-tasks` | [`TaskController.page`](task/tac-vu.md#taskcontrollerpage) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/async-tasks/{id}` | [`TaskController.get`](task/tac-vu.md#taskcontrollerget) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/async-tasks/cancel/{id}` | [`TaskController.cancel`](task/tac-vu.md#taskcontrollercancel) | `Allow.GraphReader` | Hủy tác vụ |
| GET | `…/graphspaces/{s}/graphs/{g}/async-tasks/ids` | [`TaskController.some`](task/tac-vu.md#taskcontrollersome) | `Allow.GraphReader` |  |

### Module `query`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| POST | `…/graphspaces/{s}/graphs/{g}/cypher` | [`QueryController.cypher`](query/hop-dong.md#querycontrollercypher) | `Allow.GraphRunner` | Chạy Cypher", often = true |
| POST | `…/graphspaces/{s}/graphs/{g}/cypher/async-task` | [`QueryController.cypherTask`](query/hop-dong.md#querycontrollercyphertask) | `Allow.GraphRunner` | Chạy Cypher ở nền |
| POST | `…/graphspaces/{s}/graphs/{g}/cypher/explain` | [`QueryController.explain`](query/hop-dong.md#querycontrollerexplain) | `Allow.GraphRunner` | Xem cách chạy câu Cypher", often = true |
| GET | `…/graphspaces/{s}/graphs/{g}/execute-histories` | [`QueryController.history`](query/hop-dong.md#querycontrollerhistory) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/gremlin-collections` | [`SavedQueryController.page`](query/hop-dong.md#savedquerycontrollerpage) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/gremlin-collections` | [`SavedQueryController.create`](query/hop-dong.md#savedquerycontrollercreate) | `Allow.GraphReader` | Lưu câu hay dùng |
| DELETE | `…/graphspaces/{s}/graphs/{g}/gremlin-collections/{id}` | [`SavedQueryController.delete`](query/hop-dong.md#savedquerycontrollerdelete) | `Allow.GraphReader` | Xóa câu đã lưu |
| PUT | `…/graphspaces/{s}/graphs/{g}/gremlin-collections/{id}` | [`SavedQueryController.update`](query/hop-dong.md#savedquerycontrollerupdate) | `Allow.GraphReader` | Sửa câu đã lưu |
| POST | `…/graphspaces/{s}/graphs/{g}/gremlin-query` | [`QueryController.gremlin`](query/hop-dong.md#querycontrollergremlin) | `Allow.GraphRunner` | Chạy Gremlin", often = true |
| PUT | `…/graphspaces/{s}/graphs/{g}/gremlin-query` | [`ExploreController.expand`](query/hop-dong.md#explorecontrollerexpand) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/gremlin-query/async-task` | [`QueryController.gremlinTask`](query/hop-dong.md#querycontrollergremlintask) | `Allow.GraphRunner` | Chạy Gremlin ở nền |
| GET | `…/graphspaces/{s}/graphs/{g}/preview` | [`ExploreController.preview`](query/hop-dong.md#explorecontrollerpreview) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/search` | [`ExploreController.search`](query/hop-dong.md#explorecontrollersearch) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/surroundings` | [`ExploreController.surroundings`](query/hop-dong.md#explorecontrollersurroundings) | `Allow.GraphReader` |  |

### Module `algorithm`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| GET | `…/graphspaces/{s}/graphs/{g}/algorithms/olap` | [`AlgorithmController.runs`](algorithm/dich-vu.md#algorithmcontrollerruns) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/algorithms/olap/{algorithm}` | [`AlgorithmController.submit`](algorithm/dich-vu.md#algorithmcontrollersubmit) | `Allow.GraphRunner` | Chạy thuật toán ở nền |
| GET | `…/graphspaces/{s}/graphs/{g}/algorithms/olap/{id}` | [`AlgorithmController.run`](algorithm/dich-vu.md#algorithmcontrollerrun-2) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/algorithms/olap/{id}/csv` | [`AlgorithmController.csv`](algorithm/dich-vu.md#algorithmcontrollercsv) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/algorithms/olap/{id}/rows` | [`AlgorithmController.rows`](algorithm/dich-vu.md#algorithmcontrollerrows) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/algorithms/oltp/{algorithm}` | [`AlgorithmController.run`](algorithm/dich-vu.md#algorithmcontrollerrun) | `Allow.GraphRunner` | Chạy thuật toán", often = true |
| GET | `…/graphspaces/{s}/graphs/{g}/algorithms/similar` | [`SimilarController.find`](algorithm/dich-vu.md#similarcontrollerfind) | `Allow.GraphReader` |  |

### Module `ingest`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| GET | `…/graphspaces/{s}/datasources` | [`DatasourceController.page`](ingest/nguon-khai-bao.md#datasourcecontrollerpage) | `Allow.SpaceWriter` |  |
| POST | `…/graphspaces/{s}/datasources` | [`DatasourceController.create`](ingest/nguon-khai-bao.md#datasourcecontrollercreate) | `Allow.SpaceWriter` | Tạo nguồn dữ liệu |
| DELETE | `…/graphspaces/{s}/datasources/{id}` | [`DatasourceController.delete`](ingest/nguon-khai-bao.md#datasourcecontrollerdelete) | `Allow.SpaceWriter` | Xóa nguồn dữ liệu |
| PUT | `…/graphspaces/{s}/datasources/{id}` | [`DatasourceController.update`](ingest/nguon-khai-bao.md#datasourcecontrollerupdate) | `Allow.SpaceWriter` | Sửa nguồn dữ liệu |
| GET | `…/graphspaces/{s}/datasources/{id}/preview` | [`DatasourceController.preview`](ingest/nguon-khai-bao.md#datasourcecontrollerpreview) | `Allow.SpaceWriter` |  |
| POST | `…/graphspaces/{s}/datasources/files` | [`DatasourceController.upload`](ingest/nguon-khai-bao.md#datasourcecontrollerupload) | `Allow.SpaceWriter` | Tải lên file dữ liệu |
| POST | `…/graphspaces/{s}/datasources/files/tables` | [`DatasourceController.uploadTables`](ingest/nguon-khai-bao.md#datasourcecontrolleruploadtables) | `Allow.SpaceWriter` | Tải lên bộ file dữ liệu |
| POST | `…/graphspaces/{s}/datasources/preview` | [`DatasourceController.preview`](ingest/nguon-khai-bao.md#datasourcecontrollerpreview-2) | `Allow.SpaceWriter` | Thử nối tới nguồn dữ liệu |
| POST | `…/graphspaces/{s}/datasources/tables` | [`DatasourceController.tables`](ingest/nguon-khai-bao.md#datasourcecontrollertables) | `Allow.SpaceWriter` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/changes` | [`ChangeController.get`](ingest/ra-ngoai.md#changecontrollerget) | `Allow.SpaceAdmin` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/changes` | [`ChangeController.change`](ingest/ra-ngoai.md#changecontrollerchange) | `Allow.SpaceAdmin` | Đổi việc gửi thay đổi ra Kafka |
| GET | `…/graphspaces/{s}/graphs/{g}/export` | [`ExportController.export`](ingest/ra-ngoai.md#exportcontrollerexport) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/imports` | [`ImportController.page`](ingest/viec-nhap.md#importcontrollerpage) | `Allow.GraphWriter` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/imports` | [`ImportController.create`](ingest/viec-nhap.md#importcontrollercreate) | `Allow.GraphWriter` | Tạo việc nhập dữ liệu |
| DELETE | `…/graphspaces/{s}/graphs/{g}/imports/{id}` | [`ImportController.delete`](ingest/viec-nhap.md#importcontrollerdelete) | `Allow.GraphWriter` | Xóa việc nhập dữ liệu |
| GET | `…/graphspaces/{s}/graphs/{g}/imports/{id}` | [`ImportController.get`](ingest/viec-nhap.md#importcontrollerget) | `Allow.GraphWriter` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/imports/{id}` | [`ImportController.update`](ingest/viec-nhap.md#importcontrollerupdate) | `Allow.GraphWriter` | Sửa việc nhập dữ liệu |
| POST | `…/graphspaces/{s}/graphs/{g}/imports/{id}/run` | [`ImportController.run`](ingest/viec-nhap.md#importcontrollerrun) | `Allow.GraphWriter` | Chạy việc nhập dữ liệu |
| GET | `…/graphspaces/{s}/graphs/{g}/imports/{id}/runs` | [`ImportController.runs`](ingest/viec-nhap.md#importcontrollerruns) | `Allow.GraphWriter` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/imports/{id}/runs/{run}/errors` | [`ImportController.errors`](ingest/viec-nhap.md#importcontrollererrors) | `Allow.GraphWriter` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/imports/{id}/runs/{run}/errors/file` | [`ImportController.errorFile`](ingest/viec-nhap.md#importcontrollererrorfile) | `Allow.GraphWriter` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/imports/{id}/stop` | [`ImportController.stop`](ingest/viec-nhap.md#importcontrollerstop) | `Allow.GraphWriter` | Dừng việc nhập dữ liệu |
| POST | `…/graphspaces/{s}/graphs/{g}/imports/database` | [`DatabaseImportController.build`](ingest/tu-bang.md#databaseimportcontrollerbuild) | `Allow.GraphKeeper` | Dựng đồ thị từ cơ sở dữ liệu |
| POST | `…/graphspaces/{s}/graphs/{g}/imports/database/plan` | [`DatabaseImportController.propose`](ingest/tu-bang.md#databaseimportcontrollerpropose) | `Allow.GraphKeeper` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/imports/files` | [`FileImportController.build`](ingest/tu-bang.md#fileimportcontrollerbuild) | `Allow.GraphKeeper` | Dựng đồ thị từ bộ file |
| POST | `…/graphspaces/{s}/graphs/{g}/imports/files/plan` | [`FileImportController.propose`](ingest/tu-bang.md#fileimportcontrollerpropose) | `Allow.GraphKeeper` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/sample` | [`SampleController.load`](ingest/ra-ngoai.md#samplecontrollerload) | `Allow.GraphKeeper` | Nạp dữ liệu mẫu |

### Module `ai`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| GET | `…/graphspaces/{s}/graphs/{g}/ai-status` | [`AiStatusController.status`](ai/cai-dat.md#aistatuscontrollerstatus) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/answers` | [`AnswerController.answer`](ai/tra-loi.md#answercontrolleranswer) | `Allow.GraphRunner` | Hỏi đáp bằng AI |
| POST | `…/graphspaces/{s}/graphs/{g}/answers/stream` | [`AnswerController.stream`](ai/tra-loi.md#answercontrollerstream) | `Allow.GraphRunner` | Hỏi đáp bằng AI |
| GET | `…/graphspaces/{s}/graphs/{g}/documents` | [`DocumentController.page`](ai/tai-lieu.md#documentcontrollerpage) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/documents` | [`DocumentController.add`](ai/tai-lieu.md#documentcontrolleradd) | `Allow.GraphWriter` | Tải lên tài liệu |
| DELETE | `…/graphspaces/{s}/graphs/{g}/documents/{id}` | [`DocumentController.delete`](ai/tai-lieu.md#documentcontrollerdelete) | `Allow.GraphWriter` | Xóa tài liệu |
| GET | `…/graphspaces/{s}/graphs/{g}/documents/{id}/chunks` | [`DocumentController.chunks`](ai/tai-lieu.md#documentcontrollerchunks) | `Allow.GraphReader` |  |
| GET | `…/graphspaces/{s}/graphs/{g}/documents/search` | [`DocumentController.search`](ai/tai-lieu.md#documentcontrollersearch) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/documents/vectors` | [`DocumentController.embed`](ai/tai-lieu.md#documentcontrollerembed) | `Allow.GraphWriter` | Tính vector cho tài liệu |
| GET | `…/graphspaces/{s}/graphs/{g}/proposals` | [`ProposalController.page`](ai/rut-trich.md#proposalcontrollerpage) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/proposals` | [`ProposalController.create`](ai/rut-trich.md#proposalcontrollercreate) | `Allow.GraphWriter` | Nhờ AI dựng đồ thị từ văn bản |
| DELETE | `…/graphspaces/{s}/graphs/{g}/proposals/{id}` | [`ProposalController.delete`](ai/rut-trich.md#proposalcontrollerdelete) | `Allow.GraphWriter` | Xóa đề xuất của AI |
| GET | `…/graphspaces/{s}/graphs/{g}/proposals/{id}` | [`ProposalController.get`](ai/rut-trich.md#proposalcontrollerget) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/proposals/{id}/decisions` | [`ProposalController.decide`](ai/rut-trich.md#proposalcontrollerdecide) | `Allow.GraphWriter` | Duyệt đề xuất của AI |
| PUT | `…/graphspaces/{s}/graphs/{g}/proposals/{id}/items/{item}` | [`ProposalController.edit`](ai/rut-trich.md#proposalcontrolleredit) | `Allow.GraphWriter` | Sửa đề xuất của AI |
| POST | `…/graphspaces/{s}/graphs/{g}/proposals/{id}/resume` | [`ProposalController.resume`](ai/rut-trich.md#proposalcontrollerresume) | `Allow.GraphWriter` | Đọc tiếp văn bản bằng AI |
| POST | `…/graphspaces/{s}/graphs/{g}/proposals/schema` | [`ProposalController.suggest`](ai/rut-trich.md#proposalcontrollersuggest) | `Allow.GraphKeeper` | Nhờ AI gợi ý cấu trúc |
| POST | `…/graphspaces/{s}/graphs/{g}/text2gql` | [`AskController.write`](ai/viet-cau.md#askcontrollerwrite) | `Allow.GraphRunner` | Nhờ AI viết câu truy vấn |
| GET | `…/graphspaces/{s}/graphs/{g}/text2gql/config` | [`AskController.config`](ai/viet-cau.md#askcontrollerconfig) | `Allow.GraphReader` |  |
| POST | `…/graphspaces/{s}/graphs/{g}/text2gql/stream` | [`AskController.stream`](ai/viet-cau.md#askcontrollerstream) | `Allow.GraphRunner` | Nhờ AI viết câu truy vấn |
| GET | `…/settings/ai` | [`AiSettingController.get`](ai/cai-dat.md#aisettingcontrollerget) | `Allow.SuperAdmin` |  |
| PUT | `…/settings/ai/mcp` | [`AiSettingController.mcp`](ai/cai-dat.md#aisettingcontrollermcp) | `Allow.SuperAdmin` | Bật tắt máy chủ MCP |
| DELETE | `…/settings/ai/models/{purpose}` | [`AiSettingController.delete`](ai/cai-dat.md#aisettingcontrollerdelete) | `Allow.SuperAdmin` | Bỏ mô hình AI |
| PUT | `…/settings/ai/models/{purpose}` | [`AiSettingController.save`](ai/cai-dat.md#aisettingcontrollersave) | `Allow.SuperAdmin` | Đổi mô hình AI |
| POST | `…/settings/ai/models/{purpose}/test` | [`AiSettingController.test`](ai/cai-dat.md#aisettingcontrollertest) | `Allow.SuperAdmin` | Thử mô hình AI |
| PUT | `…/settings/ai/prompts/{prompt}` | [`AiSettingController.prompt`](ai/cai-dat.md#aisettingcontrollerprompt) | `Allow.SuperAdmin` | Sửa lời dặn cho AI |

### Module `auth`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| GET | `…/auth/addresses` | [`AddressController.list`](auth/api-va-bao-ve.md#addresscontrollerlist) | `Allow.SuperAdmin` |  |
| POST | `…/auth/addresses` | [`AddressController.add`](auth/api-va-bao-ve.md#addresscontrolleradd) | `Allow.SuperAdmin` | Thêm địa chỉ mạng được phép |
| DELETE | `…/auth/addresses/{id}` | [`AddressController.remove`](auth/api-va-bao-ve.md#addresscontrollerremove) | `Allow.SuperAdmin` | Bỏ địa chỉ mạng được phép |
| GET | `…/auth/context` | [`LoginController.context`](auth/api-va-bao-ve.md#logincontrollercontext) | `Allow.User` |  |
| POST | `…/auth/login` | [`LoginController.login`](auth/api-va-bao-ve.md#logincontrollerlogin) | `Allow.Anyone` | Đăng nhập |
| GET | `…/auth/logout` | [`LoginController.logout`](auth/api-va-bao-ve.md#logincontrollerlogout) | `Allow.Anyone` |  |
| DELETE | `…/auth/oidc/link` | [`LinkController.unlink`](auth/api-va-bao-ve.md#linkcontrollerunlink) | `Allow.SignedIn` | Bỏ nối tài khoản công ty |
| GET | `…/auth/oidc/link` | [`LinkController.link`](auth/api-va-bao-ve.md#linkcontrollerlink) | `Allow.SignedIn` |  |
| GET | `…/auth/session` | [`LoginController.session`](auth/api-va-bao-ve.md#logincontrollersession) | `Allow.SignedIn` |  |
| PUT | `…/auth/session` | [`LoginController.changeSession`](auth/api-va-bao-ve.md#logincontrollerchangesession) | `Allow.SignedIn` | Đổi thời gian hết phiên |
| GET | `…/auth/status` | [`LoginController.status`](auth/api-va-bao-ve.md#logincontrollerstatus) | `Allow.Anyone` |  |
| GET | `…/auth/tokens` | [`TokenController.list`](auth/api-va-bao-ve.md#tokencontrollerlist) | `Allow.SignedIn` |  |
| POST | `…/auth/tokens` | [`TokenController.create`](auth/api-va-bao-ve.md#tokencontrollercreate) | `Allow.SignedIn` | Tạo API token |
| DELETE | `…/auth/tokens/{id}` | [`TokenController.delete`](auth/api-va-bao-ve.md#tokencontrollerdelete) | `Allow.SignedIn` | Xóa API token |
| GET | `…/auth/users` | [`AccountController.page`](auth/api-va-bao-ve.md#accountcontrollerpage) | `Allow.SuperAdmin` |  |
| POST | `…/auth/users` | [`AccountController.create`](auth/api-va-bao-ve.md#accountcontrollercreate) | `Allow.SuperAdmin` | Tạo tài khoản |
| DELETE | `…/auth/users/{username}` | [`AccountController.delete`](auth/api-va-bao-ve.md#accountcontrollerdelete) | `Allow.SuperAdmin` | Xóa tài khoản |
| PUT | `…/auth/users/{username}` | [`AccountController.update`](auth/api-va-bao-ve.md#accountcontrollerupdate) | `Allow.SuperAdmin` | Sửa tài khoản |
| POST | `…/auth/users/batch` | [`AccountController.createMany`](auth/api-va-bao-ve.md#accountcontrollercreatemany) | `Allow.SuperAdmin` | Tạo nhiều tài khoản |
| GET | `…/auth/users/getpersonal` | [`ProfileController.mine`](auth/api-va-bao-ve.md#profilecontrollermine) | `Allow.User` |  |
| PUT | `…/auth/users/personal` | [`ProfileController.change`](auth/api-va-bao-ve.md#profilecontrollerchange) | `Allow.SignedIn` | Sửa hồ sơ của mình |
| POST | `…/auth/users/updatepwd` | [`ProfileController.changePassword`](auth/api-va-bao-ve.md#profilecontrollerchangepassword) | `Allow.SignedIn` | Đổi mật khẩu của mình |
| GET | `…/graphspaces/{s}/auth/candidates` | [`MemberController.candidates`](auth/api-va-bao-ve.md#membercontrollercandidates) | `Allow.SpaceAdmin` |  |
| GET | `…/graphspaces/{s}/auth/members` | [`MemberController.members`](auth/api-va-bao-ve.md#membercontrollermembers) | `Allow.SpaceAdmin` |  |
| DELETE | `…/graphspaces/{s}/auth/members/{username}` | [`MemberController.remove`](auth/api-va-bao-ve.md#membercontrollerremove) | `Allow.SpaceAdmin` | Bỏ thành viên khỏi không gian |
| PUT | `…/graphspaces/{s}/auth/members/{username}` | [`MemberController.save`](auth/api-va-bao-ve.md#membercontrollersave) | `Allow.SpaceAdmin` | Đổi quyền của thành viên |
| GET | `…/graphspaces/{s}/auth/roles` | [`RoleController.list`](auth/api-va-bao-ve.md#rolecontrollerlist) | `Allow.SpaceAdmin` |  |
| POST | `…/graphspaces/{s}/auth/roles` | [`RoleController.add`](auth/api-va-bao-ve.md#rolecontrolleradd) | `Allow.SpaceAdmin` | Tạo vai trò |
| DELETE | `…/graphspaces/{s}/auth/roles/{id}` | [`RoleController.remove`](auth/api-va-bao-ve.md#rolecontrollerremove) | `Allow.SpaceAdmin` | Xóa vai trò |
| PUT | `…/graphspaces/{s}/auth/roles/{id}` | [`RoleController.change`](auth/api-va-bao-ve.md#rolecontrollerchange) | `Allow.SpaceAdmin` | Sửa vai trò |

### Module `operations`

| Cách gọi | Địa chỉ | Hàm nhận | Ai gọi được | Nhật ký |
|---|---|---|---|---|
| GET | `…/config` | [`ConfigController.config`](operations/dung-chung.md#configcontrollerconfig) | `Allow.Anyone` |  |
| GET | `…/graphspaces/{s}/backups` | [`BackupController.page`](operations/sao-luu.md#backupcontrollerpage) | `Allow.SpaceAdmin` |  |
| POST | `…/graphspaces/{s}/backups` | [`BackupController.upload`](operations/sao-luu.md#backupcontrollerupload) | `Allow.SuperAdmin` | Tải lên bản sao lưu |
| DELETE | `…/graphspaces/{s}/backups/{id}` | [`BackupController.delete`](operations/sao-luu.md#backupcontrollerdelete) | `Allow.SpaceAdmin` | Xóa bản sao lưu |
| GET | `…/graphspaces/{s}/backups/{id}/file` | [`BackupController.download`](operations/sao-luu.md#backupcontrollerdownload) | `Allow.SpaceAdmin` |  |
| POST | `…/graphspaces/{s}/backups/{id}/restore` | [`BackupController.restore`](operations/sao-luu.md#backupcontrollerrestore) | `Allow.SpaceAdmin` | Khôi phục đồ thị |
| DELETE | `…/graphspaces/{s}/graphs/{g}/backup-plan` | [`BackupController.deletePlan`](operations/sao-luu.md#backupcontrollerdeleteplan) | `Allow.SpaceAdmin` | Bỏ lịch sao lưu |
| GET | `…/graphspaces/{s}/graphs/{g}/backup-plan` | [`BackupController.plan`](operations/sao-luu.md#backupcontrollerplan) | `Allow.SpaceAdmin` |  |
| PUT | `…/graphspaces/{s}/graphs/{g}/backup-plan` | [`BackupController.plan`](operations/sao-luu.md#backupcontrollerplan-2) | `Allow.SpaceAdmin` | Đặt lịch sao lưu |
| POST | `…/graphspaces/{s}/graphs/{g}/backups` | [`BackupController.create`](operations/sao-luu.md#backupcontrollercreate) | `Allow.SpaceAdmin` | Sao lưu đồ thị |
| POST | `…/graphspaces/{s}/graphs/{g}/compact` | [`BackupController.compact`](operations/sao-luu.md#backupcontrollercompact) | `Allow.SpaceAdmin` | Dọn kho dữ liệu |
| GET | `…/operations/audit` | [`AuditController.page`](operations/nhat-ky.md#auditcontrollerpage) | `Allow.SuperAdmin` |  |
| GET | `…/operations/audit/actions` | [`AuditController.actions`](operations/nhat-ky.md#auditcontrolleractions) | `Allow.SuperAdmin` |  |
| GET | `…/operations/graphs` | [`MonitorController.graphs`](operations/theo-doi.md#monitorcontrollergraphs) | `Allow.SuperAdmin` |  |
| GET | `…/operations/overview` | [`MonitorController.overview`](operations/theo-doi.md#monitorcontrolleroverview) | `Allow.SuperAdmin` |  |
| GET | `…/operations/queries/costly` | [`MonitorController.costlyQueries`](operations/theo-doi.md#monitorcontrollercostlyqueries) | `Allow.SuperAdmin` |  |
| GET | `…/operations/running` | [`MonitorController.running`](operations/theo-doi.md#monitorcontrollerrunning) | `Allow.SuperAdmin` |  |
| DELETE | `…/operations/running/{id}` | [`MonitorController.stop`](operations/theo-doi.md#monitorcontrollerstop) | `Allow.SuperAdmin` | Dừng câu đang chạy |
| GET | `…/operations/servers` | [`ServerController.list`](operations/theo-doi.md#servercontrollerlist) | `Allow.SuperAdmin` |  |
| POST | `…/operations/servers` | [`ServerController.add`](operations/theo-doi.md#servercontrolleradd) | `Allow.SuperAdmin` | Thêm máy chủ vào cụm |
| DELETE | `…/operations/servers/{id}` | [`ServerController.remove`](operations/theo-doi.md#servercontrollerremove) | `Allow.SuperAdmin` | Bỏ máy chủ khỏi cụm |
| POST | `…/operations/servers/{id}/lead` | [`ServerController.handOver`](operations/theo-doi.md#servercontrollerhandover) | `Allow.SuperAdmin` | Đổi máy chính |
| GET | `…/operations/tasks` | [`MonitorController.tasks`](operations/theo-doi.md#monitorcontrollertasks) | `Allow.SuperAdmin` |  |
| GET | `…/operations/tasks/failed` | [`MonitorController.failedTasks`](operations/theo-doi.md#monitorcontrollerfailedtasks) | `Allow.SuperAdmin` |  |

## Mọi file Java, xếp theo tên

Bấm vào tên để mở phần giải thích từng dòng.

### A

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Access`](auth/hop-dong.md#accessjava) | `auth/model` | Một người được làm gì trên một đồ thị: gộp của mọi vai trò họ có. |
| [`AccessFilter`](auth/api-va-bao-ve.md#accessfilterjava) | `auth/security` | Đứng trước mọi địa chỉ: chặn mạng lạ, nhận API token hoặc JWT gửi kèm yêu cầu, và bỏ phiên của tài khoản đã bị khóa, bị xóa hoặc đổi mật khẩu. |
| [`AccessPath`](query/ke-hoach.md#accesspathjava) | `query/cypher/plan` | Một cách tìm trong kho (Access Path): ra khoảng bao nhiêu, tốn chừng nào. |
| [`AccessPathEstimator`](query/ke-hoach.md#accesspathestimatorjava) | `query/cypher/plan` | Ước lượng việc tìm trong kho theo loại và theo những điều kiện mà chỉ mục có thể giúp. |
| [`Account`](auth/luat-va-bang.md#accountjava) | `auth/domain` | Một tài khoản, đúng như một dòng của bảng `account`. |
| [`AccountController`](auth/api-va-bao-ve.md#accountcontrollerjava) | `auth/web` | Quản trị hệ thống quản lý các tài khoản. |
| [`AccountDeleted`](auth/hop-dong.md#accountdeletedjava) | `auth/event` | Một tài khoản vừa bị xóa, trong cùng giao dịch. |
| [`AccountRepository`](auth/luat-va-bang.md#accountrepositoryjava) | `auth/persistence` | Các tài khoản, cùng câu khóa dòng để hai người không cùng lúc bỏ quản trị hệ thống cuối cùng. |
| [`AccountService`](auth/dich-vu.md#accountservicejava) | `auth/application` | Các việc với tài khoản: tạo, sửa, khóa, đổi mật khẩu, và tìm tài khoản cho Spring Security lúc đăng nhập. |
| [`AccountViews`](auth/api-va-bao-ve.md#accountviewsjava) | `auth/web` | Một tài khoản dưới dạng trả về cho giao diện. |
| [`ActivityFeatures`](algorithm/giong-nhau.md#activityfeaturesjava) | `algorithm/olap/embedding` | Mỗi đỉnh hoạt động nhiều ít ra sao: với từng loại quan hệ, nó có bao nhiêu cạnh và số ghi trên cạnh trung bình là bao nhiêu. |
| [`AddressController`](auth/api-va-bao-ve.md#addresscontrollerjava) | `auth/web` | Quản trị hệ thống quản lý các địa chỉ mạng được phép vào. |
| [`AddressService`](auth/dich-vu.md#addressservicejava) | `auth/application` | Những địa chỉ mạng được phép gọi máy chủ. |
| [`AdjacencyArray`](algorithm/may-toan-do-thi.md#adjacencyarrayjava) | `algorithm/olap/engine` | Hàng xóm của mọi đỉnh trong một mảng duy nhất (Compressed Sparse Row): hàng xóm của đỉnh `v` nằm liền nhau trong `to`, từ `start[v]` tới ngay trước `start[v + 1]`. |
| [`AdjacencyReader`](graphdata/doc.md#adjacencyreaderjava) | `graphdata/read` | Đọc các cạnh quanh một đỉnh. |
| [`AggregateCalls`](query/cu-phap.md#aggregatecallsjava) | `query/cypher/check` | Nhận ra những chỗ gọi hàm gộp, tức là hàm lấy nhiều dòng để ra một giá trị, trong một biểu thức. |
| [`AggregateTotal`](query/chay.md#aggregatetotaljava) | `query/cypher/operator` | Kết quả đang cộng dồn của một hàm gộp trong một nhóm. |
| [`Aggregation`](query/chay.md#aggregationjava) | `query/cypher/operator` | WITH và RETURN có hàm gộp: các dòng giống nhau ở mọi cột không gộp thì vào chung một nhóm, mỗi nhóm cho ra một dòng. |
| [`AiGateway`](ai/cai-dat.md#aigatewayjava) | `ai/gateway/integration` | Chỗ duy nhất của chương trình gọi ra dịch vụ AI, nên việc canh "chưa bật thì không gửi gì" chỉ phải làm ở đây. |
| [`AiOption`](ai/cai-dat.md#aioptionjava) | `ai/gateway/domain` | Một lựa chọn quản trị viên đã đổi so với mặc định. |
| [`AiOptionRepository`](ai/cai-dat.md#aioptionrepositoryjava) | `ai/gateway/persistence` | Các lựa chọn chung về AI, mỗi dòng là một tên và một giá trị. |
| [`AiOptions`](ai/cai-dat.md#aioptionsjava) | `ai/gateway/application` | Lời dặn cho mô hình, và việc có mở cửa cho trợ lý AI bên ngoài hay không. |
| [`AiSettingController`](ai/cai-dat.md#aisettingcontrollerjava) | `ai/gateway/web` | Cấu hình AI của cả máy chủ. |
| [`AiStatusController`](ai/cai-dat.md#aistatuscontrollerjava) | `ai/web` | Người này dùng được phần AI nào trên đồ thị này, để giao diện không bày ra nút bấm vào là lỗi. |
| [`AlgorithmController`](algorithm/dich-vu.md#algorithmcontrollerjava) | `algorithm/web` | Địa chỉ `oltp` và `olap` lấy theo HugeGraph. |
| [`AlgorithmMemory`](algorithm/may-toan-do-thi.md#algorithmmemoryjava) | `algorithm/olap/engine` | Phần bộ nhớ dành cho các thuật toán. |
| [`AlgorithmOutcome`](algorithm/may-toan-do-thi.md#algorithmoutcomejava) | `algorithm/olap/engine` | Kết quả của một thuật toán trên toàn đồ thị. |
| [`AlgorithmParameters`](algorithm/dich-vu.md#algorithmparametersjava) | `algorithm/domain` | Tham số của một lần chạy. |
| [`AlgorithmResults`](graphdata/hop-dong.md#algorithmresultsjava) | `graphdata/api` | Kết quả của thuật toán chạy cả đồ thị, cất cùng chỗ với đồ thị. |
| [`AlgorithmRun`](algorithm/may-toan-do-thi.md#algorithmrunjava) | `algorithm/olap/engine` | Một lần chạy thuật toán trên toàn đồ thị: tham số, đồ thị đã nạp, và cách chia việc cho nhiều luồng. |
| [`AlgorithmService`](algorithm/dich-vu.md#algorithmservicejava) | `algorithm/application` | Chạy thuật toán và xem kết quả. |
| [`AlgorithmTask`](algorithm/dich-vu.md#algorithmtaskjava) | `algorithm/application` | Chạy một thuật toán trên toàn đồ thị rồi lưu kết quả dưới số hiệu của tác vụ. |
| [`Allow`](auth/hop-dong.md#allowjava) | `auth/api` | Ai gọi được một địa chỉ API. |
| [`AllowedAddress`](auth/luat-va-bang.md#allowedaddressjava) | `auth/domain` | Một địa chỉ mạng được phép vào, kèm ghi chú. |
| [`AllowedAddressRepository`](auth/luat-va-bang.md#allowedaddressrepositoryjava) | `auth/persistence` | Các địa chỉ máy được phép gọi vào, khi hệ thống bật danh sách này. |
| [`AllowedHosts`](ingest/noi-nguon.md#allowedhostsjava) | `ingest/connector` | Những máy chủ mà nguồn dữ liệu được nối tới, do người chạy máy chủ này khai báo. |
| [`AllRows`](query/chay.md#allrowsjava) | `query/cypher/operator` | Giữ lại cho tới khi đủ mọi dòng, làm một việc với tất cả, rồi mới đưa đi tiếp. |
| [`AnswerController`](ai/tra-loi.md#answercontrollerjava) | `ai/answer/web` | Hỏi đáp dựa trên đồ thị và tài liệu. |
| [`AnswerService`](ai/tra-loi.md#answerservicejava) | `ai/answer/application` | Hỏi đáp dựa trên đồ thị (GraphRAG): tìm trước những gì liên quan tới câu hỏi rồi mới nhờ mô hình trả lời, để câu trả lời dựa trên dữ liệu thật và chỉ ra được lấy từ đâu. |
| [`AnswerSource`](ai/tra-loi.md#answersourcejava) | `ai/answer/domain` | Một nguồn để trả lời câu hỏi. |
| [`ApiDocs`](operations/dung-chung.md#apidocsjava) | `operations/web` | Tài liệu API theo chuẩn OpenAPI, cho người viết chương trình gọi tới máy chủ này. |
| [`ApiErrors`](web/http.md#apierrorsjava) | `web/config` | Đổi lỗi thành câu trả lời. |
| [`ApiPaths`](web/http.md#apipathsjava) | `web/api` | Các đường dẫn gốc của API. |
| [`ApiToken`](auth/luat-va-bang.md#apitokenjava) | `auth/domain` | Chìa khóa để chương trình khác gọi API thay một người, với đúng quyền của người đó. |
| [`AskController`](ai/viet-cau.md#askcontrollerjava) | `ai/ask/web` | Hỏi bằng lời, nhận về câu Cypher hoặc Gremlin. |
| [`Audit`](web/http.md#auditjava) | `web/api` | Tên việc được ghi vào nhật ký mỗi khi địa chỉ API này được gọi. |
| [`AuditController`](operations/nhat-ky.md#auditcontrollerjava) | `operations/audit/web` | Xem nhật ký. |
| [`AuditCriteria`](operations/nhat-ky.md#auditcriteriajava) | `operations/audit/persistence` | `AuditFilter` đã đổi thành những giá trị mà câu SQL dùng được. |
| [`AuditEntry`](operations/nhat-ky.md#auditentryjava) | `operations/audit/domain` | Một dòng nhật ký: ai, lúc nào, làm gì, được hay không. |
| [`AuditFilter`](operations/nhat-ky.md#auditfilterjava) | `operations/audit/domain` | Điều kiện mà người xem nhật ký chọn. |
| [`AuditInterceptor`](operations/nhat-ky.md#auditinterceptorjava) | `operations/audit/web` | Ghi nhật ký cho mọi địa chỉ API có nhãn `Audit`, kể cả khi việc đó bị từ chối. |
| [`AuditLog`](operations/nhat-ky.md#auditlogjava) | `operations/audit/application` | Nhật ký: ai đã làm gì, lúc nào, có được không. |
| [`AuditRepository`](operations/nhat-ky.md#auditrepositoryjava) | `operations/audit/persistence` | Nhật ký ai đã làm gì. |
| [`AuditTarget`](web/http.md#audittargetjava) | `web/api` | Tên của thứ mà yêu cầu đang làm tác động tới, để cột "Đối tượng" của nhật ký ghi "Nhân viên y tế" chứ không ghi số 7. |

### B

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`BackgroundTasks`](task/tac-vu.md#backgroundtasksjava) | `task/api` | Gửi việc chạy ở nền, theo dõi và hủy. |
| [`Backup`](operations/sao-luu.md#backupjava) | `operations/backup/domain` | Một bản sao lưu đã xong. |
| [`BackupController`](operations/sao-luu.md#backupcontrollerjava) | `operations/backup/web` | Sao lưu, khôi phục, lịch sao lưu và dọn kho. |
| [`BackupFiles`](operations/sao-luu.md#backupfilesjava) | `operations/backup/application` | Các file sao lưu trên đĩa. |
| [`BackupPlan`](operations/sao-luu.md#backupplanjava) | `operations/backup/domain` | Lịch sao lưu của một đồ thị. |
| [`BackupPlanRepository`](operations/sao-luu.md#backupplanrepositoryjava) | `operations/backup/persistence` | Lịch sao lưu tự động của từng đồ thị. |
| [`BackupPlans`](operations/sao-luu.md#backupplansjava) | `operations/backup/application` | Sao lưu theo lịch. |
| [`BackupRepository`](operations/sao-luu.md#backuprepositoryjava) | `operations/backup/persistence` | Các bản sao lưu đã có. |
| [`BackupService`](operations/sao-luu.md#backupservicejava) | `operations/backup/application` | Sao lưu đồ thị trong lúc vẫn đọc ghi bình thường, và khôi phục lại. |
| [`BackupTasks`](operations/sao-luu.md#backuptasksjava) | `operations/backup/application` | Những việc vận hành chạy ở nền: sao lưu, khôi phục, dọn kho. |
| [`Branch`](query/chay.md#branchjava) | `query/cypher/run` | Một nhánh còn phải làm tiếp của `ParallelSegment`. |
| [`BranchRunner`](query/chay.md#branchrunnerjava) | `query/cypher/run` | Làm các nhánh của một đoạn câu trên luồng đang chạy. |
| [`BreadthFirstSearch`](algorithm/may-toan-do-thi.md#breadthfirstsearchjava) | `algorithm/olap/engine` | Đi theo chiều rộng: hết các đỉnh cách một bước rồi mới tới các đỉnh cách hai bước. |
| [`ByteReader`](store/byte-va-nhat-ky.md#bytereaderjava) | `store/bytes` | Đọc lại những gì `ByteWriter` đã viết, theo đúng thứ tự đã viết. |
| [`ByteWriter`](store/byte-va-nhat-ky.md#bytewriterjava) | `store/bytes` | Viết dữ liệu thành byte. |

### C

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`CategoryColumn`](algorithm/giong-nhau.md#categorycolumnjava) | `algorithm/olap/embedding` | Giá trị của một thuộc tính chỉ có vài lựa chọn, như giới tính hay nghề nghiệp, của mọi đỉnh cùng loại. |
| [`Centrality`](algorithm/toan-do-thi.md#centralityjava) | `algorithm/olap/centrality` | Đỉnh nằm ở trung tâm tới đâu, theo năm cách hiểu. |
| [`Change`](store/byte-va-nhat-ky.md#changejava) | `store/log` | Một thay đổi của các kho, đủ để máy chủ khác làm lại y hệt. |
| [`ChangeController`](ingest/ra-ngoai.md#changecontrollerjava) | `ingest/publish/web` | Bật, tắt và xem việc gửi thay đổi của một đồ thị ra Kafka. |
| [`ChangeEvents`](ingest/ra-ngoai.md#changeeventsjava) | `ingest/publish/domain` | Viết thay đổi thành tin theo chuẩn CloudEvents 1.0, để bên nhận dùng được thư viện có sẵn. |
| [`ChangeFeeds`](ingest/ra-ngoai.md#changefeedsjava) | `ingest/publish/application` | Đồ thị nào gửi thay đổi ra Kafka, và gửi vào topic nào. |
| [`ChangeLog`](store/byte-va-nhat-ky.md#changelogjava) | `store/log` | Nhật ký chung của các máy chủ. |
| [`ChangeRecorder`](graphdata/bao-tri.md#changerecorderjava) | `graphdata/outbox` | Nhớ những đỉnh, cạnh mà một giao dịch đã đổi, để cuối giao dịch cất vào `OutboxEntry`. |
| [`ChangeSender`](ingest/ra-ngoai.md#changesenderjava) | `ingest/publish/integration` | Lấy thay đổi đang chờ trong `GraphChangeReader` gửi vào Kafka, Kafka nhận đủ rồi mới xóa. |
| [`Chunk`](ai/tai-lieu.md#chunkjava) | `ai/document/domain` | Một đoạn của tài liệu, đủ ngắn để tìm cho trúng và để đưa vài đoạn vào một câu hỏi. |
| [`ChunkRepository`](ai/tai-lieu.md#chunkrepositoryjava) | `ai/document/persistence` | Các đoạn văn bản cắt ra từ tài liệu, kèm vector của từng đoạn. |
| [`Clause`](query/cu-phap.md#clausejava) | `query/cypher/syntax` | Một mệnh đề của câu Cypher. |
| [`ClausePlanner`](query/chay.md#clauseplannerjava) | `query/cypher/run` | Chọn cách tìm cho MATCH và MERGE, mỗi mệnh đề chỉ chọn một lần. |
| [`Cluster`](cluster/mot-may.md#clusterjava) | `cluster/api` | Các máy chủ đang cùng giữ dữ liệu, nhìn từ máy chính. |
| [`ClusterHealth`](cluster/chuyen-tiep.md#clusterhealthjava) | `cluster/web` | Chưa biết ai là máy chính thì mọi yêu cầu tới máy này đều phải chờ, nên bộ cân bằng tải nên gửi sang máy khác. |
| [`ClusterMember`](cluster/mot-may.md#clustermemberjava) | `cluster/model` | Một máy chủ của cụm. |
| [`ClusterSettings`](cluster/mot-may.md#clustersettingsjava) | `cluster/config` | `@ConfigurationProperties` gom mọi dòng bắt đầu bằng `graph.cluster.` vào một record. |
| [`CodedError`](shared/chung.md#codederrorjava) | `shared/error` | Ngoại lệ biết mình thuộc loại nào và có câu báo lỗi viết cho người dùng đọc. |
| [`ColumnProfile`](ingest/tu-bang.md#columnprofilejava) | `ingest/relational/domain` | Những gì biết được về một cột của file sau khi xem các giá trị của nó. |
| [`CommonNeighbors`](algorithm/tu-vai-dinh.md#commonneighborsjava) | `algorithm/oltp` | Hai đỉnh gần gũi đến đâu, xét theo những hàng xóm mà cả hai cùng có. |
| [`CommonRules`](schema/luat.md#commonrulesjava) | `schema/domain` | Luật mà thuộc tính, loại đỉnh, loại cạnh và chỉ mục đều theo: cách đặt tên và thông tin tự đặt. |
| [`CompanyLogin`](auth/luat-va-bang.md#companyloginjava) | `auth/integration` | Đăng nhập nhờ máy chủ danh tính của công ty, theo luồng Authorization Code có PKCE của OpenID Connect. |
| [`Components`](algorithm/toan-do-thi.md#componentsjava) | `algorithm/olap/community` | Chia đồ thị thành các phần rời nhau. |
| [`Condition`](graphdata/kieu.md#conditionjava) | `graphdata/model` | Một điều kiện về thuộc tính. |
| [`ConditionText`](graphdata/kieu.md#conditiontextjava) | `graphdata/model` | Cách viết điều kiện trong JSON, giống của HugeGraph: một giá trị là phải bằng giá trị đó, một mảng là bằng một trong các giá trị, còn chữ như `P.gt(10)` hay `P.within("a", "b")` là một phép so. |
| [`ConfigController`](operations/dung-chung.md#configcontrollerjava) | `operations/web` | Giao diện hỏi địa chỉ này trước khi đăng nhập, để biết cần hiện những màn hình nào. |
| [`ConflictException`](store/kho.md#conflictexceptionjava) | `store/error` | Hai giao dịch cùng muốn sửa một chỗ. |
| [`CostEstimator`](query/ke-hoach.md#costestimatorjava) | `query/cypher/plan` | Ước lượng số dòng và chi phí của từng bước, từ kích cỡ thật của dữ liệu. |
| [`CountPlan`](query/ke-hoach.md#countplanjava) | `query/cypher/plan` | Câu chỉ hỏi có bao nhiêu đỉnh hoặc cạnh của vài loại, như `MATCH (n:người) RETURN count(n)`. |
| [`Cron`](shared/chung.md#cronjava) | `shared/runtime` | Lịch chạy định kỳ, viết theo kiểu cron của Spring: giây phút giờ ngày tháng thứ. |
| [`CsvDownload`](ingest/nguon-khai-bao.md#csvdownloadjava) | `ingest/web` | Câu trả lời mà trình duyệt tải về thành một file CSV. |
| [`CsvReader`](ingest/dinh-dang.md#csvreaderjava) | `ingest/format` | Đọc CSV và những file chữ có dấu ngăn cột. |
| [`CsvWriter`](ingest/dinh-dang.md#csvwriterjava) | `ingest/format` | Viết CSV để máy đọc lại được. |
| [`CurrentStore`](graphdata/ma-hoa.md#currentstorejava) | `graphdata/storage` | Kho mà một đồ thị đang dùng ngay lúc này. |
| [`CurrentUser`](auth/hop-dong.md#currentuserjava) | `auth/api` | Việc đang làm là của ai. |
| [`CursorPagination`](graphdata/doc.md#cursorpaginationjava) | `graphdata/read` | Đọc một danh sách đỉnh lớn thành nhiều phần, mỗi phần một yêu cầu, mà không giữ gì trên máy chủ ở giữa. |
| [`CutPoints`](algorithm/toan-do-thi.md#cutpointsjava) | `algorithm/olap/community` | Những chỗ mà mất đi thì đồ thị đứt rời. |
| [`CypherEngine`](query/cu-phap.md#cypherenginejava) | `query/cypher` | Chạy câu Cypher: `CypherParser` đọc câu thành cây, rồi `Interpreter` chạy cây đó. |
| [`CypherFilter`](algorithm/may-toan-do-thi.md#cypherfilterjava) | `algorithm/olap/engine` | Dùng Cypher để viết điều kiện chọn đỉnh, chọn cạnh và mẫu cần tìm, thay vì đặt ra thêm một cách viết nữa. |
| [`CypherParser`](query/cu-phap.md#cypherparserjava) | `query/cypher/syntax` | Đọc câu Cypher thành cây cú pháp. |
| [`CypherSchemaCheck`](query/cu-phap.md#cypherschemacheckjava) | `query/cypher/check` | Tìm những chỗ đúng luật Cypher nhưng chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hoặc hỏi thuộc tính mà loại đó không có. |
| [`CypherValues`](query/gia-tri.md#cyphervaluesjava) | `query/cypher/value` | Quy tắc của Cypher về giá trị. |

### D

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`DatabaseHealth`](operations/theo-doi.md#databasehealthjava) | `operations/monitor/application` | Cơ sở dữ liệu SQL có trả lời không, và nhanh hay chậm. |
| [`DatabaseImportController`](ingest/tu-bang.md#databaseimportcontrollerjava) | `ingest/relational/web` | Dựng đồ thị từ một cơ sở dữ liệu quan hệ. |
| [`DatabaseImportService`](ingest/tu-bang.md#databaseimportservicejava) | `ingest/relational/application` | Dựng đồ thị từ một cơ sở dữ liệu quan hệ: đọc cấu trúc các bảng rồi đề xuất, `GraphBuilder` lo phần dựng. |
| [`DatabasePlan`](ingest/tu-bang.md#databaseplanjava) | `ingest/relational/domain` | Mỗi bảng của cơ sở dữ liệu, hoặc mỗi file của một bộ file, trở thành gì trong đồ thị. |
| [`DatabaseReader`](ingest/noi-nguon.md#databasereaderjava) | `ingest/connector` | Đọc một bảng hoặc một câu SELECT, xếp theo khóa. |
| [`DatabaseSource`](ingest/noi-nguon.md#databasesourcejava) | `ingest/connector` | Một bảng hoặc một câu SELECT ở cơ sở dữ liệu khác. |
| [`DatabaseTable`](ingest/noi-nguon.md#databasetablejava) | `ingest/connector` | Một bảng của cơ sở dữ liệu quan hệ, hoặc một file nhìn như một bảng, đủ để biết nó giữ những gì và nối tới đâu. |
| [`Datasource`](ingest/nguon-khai-bao.md#datasourcejava) | `ingest/datasource/domain` | Một nguồn dữ liệu đã khai báo, dùng chung trong một không gian. |
| [`DatasourceController`](ingest/nguon-khai-bao.md#datasourcecontrollerjava) | `ingest/datasource/web` | Nguồn dữ liệu của một không gian. |
| [`DatasourceRepository`](ingest/nguon-khai-bao.md#datasourcerepositoryjava) | `ingest/datasource/persistence` | Các nguồn dữ liệu của một không gian. |
| [`DatasourceService`](ingest/nguon-khai-bao.md#datasourceservicejava) | `ingest/datasource/application` | Khai báo, xem thử và mở nguồn dữ liệu. |
| [`DataSweep`](graphdata/bao-tri.md#datasweepjava) | `graphdata/maintenance` | Đi qua dữ liệu có sẵn theo từng đợt nhỏ, để việc dài không giữ lock quá lâu và hủy giữa chừng được. |
| [`Direction`](graphdata/kieu.md#directionjava) | `graphdata/model` | Chiều của cạnh khi nhìn từ một đỉnh. |
| [`DisplayNames`](operations/dung-chung.md#displaynamesjava) | `operations/application` | Không gian và đồ thị viết bằng tên người dùng nhìn thấy ở các màn hình khác, và tìm theo tên đó. |
| [`Distances`](algorithm/duong-di-va-cau-truc.md#distancesjava) | `algorithm/olap/path` | Khoảng cách tính bằng số cạnh, tìm theo chiều rộng. |
| [`DistinctRows`](query/chay.md#distinctrowsjava) | `query/cypher/operator` | DISTINCT: dòng nào giống một dòng đã gặp ở mọi cột thì bỏ. |
| [`Document`](ai/tai-lieu.md#documentjava) | `ai/document/domain` | Một tài liệu của đồ thị. |
| [`DocumentController`](ai/tai-lieu.md#documentcontrollerjava) | `ai/document/web` | Tài liệu của một đồ thị. |
| [`DocumentIndex`](ai/tai-lieu.md#documentindexjava) | `ai/document/integration` | Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa. |
| [`DocumentRepository`](ai/tai-lieu.md#documentrepositoryjava) | `ai/document/persistence` | Các tài liệu người dùng đưa lên cho một đồ thị. |
| [`DocumentSearch`](ai/tai-lieu.md#documentsearchjava) | `ai/document/application` | Tìm những đoạn tài liệu liên quan tới một câu hỏi. |
| [`DocumentService`](ai/tai-lieu.md#documentservicejava) | `ai/document/application` | Tài liệu của một đồ thị. |
| [`DocumentTask`](ai/tai-lieu.md#documenttaskjava) | `ai/document/application` | Tính vector cho tài liệu ở nền. |
| [`DomainException`](shared/chung.md#domainexceptionjava) | `shared/error` | Yêu cầu không làm được. |
| [`DraftLabels`](schema/luat.md#draftlabelsjava) | `schema/domain` | Các loại đỉnh, loại cạnh đang có trong một bản nháp, kèm cách tra chúng. |
| [`DrawableGraph`](execution/hop-dong.md#drawablegraphjava) | `execution/session` | Một phần đồ thị đủ nhỏ để vẽ được. |

### E

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`EachRow`](query/chay.md#eachrowjava) | `query/cypher/operator` | Xử lý từng dòng một, mỗi dòng cho ra không, một hoặc nhiều dòng. |
| [`Edge`](graphdata/kieu.md#edgejava) | `graphdata/model` | Cạnh đi từ `id.source()` tới `id.target()`. |
| [`EdgeController`](graphdata/dich-vu.md#edgecontrollerjava) | `graphdata/web` | Xem, thêm, sửa, xóa từng cạnh. |
| [`EdgeId`](graphdata/kieu.md#edgeidjava) | `graphdata/model` | Những gì phân biệt một cạnh với mọi cạnh khác. |
| [`EdgeLabel`](schema/kieu.md#edgelabeljava) | `schema/model` | Khai báo một loại cạnh, ví dụ `quen` đi từ `người` tới `người`. |
| [`EdgeLabelController`](schema/dich-vu.md#edgelabelcontrollerjava) | `schema/web` | Khai báo loại cạnh của một đồ thị. |
| [`EdgeReader`](graphdata/doc.md#edgereaderjava) | `graphdata/read` | Đọc cạnh: theo ID, hoặc tìm theo loại và điều kiện. |
| [`EdgeRequest`](graphdata/dich-vu.md#edgerequestjava) | `graphdata/web` | Ví dụ `{"label": "chuyen_tien", "source": "1:An", "target": "1:Bình", "properties": {"so_tien": 5000000}}`. |
| [`EdgeService`](graphdata/dich-vu.md#edgeservicejava) | `graphdata/application` | Xem, thêm, sửa, xóa từng cạnh. |
| [`EdgeWalker`](query/tim-mau.md#edgewalkerjava) | `query/cypher/match` | Đi theo cạnh từ một đỉnh đã biết. |
| [`EdgeWriter`](graphdata/ghi.md#edgewriterjava) | `graphdata/write` | Thêm, sửa, gộp, xóa cạnh. |
| [`Element`](graphdata/kieu.md#elementjava) | `graphdata/model` | Đỉnh hoặc cạnh. |
| [`ElementCodec`](graphdata/ma-hoa.md#elementcodecjava) | `graphdata/storage` | Đổi đỉnh và cạnh thành khóa và giá trị của RocksDB, rồi đổi ngược lại. |
| [`ElementLoader`](graphdata/doc.md#elementloaderjava) | `graphdata/read` | Đọc đỉnh, cạnh theo khóa ở bảng chính. |
| [`ElementLocks`](graphdata/ghi.md#elementlocksjava) | `graphdata/write` | Giữ một đỉnh hoặc cạnh tới hết giao dịch rồi đọc nó, nên nội dung đọc được là mới nhất và không ai khác sửa được. |
| [`ElementMatcher`](graphdata/doc.md#elementmatcherjava) | `graphdata/read` | Đỉnh hoặc cạnh có khớp điều kiện tìm không. |
| [`ElementRows`](graphdata/ma-hoa.md#elementrowsjava) | `graphdata/storage` | Liệt kê mọi dòng mà một đỉnh hoặc cạnh chiếm trong RocksDB. |
| [`ElementRowWriter`](graphdata/ghi.md#elementrowwriterjava) | `graphdata/write` | Ghi xuống kho: đổi các dòng của bản cũ thành các dòng của bản mới, ở mọi bảng cùng lúc. |
| [`ElementVisibility`](graphdata/doc.md#elementvisibilityjava) | `graphdata/read` | Đỉnh, cạnh nào còn sống, và người đang đọc được thấy những gì. |
| [`Embedding`](algorithm/giong-nhau.md#embeddingjava) | `algorithm/olap/embedding` | Tính cho mỗi đỉnh một vector nói lên nó quan hệ với ai, hoạt động ra sao và có đặc điểm gì, để tìm được đỉnh giống nhau. |
| [`EmbeddingLayout`](algorithm/giong-nhau.md#embeddinglayoutjava) | `algorithm/olap/embedding` | Các vector xếp ra sao trong kết quả. |
| [`EndpointValidator`](graphdata/ghi.md#endpointvalidatorjava) | `graphdata/write` | Hai đầu của một cạnh phải có sẵn và đúng loại. |
| [`EntityLinker`](ai/viet-cau.md#entitylinkerjava) | `ai/ask/application` | Tìm xem câu hỏi nhắc tới đỉnh nào có thật (*Entity Linking*). |
| [`Envelope`](web/http.md#envelopejava) | `web/api` | Khuôn chung của mọi câu trả lời. |
| [`EnvelopeAdvice`](web/http.md#envelopeadvicejava) | `web/config` | Bọc kết quả của mọi địa chỉ dưới `ApiPaths.ROOT` vào `Envelope`, để controller chỉ cần trả về dữ liệu. |
| [`ErrorAnswers`](web/http.md#erroranswersjava) | `web/api` | Viết một lỗi thành câu trả lời theo khuôn chung `Envelope`. |
| [`ErrorCode`](shared/chung.md#errorcodejava) | `shared/error` | Lỗi thuộc loại nào. |
| [`ErrorFile`](ingest/nap.md#errorfilejava) | `ingest/load` | Những dòng không nhập được của một lần chạy, kèm lý do. |
| [`ErrorFiles`](ingest/nap.md#errorfilesjava) | `ingest/load` | Nơi cất các `ErrorFile`, mỗi lần chạy có một file. |
| [`ErrorStatus`](web/http.md#errorstatusjava) | `web/api` | Chỗ duy nhất đổi loại lỗi thành mã HTTP. |
| [`Evaluator`](query/gia-tri.md#evaluatorjava) | `query/cypher/eval` | Tính giá trị của biểu thức trên một dòng. |
| [`EventStream`](web/http.md#eventstreamjava) | `web/api` | Câu trả lời gửi dần từng phần (Server-Sent Events), cho những việc lâu mà người dùng muốn thấy kết quả hiện ra từ từ. |
| [`ExactSum`](query/gia-tri.md#exactsumjava) | `query/cypher/value` | Tổng của nhiều số mà không có sai số cộng dồn: cộng theo thứ tự nào, chia ra cho mấy luồng rồi ghép lại, cũng được đúng một kết quả. |
| [`ExcelFile`](ingest/dinh-dang.md#excelfilejava) | `ingest/format` | Đổi file Excel (.xlsx) thành CSV ngay khi tải lên, nên mọi việc về sau chỉ gặp CSV. |
| [`ExecutionBudget`](execution/hop-dong.md#executionbudgetjava) | `execution/session` | Phần thời gian và số lần đọc mà một câu còn được dùng. |
| [`ExecutionEngine`](execution/chay.md#executionenginejava) | `execution/runtime` | Chạy câu truy vấn hoặc thuật toán trong mức dùng cho phép. |
| [`ExecutionService`](execution/hop-dong.md#executionservicejava) | `execution/api` | Chạy một việc đọc hoặc ghi đồ thị trong giới hạn về thời gian, số lần đọc và số kết quả. |
| [`ExistingVertexFinder`](ai/rut-trich.md#existingvertexfinderjava) | `ai/extract/application` | Tìm những đỉnh đã có mà văn bản chỉ gọi bằng tên, trong khi đồ thị phân biệt chúng bằng mã. |
| [`ExpirationPolicy`](graphdata/ghi.md#expirationpolicyjava) | `graphdata/write` | Một đỉnh hoặc cạnh sống tới lúc nào. |
| [`ExpirationSweeper`](graphdata/bao-tri.md#expirationsweeperjava) | `graphdata/maintenance` | Dọn đỉnh và cạnh đã hết thời hạn sống. |
| [`ExploreController`](query/hop-dong.md#explorecontrollerjava) | `query/web` | Xem và đi dần trong đồ thị mà không phải viết câu truy vấn. |
| [`ExploreService`](query/hop-dong.md#exploreservicejava) | `query/application` | Xem và đi dần trong đồ thị mà không phải viết câu truy vấn. |
| [`ExportController`](ingest/ra-ngoai.md#exportcontrollerjava) | `ingest/export/web` | Xuất dữ liệu của đồ thị ra CSV. |
| [`ExportService`](ingest/ra-ngoai.md#exportservicejava) | `ingest/export/application` | Xuất mọi đỉnh hoặc mọi cạnh của một loại ra CSV. |
| [`Expr`](query/cu-phap.md#exprjava) | `query/cypher/syntax` | Cây cú pháp của một biểu thức. |
| [`ExpressionEvaluator`](query/tim-mau.md#expressionevaluatorjava) | `query/cypher/match` | Phần tính biểu thức mà việc tìm mẫu cần tới: điều kiện và giá trị viết trong mẫu. |
| [`ExpressionParser`](query/cu-phap.md#expressionparserjava) | `query/cypher/syntax` | Đọc biểu thức. |
| [`ExprText`](query/cu-phap.md#exprtextjava) | `query/cypher/syntax` | Viết cây cú pháp trở lại thành chữ, để người xem biết mỗi bước ứng với phần nào của câu. |
| [`ExprVariables`](query/cu-phap.md#exprvariablesjava) | `query/cypher/syntax` | Tìm xem một biểu thức cần những biến nào, để biết lúc nào thì tính được nó. |
| [`ExternalLogin`](auth/api-va-bao-ve.md#externalloginjava) | `auth/security` | Cách đăng nhập nhờ một máy chủ danh tính bên ngoài. |
| [`ExternalSignIn`](auth/hop-dong.md#externalsigninjava) | `auth/event` | Vừa có người đi qua máy chủ danh tính bên ngoài. |
| [`ExternalUser`](auth/luat-va-bang.md#externaluserjava) | `auth/domain` | Một người mà máy chủ danh tính đã xác nhận, cùng những gì nó nói về họ. |
| [`ExtractionResult`](ai/rut-trich.md#extractionresultjava) | `ai/extract/domain` | Mẫu để mô hình điền những gì tìm thấy trong một đoạn văn bản. |
| [`ExtractionService`](ai/rut-trich.md#extractionservicejava) | `ai/extract/application` | Gửi văn bản cho mô hình đọc để có một đề xuất mới, hoặc đọc tiếp một đề xuất đang dở. |
| [`ExtractTask`](ai/rut-trich.md#extracttaskjava) | `ai/extract/application` | Đọc văn bản ở nền, từng nhóm đoạn một. |

### F

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`FastRp`](algorithm/giong-nhau.md#fastrpjava) | `algorithm/olap/embedding` | FastRP (Fast Random Projection): mỗi đỉnh nhận một dấu riêng ngẫu nhiên, rồi vector của một đỉnh là tổng các dấu của những đỉnh quanh nó, gần thì nhiều, xa thì ít. |
| [`FileImportController`](ingest/tu-bang.md#fileimportcontrollerjava) | `ingest/relational/web` | Dựng đồ thị từ một bộ file đã tải lên. |
| [`FileImportService`](ingest/tu-bang.md#fileimportservicejava) | `ingest/relational/application` | Dựng đồ thị từ một bộ file nói về cùng một chủ đề, như thể mỗi file là một bảng của một cơ sở dữ liệu. |
| [`FileProfile`](ingest/tu-bang.md#fileprofilejava) | `ingest/relational/domain` | Những gì biết được về một file sau khi đọc thử phần đầu của nó (Data Profiling). |
| [`FileSource`](ingest/noi-nguon.md#filesourcejava) | `ingest/connector` | File người dùng tải lên. |
| [`FileTables`](ingest/tu-bang.md#filetablesjava) | `ingest/relational/domain` | Xem một bộ file nói về cùng một chủ đề như các bảng của một cơ sở dữ liệu. |
| [`FilteredPaths`](algorithm/duong-di-va-cau-truc.md#filteredpathsjava) | `algorithm/olap/path` | Tìm mọi đường đi thỏa điều kiện. |
| [`Format`](ingest/dinh-dang.md#formatjava) | `ingest/format` | Cách viết dữ liệu trong một file hoặc trong một tin Kafka. |
| [`ForwardedBody`](cluster/chuyen-tiep.md#forwardedbodyjava) | `cluster/web` | Nội dung của một yêu cầu đang được chuyển đi. |
| [`Forwarder`](cluster/chuyen-tiep.md#forwarderjava) | `cluster/web` | Gửi nguyên một yêu cầu sang máy chính rồi đưa câu trả lời về, từng đoạn một nên file lớn hay câu trả lời gửi dần đều qua được. |
| [`ForwardFilter`](cluster/chuyen-tiep.md#forwardfilterjava) | `cluster/web` | Đứng trước cả đăng nhập, chỉ sau chỗ đặt mã cho yêu cầu. |
| [`FullCopy`](cluster/raft.md#fullcopyjava) | `cluster/raft` | Trọn bộ kho của một máy chủ gửi sang máy khác, dùng khi máy đó mới vào hoặc tụt lại quá xa. |
| [`Functions`](query/gia-tri.md#functionsjava) | `query/cypher/eval` | Các hàm có sẵn. |
| [`FusiformSearch`](algorithm/tu-vai-dinh.md#fusiformsearchjava) | `algorithm/oltp` | Một lần tìm những đỉnh có phần lớn hàng xóm trùng với các đỉnh cho trước. |

### G

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`GeneralQuestion`](ai/viet-cau.md#generalquestionjava) | `ai/ask/domain` | Câu hỏi chung về một hai cái tên, như "Nguyễn Thị Thu liên quan đến những gì" hay "anh An với chị Bình có quan hệ gì không". |
| [`GlobalAlgorithm`](algorithm/may-toan-do-thi.md#globalalgorithmjava) | `algorithm/olap/engine` | Một thuật toán tính trên toàn đồ thị. |
| [`GlobalAlgorithms`](algorithm/may-toan-do-thi.md#globalalgorithmsjava) | `algorithm/olap/engine` | Mọi thuật toán tính trên toàn đồ thị. |
| [`Grant`](auth/hop-dong.md#grantjava) | `auth/model` | Quyền trên một đồ thị. |
| [`Graph`](catalog/hop-dong.md#graphjava) | `catalog/model` | Mười một trường, chia làm ba nhóm cho dễ nhớ: |
| [`GraphActivityService`](operations/theo-doi.md#graphactivityservicejava) | `operations/monitor/application` | Chuyện đang xảy ra trên mọi đồ thị: đồ thị nào nặng, câu nào đang chạy, câu nào tốn máy, tác vụ nào hỏng. |
| [`GraphBuilder`](ingest/tu-bang.md#graphbuilderjava) | `ingest/relational/application` | Làm theo phương án đã duyệt: khai báo cấu trúc, rồi lập cho mỗi bảng một nguồn và một việc nhập. |
| [`GraphCatalog`](catalog/hop-dong.md#graphcatalogjava) | `catalog/api` | Tra cứu đồ thị. |
| [`GraphChangeReader`](graphdata/hop-dong.md#graphchangereaderjava) | `graphdata/api` | Những thay đổi của đồ thị đang chờ báo cho hệ thống khác. |
| [`GraphCleared`](catalog/hop-dong.md#graphclearedjava) | `catalog/event` | Đồ thị vừa bị xóa trắng. |
| [`GraphCloned`](catalog/hop-dong.md#graphclonedjava) | `catalog/event` | Đồ thị `copy` vừa được chép ra từ `source`. |
| [`GraphController`](catalog/dich-vu.md#graphcontrollerjava) | `catalog/web` | Địa chỉ API của màn hình Đồ thị: danh sách, tạo, đổi tên, chép, xóa trắng, xóa hẳn, chọn làm mặc định, bật tắt việc hiện kết quả thuật toán trên đỉnh. |
| [`GraphCreated`](catalog/hop-dong.md#graphcreatedjava) | `catalog/event` | Đồ thị vừa được tạo. |
| [`GraphDataService`](graphdata/hop-dong.md#graphdataservicejava) | `graphdata/api` | Cửa vào để đọc và ghi đỉnh, cạnh của một đồ thị, đã kiểm quyền của người đang gọi. |
| [`GraphDeleted`](catalog/hop-dong.md#graphdeletedjava) | `catalog/event` | Đồ thị vừa bị xóa. |
| [`GraphDetail`](catalog/hop-dong.md#graphdetailjava) | `catalog/api` | Miền ở trên viết lớp thực hiện interface này để thêm thông tin của mình vào mỗi đồ thị trong danh sách. |
| [`GraphFileController`](graphdata/dich-vu.md#graphfilecontrollerjava) | `graphdata/web` | Nhập lại file JSON đã xuất ra từ khung vẽ. |
| [`GraphFileImport`](graphdata/dich-vu.md#graphfileimportjava) | `graphdata/application` | Ghi lại một hình đã xuất ra file. |
| [`GraphJson`](graphdata/kieu.md#graphjsonjava) | `graphdata/model` | Dạng JSON của đỉnh và cạnh mà giao diện vẽ được. |
| [`GraphLifecycle`](catalog/hop-dong.md#graphlifecyclejava) | `catalog/api` | Vòng đời của đồ thị, từ lúc tạo tới lúc xóa. |
| [`GraphLoader`](algorithm/may-toan-do-thi.md#graphloaderjava) | `algorithm/olap/engine` | Nạp đồ thị từ kho vào `InMemoryGraph`: đánh số các đỉnh trước, rồi ghi mỗi cạnh thành hai số. |
| [`GraphNaming`](ingest/tu-bang.md#graphnamingjava) | `ingest/relational/domain` | Đổi tên bảng, tên cột thành tên dùng trong đồ thị. |
| [`GraphPlanner`](ingest/tu-bang.md#graphplannerjava) | `ingest/relational/domain` | Đề xuất mỗi bảng nên thành gì. |
| `GraphPlatformApplication` | `.` | Điểm bắt đầu của cả máy chủ. |
| [`GraphQueries`](query/hop-dong.md#graphqueriesjava) | `query/api` | Chạy câu Gremlin và Cypher. |
| [`GraphReadSession`](graphdata/hop-dong.md#graphreadsessionjava) | `graphdata/api` | Đọc một đồ thị. |
| [`GraphReplaced`](catalog/hop-dong.md#graphreplacedjava) | `catalog/event` | Toàn bộ đỉnh và cạnh của đồ thị vừa được thay bằng dữ liệu khác, ví dụ từ một bản sao lưu. |
| [`GraphRepository`](catalog/luat-va-bang.md#graphrepositoryjava) | `catalog/persistence` | Các đồ thị đang có. |
| [`GraphSearch`](ai/tra-loi.md#graphsearchjava) | `ai/answer/application` | Tìm những đỉnh được gọi tên bằng lời, rồi lấy phần đồ thị quanh chúng. |
| [`GraphService`](catalog/dich-vu.md#graphservicejava) | `catalog/application` | Một lớp làm cả năm hợp đồng, vì chúng cùng đổi một bảng và dùng chung `KnownGraphs`. |
| [`GraphSessions`](graphdata/phien.md#graphsessionsjava) | `graphdata/session` | Cửa vào của mọi việc đọc và ghi đỉnh, cạnh. |
| [`GraphSettings`](catalog/hop-dong.md#graphsettingsjava) | `catalog/api` | Những lựa chọn đi kèm một đồ thị. |
| [`GraphSizes`](operations/theo-doi.md#graphsizesjava) | `operations/monitor/application` | Đồ thị to chừng nào, hỏi thẳng từ kho. |
| [`GraphSnapshots`](operations/sao-luu.md#graphsnapshotsjava) | `operations/backup/application` | Chụp cả một đồ thị ở đúng một thời điểm, và đặt lại một đồ thị theo bản đã chụp. |
| [`GraphSource`](ingest/noi-nguon.md#graphsourcejava) | `ingest/connector` | Một loại đỉnh hoặc loại cạnh của đồ thị khác trong cùng không gian. |
| [`GraphStatistics`](graphdata/dich-vu.md#graphstatisticsjava) | `graphdata/application` | Đếm đỉnh và cạnh. |
| [`GraphStore`](store/kho.md#graphstorejava) | `store/engine` | Kho dữ liệu của một đồ thị, nằm trọn trong một thư mục. |
| [`GraphStoreAccess`](catalog/hop-dong.md#graphstoreaccessjava) | `catalog/storage` | Từ đồ thị tới kho chứa đỉnh và cạnh của nó. |
| [`GraphStores`](store/kho.md#graphstoresjava) | `store/engine` | Mở, tạo và xóa kho dữ liệu. |
| [`GraphSummary`](algorithm/duong-di-va-cau-truc.md#graphsummaryjava) | `algorithm/olap/structure` | Những con số nói lên hình dáng của cả đồ thị, hoặc của phần được lọc ra. |
| [`GraphText`](ai/tra-loi.md#graphtextjava) | `ai/answer/domain` | Viết kết quả đọc từ đồ thị thành chữ cho mô hình đọc: ngắn hơn JSON nhiều lần, và gọi đỉnh bằng tên chứ không bằng ID. |
| [`GraphTools`](ai/mcp.md#graphtoolsjava) | `ai/mcp` | Những việc trợ lý AI bên ngoài làm được với đồ thị, qua giao thức MCP. |
| [`GraphVariable`](catalog/luat-va-bang.md#graphvariablejava) | `catalog/domain` | Biến của đồ thị là ghi chú gắn vào **cả đồ thị**, không phải vào một đỉnh. |
| [`GraphVariableController`](catalog/dich-vu.md#graphvariablecontrollerjava) | `catalog/web` | Địa chỉ API để xem, đặt và xóa biến của đồ thị. |
| [`GraphVariableRepository`](catalog/luat-va-bang.md#graphvariablerepositoryjava) | `catalog/persistence` | Các biến có tên mà người dùng lưu kèm một đồ thị. |
| [`GraphVariables`](catalog/hop-dong.md#graphvariablesjava) | `catalog/api` | Các biến của đồ thị: tên và giá trị do người dùng đặt. |
| [`GraphVariableService`](catalog/dich-vu.md#graphvariableservicejava) | `catalog/application` | Biến tự đặt gắn với đồ thị, ví dụ người phụ trách hay ngày nhập dữ liệu gần nhất. |
| [`GraphVersion`](catalog/hop-dong.md#graphversionjava) | `catalog/version` | Phiên bản của đồ thị, cũng là khóa để hai người không cùng đổi một đồ thị. |
| [`GraphWalker`](algorithm/may-duyet.md#graphwalkerjava) | `algorithm/oltp/engine` | Đi từng bước trong đồ thị. |
| [`GraphWriteSession`](graphdata/hop-dong.md#graphwritesessionjava) | `graphdata/api` | Sửa một đồ thị. |
| [`GremlinEdge`](query/gremlin.md#gremlinedgejava) | `query/gremlin` | Cạnh theo cách nhìn của TinkerPop. |
| [`GremlinEngine`](query/gremlin.md#gremlinenginejava) | `query/gremlin` | Chạy câu Gremlin bằng TinkerPop. |
| [`GremlinFeatures`](query/gremlin.md#gremlinfeaturesjava) | `query/gremlin` | Nói cho TinkerPop biết đồ thị này làm được gì. |
| [`GremlinGraph`](query/gremlin.md#gremlingraphjava) | `query/gremlin` | Cầu nối: cho TinkerPop thấy đồ thị của mình qua interface `Graph` của nó (mẫu thiết kế Adapter). |
| [`GremlinProfile`](query/gremlin.md#gremlinprofilejava) | `query/gremlin` | Đổi số đo của bước `profile()` thành cùng một dạng với PROFILE của Cypher, để người dùng chỉ phải học một cách đọc. |
| [`GremlinProperties`](query/gremlin.md#gremlinpropertiesjava) | `query/gremlin` | Thuộc tính theo cách nhìn của TinkerPop. |
| [`GremlinResults`](query/gremlin.md#gremlinresultsjava) | `query/gremlin` | Đổi kết quả của TinkerPop thành những kiểu mà miền query trình bày được. |
| [`GremlinSchemaCheck`](query/gremlin.md#gremlinschemacheckjava) | `query/gremlin` | Đi dọc câu Gremlin do AI viết để tìm chỗ chắc chắn không ra gì với schema này: đi ngược chiều cạnh, hỏi thuộc tính mà loại đó không có, dùng bước của đỉnh khi đang đứng ở cạnh. |
| [`GremlinVertex`](query/gremlin.md#gremlinvertexjava) | `query/gremlin` | Đỉnh theo cách nhìn của TinkerPop. |
| [`GroupRefiner`](algorithm/toan-do-thi.md#grouprefinerjava) | `algorithm/olap/community` | Bước chia nhỏ của thuật toán Leiden: trong mỗi nhóm mà Louvain vừa tìm được, bắt đầu lại với mỗi đỉnh một phần rồi gộp dần, chỉ gộp những phần gắn đủ chặt với cả nhóm. |

### H

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`HdfsSource`](ingest/noi-nguon.md#hdfssourcejava) | `ingest/connector` | File hoặc cả thư mục trên HDFS, đọc qua WebHDFS, là cách đọc bằng HTTP có sẵn trong Hadoop. |
| [`HelperThreadPool`](execution/chay.md#helperthreadpooljava) | `execution/runtime` | Những luồng giúp các câu nặng, cả máy chủ dùng chung. |
| [`HelperThreads`](execution/hop-dong.md#helperthreadsjava) | `execution/session` | Những luồng rảnh có thể giúp một câu chạy nhanh hơn. |
| [`Hop`](query/ke-hoach.md#hopjava) | `query/cypher/plan` | Một cạnh của mẫu, kèm hai đỉnh ở hai đầu. |

### I

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Identity`](auth/luat-va-bang.md#identityjava) | `auth/domain` | Tài khoản này là của người nào ở máy chủ danh tính. |
| [`IdentityLinker`](auth/dich-vu.md#identitylinkerjava) | `auth/application` | Người bên ngoài ứng với tài khoản nào ở đây. |
| [`IdentityRepository`](auth/luat-va-bang.md#identityrepositoryjava) | `auth/persistence` | Tài khoản nào ở đây ứng với người nào trên máy chủ danh tính của công ty. |
| [`Ids`](graphdata/kieu.md#idsjava) | `graphdata/model` | Tạo và đọc ID. |
| [`IfExists`](graphdata/kieu.md#ifexistsjava) | `graphdata/model` | Làm gì khi thêm một đỉnh hoặc cạnh đã có sẵn. |
| [`ImportController`](ingest/viec-nhap.md#importcontrollerjava) | `ingest/job/web` | Các việc nhập của một đồ thị. |
| [`Importer`](ingest/nap.md#importerjava) | `ingest/load` | Đọc nguồn theo từng đợt và ghi vào đồ thị. |
| [`ImportJob`](ingest/viec-nhap.md#importjobjava) | `ingest/job/domain` | Một việc nhập: đọc nguồn nào, thành đỉnh và cạnh gì, khi nào chạy. |
| [`ImportJobRepository`](ingest/viec-nhap.md#importjobrepositoryjava) | `ingest/job/persistence` | Các công việc nhập dữ liệu, cùng câu khóa dòng để hai máy chủ không chạy một công việc hai lần. |
| [`ImportRun`](ingest/viec-nhap.md#importrunjava) | `ingest/job/domain` | Một lần chạy của một việc nhập. |
| [`ImportRunner`](ingest/viec-nhap.md#importrunnerjava) | `ingest/job/application` | Chạy một lần nhập trong hàng đợi tác vụ nền. |
| [`ImportRunRepository`](ingest/viec-nhap.md#importrunrepositoryjava) | `ingest/job/persistence` | Chỉ lần chạy chưa kết thúc mới đổi được trạng thái, nên bấm dừng rồi thì không ai đổi lại thành xong. |
| [`ImportRunService`](ingest/viec-nhap.md#importrunservicejava) | `ingest/job/application` | Cho việc nhập chạy và dừng, xem lại các lần chạy. |
| [`ImportScheduler`](ingest/viec-nhap.md#importschedulerjava) | `ingest/job/application` | Cho chạy những việc nhập tới giờ hẹn, với quyền của người lưu lịch. |
| [`ImportService`](ingest/viec-nhap.md#importservicejava) | `ingest/job/application` | Khai báo việc nhập: đọc nguồn nào, thành gì, khi nào chạy. |
| [`Index`](schema/kieu.md#indexjava) | `schema/model` | Chỉ mục của một loại đỉnh hoặc loại cạnh. |
| [`IndexAdded`](schema/hop-dong.md#indexaddedjava) | `schema/event` | Dữ liệu có sẵn của một loại cần được đưa vào chỉ mục này. |
| [`IndexAdvisor`](query/ke-hoach.md#indexadvisorjava) | `query/cypher/plan` | Câu phải đọc hết một loại vì thiếu chỉ mục thì nên thêm chỉ mục nào. |
| [`IndexBuildJob`](graphdata/bao-tri.md#indexbuildjobjava) | `graphdata/maintenance` | Đưa dữ liệu có sẵn vào một chỉ mục mới, hoặc dựng lại một chỉ mục cũ. |
| [`IndexCleanupJob`](graphdata/bao-tri.md#indexcleanupjobjava) | `graphdata/maintenance` | Xóa các dòng của một chỉ mục đã bỏ. |
| [`IndexHints`](query/ke-hoach.md#indexhintsjava) | `query/cypher/plan` | Nhận ra những điều kiện mà chỉ mục có thể giúp tìm nhanh hơn. |
| [`IndexLookup`](graphdata/chi-muc.md#indexlookupjava) | `graphdata/index` | Đi theo một `IndexPlan` để ra những đỉnh, cạnh có thể khớp. |
| [`IndexMaintainer`](graphdata/chi-muc.md#indexmaintainerjava) | `graphdata/index` | Giữ bảng INDEX đi cùng với bảng chính. |
| [`IndexPlan`](graphdata/chi-muc.md#indexplanjava) | `graphdata/index` | Cách tìm các đỉnh hoặc cạnh của một loại: đọc những đoạn khóa nào. |
| [`IndexPlanner`](graphdata/chi-muc.md#indexplannerjava) | `graphdata/index` | Chọn cách tìm: chỉ mục nào, đọc những đoạn khóa nào. |
| [`IndexRemoved`](schema/hop-dong.md#indexremovedjava) | `schema/event` | Vừa bỏ một chỉ mục. |
| [`IndexRules`](schema/luat.md#indexrulesjava) | `schema/domain` | Luật của một chỉ mục: kiểu nào dùng được với thuộc tính nào, và chỉ mục nào làm thay được chỉ mục khác. |
| [`InMemoryGraph`](algorithm/may-toan-do-thi.md#inmemorygraphjava) | `algorithm/olap/engine` | Cả đồ thị trong bộ nhớ. |
| [`Interpreter`](query/chay.md#interpreterjava) | `query/cypher/run` | Chạy một câu Cypher đã đọc thành cây. |

### J

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`JsonReader`](ingest/dinh-dang.md#jsonreaderjava) | `ingest/format` | Đọc file JSON: một danh sách các đối tượng, hoặc mỗi dòng một đối tượng. |

### K

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`KafkaSource`](ingest/noi-nguon.md#kafkasourcejava) | `ingest/connector` | Một topic của Kafka. |
| [`KeyRangeScan`](store/kho.md#keyrangescanjava) | `store/session` | Con trỏ chạy qua một khoảng khóa, từ nhỏ đến lớn. |
| [`KnownGraphs`](catalog/dich-vu.md#knowngraphsjava) | `catalog/application` | Nhớ bản mới nhất của từng đồ thị, vì mỗi lần đọc hay ghi đỉnh đều phải hỏi tới. |

### L

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Label`](schema/kieu.md#labeljava) | `schema/model` | Loại đỉnh hoặc loại cạnh. |
| [`LabelCleanupJob`](graphdata/bao-tri.md#labelcleanupjobjava) | `graphdata/maintenance` | Xóa mọi đỉnh hoặc cạnh của một loại đã bỏ. |
| [`LabelCounts`](algorithm/duong-di-va-cau-truc.md#labelcountsjava) | `algorithm/olap/structure` | Đếm đỉnh hoặc cạnh của từng loại. |
| [`LabelCountStep`](query/gremlin.md#labelcountstepjava) | `query/gremlin` | Đếm đỉnh hoặc cạnh theo loại mà không đọc nội dung của chúng. |
| [`LabelFieldsResponse`](graphdata/dich-vu.md#labelfieldsresponsejava) | `graphdata/web` | Màn hình sửa đỉnh, cạnh cần biết thuộc tính nào bắt buộc, thuộc tính nào không sửa được. |
| [`LabelPropagation`](algorithm/toan-do-thi.md#labelpropagationjava) | `algorithm/olap/community` | Tìm nhóm bằng cách lan nhãn: ban đầu mỗi đỉnh một nhãn riêng, rồi mỗi đỉnh theo nhãn phổ biến quanh nó. |
| [`LabelReader`](graphdata/doc.md#labelreaderjava) | `graphdata/read` | Đọc những đỉnh hoặc những cạnh của một loại: tìm theo điều kiện, đọc từng đoạn, đếm. |
| [`LabelRemoved`](schema/hop-dong.md#labelremovedjava) | `schema/event` | Vừa xóa một loại. |
| [`LabelRules`](schema/luat.md#labelrulesjava) | `schema/domain` | Luật của một loại đỉnh hoặc loại cạnh mà chỉ cần biết những thuộc tính loại đó dùng. |
| [`LabelSizes`](query/ke-hoach.md#labelsizesjava) | `query/cypher/plan` | Mỗi loại đỉnh, loại cạnh có khoảng bao nhiêu. |
| [`LabelStyles`](schema/luat.md#labelstylesjava) | `schema/domain` | Hình thức của một loại khi vẽ lên màn hình: màu, cỡ, chữ hiện kèm. |
| [`Language`](query/hop-dong.md#languagejava) | `query/model` | Cách người dùng hỏi đồ thị: hai ngôn ngữ truy vấn, và các thuật toán chọn sẵn trên màn hình. |
| [`LazyProperties`](graphdata/ma-hoa.md#lazypropertiesjava) | `graphdata/storage` | Thuộc tính của một đỉnh hoặc cạnh, chỉ được giải mã khi có người xem tới. |
| [`LeaderChanged`](cluster/raft.md#leaderchangedjava) | `cluster/raft` | Khác với [`LeadershipTaken`](cluster/mot-may.md#leadershiptakenjava): sự kiện này phát ở **mọi** máy khi biết có máy chính mới, kể cả khi máy chính là máy khác. |
| [`LeaderOnlySchedules`](cluster/raft.md#leaderonlyschedulesjava) | `cluster/raft` | Trong cụm thì những việc `@Scheduled` chỉ chạy ở máy chính. |
| [`Leadership`](cluster/raft.md#leadershipjava) | `cluster/raft` | Canh xem máy này có được bầu làm máy chính không. |
| [`LeadershipLost`](cluster/mot-may.md#leadershiplostjava) | `cluster/event` | Máy này thôi làm máy chính. |
| [`LeadershipTaken`](cluster/mot-may.md#leadershiptakenjava) | `cluster/event` | Máy này bắt đầu làm máy chính. |
| [`LimitedGraphSession`](execution/hop-dong.md#limitedgraphsessionjava) | `execution/session` | Đồ thị mà một câu truy vấn hoặc thuật toán nhìn thấy: mọi lần đọc, ghi đều bị tính vào `ExecutionBudget`. |
| [`LinkController`](auth/api-va-bao-ve.md#linkcontrollerjava) | `auth/web` | Tài khoản của mình đã nối với tài khoản công ty nào chưa. |
| [`LinkedQuestion`](ai/viet-cau.md#linkedquestionjava) | `ai/ask/domain` | Câu hỏi sau khi đã nhận ra những cái tên có thật trong đồ thị. |
| [`LiveImports`](ingest/viec-nhap.md#liveimportsjava) | `ingest/job/application` | Những việc nhập chạy suốt. |
| [`LocalAlgorithm`](algorithm/may-duyet.md#localalgorithmjava) | `algorithm/oltp/engine` | Một thuật toán đi từ vài đỉnh, đọc đồ thị tới đâu tính tới đó. |
| [`LocalAlgorithms`](algorithm/may-duyet.md#localalgorithmsjava) | `algorithm/oltp/engine` | Mọi thuật toán đi từ vài đỉnh. |
| [`LoginController`](auth/api-va-bao-ve.md#logincontrollerjava) | `auth/web` | Vào, ra, và phiên đăng nhập đang dùng. |
| [`LoginGuard`](auth/dich-vu.md#loginguardjava) | `auth/application` | Tạm khóa một tên khi đăng nhập sai nhiều lần liền, để không dò được mật khẩu. |
| [`LoginRefusedException`](auth/luat-va-bang.md#loginrefusedexceptionjava) | `auth/domain` | Người này có thật nhưng chưa vào được. |
| [`LoginService`](auth/dich-vu.md#loginservicejava) | `auth/application` | Đăng nhập bằng tên và mật khẩu, và cho biết người đã đăng nhập được dùng những gì. |
| [`LogPosition`](cluster/raft.md#logpositionjava) | `cluster/raft` | Các kho đã có mọi thay đổi tới đâu trong nhật ký chung. |
| [`LogTrace`](shared/chung.md#logtracejava) | `shared/runtime` | Dấu gắn vào mọi dòng nhật ký, để từ một dòng lần ra được cả chuỗi việc: nó thuộc yêu cầu HTTP nào hay tác vụ nào, và của ai. |
| [`Louvain`](algorithm/toan-do-thi.md#louvainjava) | `algorithm/olap/community` | Chia nhóm sao cho cạnh nằm trong nhóm nhiều hơn hẳn mức ngẫu nhiên (modularity). |

### M

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Mapping`](ingest/nap.md#mappingjava) | `ingest/load` | Mỗi dòng của nguồn trở thành những đỉnh và cạnh nào. |
| [`MatchPlace`](query/tim-mau.md#matchplacejava) | `query/cypher/match` | Một chỗ trong việc tìm theo một kế hoạch. |
| [`MatchPlan`](query/ke-hoach.md#matchplanjava) | `query/cypher/plan` | Thứ tự các bước để tìm một mẫu, do `Planner` chọn. |
| [`McpConfig`](ai/mcp.md#mcpconfigjava) | `ai/mcp` | Đưa lời dặn trong `resources/ai/mcp.txt` cho máy chủ MCP. |
| [`McpGate`](ai/mcp.md#mcpgatejava) | `ai/mcp` | Cửa MCP đóng cho tới khi quản trị viên mở, vì qua đây dữ liệu đi thẳng tới trợ lý AI mà người dùng tự chọn. |
| [`Member`](auth/luat-va-bang.md#memberjava) | `auth/domain` | Một tài khoản có mặt trong một không gian. |
| [`MemberController`](auth/api-va-bao-ve.md#membercontrollerjava) | `auth/web` | Quản trị không gian giao quyền cho người khác. |
| [`MemberRepository`](auth/luat-va-bang.md#memberrepositoryjava) | `auth/persistence` | Ai là thành viên của không gian nào, và được giao những vai trò gì. |
| [`MemberService`](auth/dich-vu.md#memberservicejava) | `auth/application` | Thành viên và vai trò của từng không gian. |
| [`MemoryGuard`](operations/theo-doi.md#memoryguardjava) | `operations/monitor/application` | Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. |
| [`MemoryInterceptor`](operations/theo-doi.md#memoryinterceptorjava) | `operations/monitor/web` | Sắp hết bộ nhớ thì từ chối yêu cầu mới, để những việc đang chạy còn chạy xong được. |
| [`Merge`](graphdata/kieu.md#mergejava) | `graphdata/model` | Gộp giá trị mới vào giá trị đang có của một thuộc tính. |
| [`MetricsRecorder`](operations/theo-doi.md#metricsrecorderjava) | `operations/monitor/application` | Cứ mười giây ghi lại tình hình máy chủ một lần, nhớ một giờ gần nhất. |
| [`MisplacedPath`](ai/viet-cau.md#misplacedpathjava) | `ai/ask/domain` | Sửa ba kiểu viết sai chỗ mà mô hình nhỏ hay mắc. |
| [`MissingStoreException`](store/kho.md#missingstoreexceptionjava) | `store/error` | Nhật ký nói tới một kho mà máy này không có, nghĩa là máy này thiếu dữ liệu và phải chép lại từ máy khác. |
| [`ModelErrors`](ai/cai-dat.md#modelerrorsjava) | `ai/gateway/integration` | Đổi lỗi của dịch vụ AI thành câu người dùng hiểu được. |
| [`ModelFactory`](ai/cai-dat.md#modelfactoryjava) | `ai/gateway/integration` | Tạo đối tượng Spring AI cho từng mô hình. |
| [`ModelPurpose`](ai/cai-dat.md#modelpurposejava) | `ai/gateway/domain` | Những việc cần tới mô hình. |
| [`ModelSetting`](ai/cai-dat.md#modelsettingjava) | `ai/gateway/domain` | Mô hình dùng cho một việc. |
| [`ModelSettingRepository`](ai/cai-dat.md#modelsettingrepositoryjava) | `ai/gateway/persistence` | Mô hình nào dùng cho việc nào, mỗi mục đích một dòng. |
| [`ModelSettings`](ai/cai-dat.md#modelsettingsjava) | `ai/gateway/application` | Mô hình nào dùng cho việc gì. |
| [`MonitorController`](operations/theo-doi.md#monitorcontrollerjava) | `operations/monitor/web` | Máy chủ đang khỏe hay yếu, đồ thị nào nặng, câu nào đang chạy. |
| [`MonitorService`](operations/theo-doi.md#monitorservicejava) | `operations/monitor/application` | Máy chủ khỏe hay yếu: bộ nhớ, ổ đĩa, cơ sở dữ liệu, và đang bận tới đâu. |
| [`MultiStepWalk`](query/tim-mau.md#multistepwalkjava) | `query/cypher/match` | Đi mẫu nhiều bước như `*1..3`: đi sâu dần, không dùng lại cạnh đã đi. |

### N

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Names`](shared/chung.md#namesjava) | `shared/text` | Kiểm tra và tìm theo tên. |
| [`NameSearch`](query/lich-su.md#namesearchjava) | `query/search` | Hỏi chỉ mục trước; chỉ mục không trả lời được thì dò từng đỉnh, nhưng có chừng mực. |
| [`NamesRequest`](schema/dich-vu.md#namesrequestjava) | `schema/web` | Danh sách tên muốn hỏi. |
| [`Neighborhood`](algorithm/tu-vai-dinh.md#neighborhoodjava) | `algorithm/oltp` | Vùng quanh một đỉnh, loang ra từng lớp (Breadth-First Search). |
| [`NeighborhoodSize`](algorithm/tu-vai-dinh.md#neighborhoodsizejava) | `algorithm/oltp` | Chỉ đếm, không đưa ra danh sách, nên vùng rất lớn cũng đếm được. |
| [`NestedQuery`](query/chay.md#nestedqueryjava) | `query/cypher/run` | `CALL { … }`: với mỗi dòng, chạy trọn câu bên trong rồi ghép từng kết quả của nó vào dòng đó. |
| [`NextClause`](query/chay.md#nextclausejava) | `query/cypher/run` | Dựng phần còn lại của câu, khi đã biết mệnh đề đang dựng để lại những biến nào. |
| [`Node`](query/gia-tri.md#nodejava) | `query/cypher/value` | Đỉnh trong lúc chạy câu. |
| [`NotLeadingException`](store/kho.md#notleadingexceptionjava) | `store/error` | Máy chủ này không còn là máy chính, nên không được ghi nữa. |
| [`NumberColumn`](algorithm/giong-nhau.md#numbercolumnjava) | `algorithm/olap/embedding` | Giá trị của một thuộc tính số, hoặc thời điểm, của mọi đỉnh hay mọi cạnh cùng loại. |

### O

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`OidcSettings`](auth/dich-vu.md#oidcsettingsjava) | `auth/application` | Máy chủ danh tính của công ty: Keycloak, Microsoft Entra, Google… |
| [`OlapCleanupJob`](graphdata/bao-tri.md#olapcleanupjobjava) | `graphdata/maintenance` | Xóa giá trị của một thuộc tính OLAP ở mọi đỉnh. |
| [`OlapCleared`](schema/hop-dong.md#olapclearedjava) | `schema/event` | Mọi giá trị của thuộc tính OLAP này không dùng nữa. |
| [`OlapProperties`](graphdata/chi-muc.md#olappropertiesjava) | `graphdata/olap` | Thuộc tính OLAP: do một chương trình tính ở ngoài ghi vào cho đỉnh có sẵn, không thuộc loại đỉnh nào. |
| [`OneStepQuestion`](ai/viet-cau.md#onestepquestionjava) | `ai/ask/domain` | Câu hỏi đi đúng một bước từ một cái tên có thật: "Nguyễn Thị Thu làm việc ở đâu", "ai làm ở Công ty Đất Lành", "Nguyễn Thị Thu bao nhiêu tuổi". |
| [`OperationRecorder`](query/chay.md#operationrecorderjava) | `query/cypher/run` | Ghi lại các bước của câu trong lúc dựng, để trả lời EXPLAIN và PROFILE. |
| [`Operator`](graphdata/kieu.md#operatorjava) | `graphdata/model` | Cách so sánh trong một điều kiện tìm kiếm. |
| [`OutboxEntry`](graphdata/bao-tri.md#outboxentryjava) | `graphdata/outbox` | Một dòng của bảng CHANGE: những thay đổi của một giao dịch, đang chờ báo ra ngoài. |
| [`OutboxService`](graphdata/bao-tri.md#outboxservicejava) | `graphdata/outbox` | Những thay đổi của đồ thị đang chờ gửi cho hệ thống khác (mẫu *Transactional Outbox*). |

### P

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Page`](shared/chung.md#pagejava) | `shared/paging` | Một trang của danh sách. |
| [`PageRank`](algorithm/toan-do-thi.md#pagerankjava) | `algorithm/olap/centrality` | Đỉnh quan trọng là đỉnh được nhiều đỉnh quan trọng trỏ tới. |
| [`Paging`](shared/chung.md#pagingjava) | `shared/paging` | Trang muốn xem. |
| [`PagingArgument`](web/http.md#pagingargumentjava) | `web/config` | Đọc `?page_no=&page_size=` thành `Paging`, để `Paging` không phải biết tham số trên địa chỉ tên là gì. |
| [`ParallelExecutor`](execution/hop-dong.md#parallelexecutorjava) | `execution/session` | Chạy một câu trên nhiều luồng mà kết quả y như trên một luồng (mẫu *Morsel-Driven Parallelism*). |
| [`ParallelSegment`](query/chay.md#parallelsegmentjava) | `query/cypher/run` | Một đoạn của câu mà nhiều luồng cùng làm được: từ lệnh đầu tới WITH hoặc RETURN đầu tiên phải gom các dòng lại một chỗ. |
| [`PasswordVerifier`](auth/dich-vu.md#passwordverifierjava) | `auth/application` | Kiểm tra tên và mật khẩu người dùng nhập ở màn hình đăng nhập. |
| [`PastImports`](ingest/tu-bang.md#pastimportsjava) | `ingest/relational/domain` | Những gì người dùng đã quyết định ở lần nhập trước: bảng nào thành gì, cột nào nối đi đâu, gọi là gì, theo chiều nào. |
| [`Path`](query/hop-dong.md#pathjava) | `query/model` | Một đường đi: đỉnh, cạnh, đỉnh, cạnh… theo thứ tự đi qua. |
| [`PathBinder`](query/tim-mau.md#pathbinderjava) | `query/cypher/match` | Gom các đỉnh và cạnh vừa tìm được thành một đường đi, gán cho tên đặt trước dấu bằng của mẫu. |
| [`PathCollector`](algorithm/may-duyet.md#pathcollectorjava) | `algorithm/oltp/engine` | Gom các đường tìm được cho tới khi đủ. |
| [`PathSearch`](algorithm/may-duyet.md#pathsearchjava) | `algorithm/oltp/engine` | Tìm mọi đường từ một đỉnh, đi qua lần lượt từng chặng, đường ít cạnh ra trước. |
| [`Pattern`](query/cu-phap.md#patternjava) | `query/cypher/syntax` | Một mẫu đường đi: `nodes[0] edges[0] nodes[1] edges[1] nodes[2]…` |
| [`PatternMatcher`](query/tim-mau.md#patternmatcherjava) | `query/cypher/match` | Tìm mọi chỗ trong đồ thị khớp với mẫu, theo thứ tự của `MatchPlan`: thử một cách, đi tiếp, rồi quay lại thử cách khác (Backtracking). |
| [`PatternParser`](query/cu-phap.md#patternparserjava) | `query/cypher/syntax` | Đọc các mẫu đường đi, ví dụ `(a:người)-[:quen*1..3]->(b)`. |
| [`PatternPaths`](algorithm/tu-vai-dinh.md#patternpathsjava) | `algorithm/oltp` | Đường đi theo mẫu người dùng đặt ra: bước một theo loại cạnh này, bước hai theo loại cạnh kia. |
| [`PendingLogins`](auth/luat-va-bang.md#pendingloginsjava) | `auth/integration` | Những lần đăng nhập đang dở: trình duyệt đã sang máy chủ danh tính và chưa quay về. |
| [`PermissionEvaluator`](auth/dich-vu.md#permissionevaluatorjava) | `auth/application` | Người hiện tại được làm gì. |
| [`PermissionService`](auth/hop-dong.md#permissionservicejava) | `auth/api` | Người hiện tại được làm gì. |
| [`PersonalizedRanking`](algorithm/tu-vai-dinh.md#personalizedrankingjava) | `algorithm/oltp` | Gợi ý đỉnh liên quan: tưởng tượng một người đi ngẫu nhiên từ đỉnh xuất phát, đỉnh nào hay được ghé thì điểm cao. |
| [`PlanAdvisor`](query/ke-hoach.md#planadvisorjava) | `query/cypher/plan` | Gom lời khuyên để người viết sửa câu hoặc thêm chỉ mục cho nhanh hơn. |
| [`PlanDraft`](query/ke-hoach.md#plandraftjava) | `query/cypher/plan` | Một bản kế hoạch đang viết dở: đã biết những biến nào, còn những cạnh và điều kiện nào chưa xét. |
| [`Planner`](query/ke-hoach.md#plannerjava) | `query/cypher/plan` | Chọn thứ tự tìm một mẫu theo chi phí (Cost-Based Optimizer). |
| [`PlanOperation`](query/ke-hoach.md#planoperationjava) | `query/cypher/profile` | Một bước của câu, để cho người dùng xem câu chạy thế nào. |
| [`PlanWriter`](ingest/tu-bang.md#planwriterjava) | `ingest/relational/domain` | Đổi phương án đã duyệt thành câu lệnh khai báo cấu trúc và một ánh xạ nhập cho từng bảng. |
| [`Procedure`](query/cu-phap.md#procedurejava) | `query/cypher/syntax` | Những thủ tục có sẵn, gọi bằng `CALL tên()`. |
| [`ProfileController`](auth/api-va-bao-ve.md#profilecontrollerjava) | `auth/web` | Mỗi người xem và sửa hồ sơ của chính mình. |
| [`ProfileMeter`](query/ke-hoach.md#profilemeterjava) | `query/cypher/profile` | Đo từng bước khi câu chạy bằng PROFILE. |
| [`Projection`](query/chay.md#projectionjava) | `query/cypher/run` | Một mệnh đề WITH hoặc RETURN đã kiểm tra xong, sẵn sàng để chạy. |
| [`ProjectionBuilder`](query/chay.md#projectionbuilderjava) | `query/cypher/run` | Dựng WITH và RETURN. |
| [`Prompt`](ai/cai-dat.md#promptjava) | `ai/gateway/domain` | Lời dặn cho mô hình ở từng việc. |
| [`Property`](schema/kieu.md#propertyjava) | `schema/model` | Một thuộc tính được dùng trong một loại đỉnh hoặc loại cạnh. |
| [`PropertyIndexController`](schema/dich-vu.md#propertyindexcontrollerjava) | `schema/web` | Xem và dựng lại chỉ mục. |
| [`PropertyKey`](schema/kieu.md#propertykeyjava) | `schema/model` | Khai báo một thuộc tính. |
| [`PropertyKeyController`](schema/dich-vu.md#propertykeycontrollerjava) | `schema/web` | Khai báo thuộc tính của một đồ thị. |
| [`PropertyMerger`](graphdata/ghi.md#propertymergerjava) | `graphdata/write` | Gộp giá trị mới với giá trị đang có: theo khai báo của thuộc tính (cộng dồn, lấy lớn nhất…), hoặc theo cách người gọi yêu cầu. |
| [`PropertyRules`](schema/luat.md#propertyrulesjava) | `schema/domain` | Luật của một thuộc tính mà chỉ nhìn lời khai báo là biết đúng hay sai, không cần biết trong schema còn gì khác. |
| [`PropertyValidator`](graphdata/ghi.md#propertyvalidatorjava) | `graphdata/write` | Kiểm tra thuộc tính trước khi ghi: có khai báo không, đúng kiểu không, có đủ những thuộc tính bắt buộc không. |
| [`Proposal`](ai/rut-trich.md#proposaljava) | `ai/extract/domain` | Một lần đề xuất đỉnh và cạnh, chờ người duyệt. |
| [`ProposalController`](ai/rut-trich.md#proposalcontrollerjava) | `ai/extract/web` | Dựng đồ thị từ văn bản, có người duyệt. |
| [`ProposalItem`](ai/rut-trich.md#proposalitemjava) | `ai/extract/domain` | Một đỉnh hoặc một cạnh được đề xuất. |
| [`ProposalItemRepository`](ai/rut-trich.md#proposalitemrepositoryjava) | `ai/extract/persistence` | Từng đỉnh và cạnh mà mô hình đề xuất, chờ người dùng duyệt. |
| [`ProposalMerger`](ai/rut-trich.md#proposalmergerjava) | `ai/extract/domain` | Gom những gì tìm thấy ở từng đoạn thành các mục đề xuất: cùng một đỉnh được nhắc nhiều lần thì chỉ thành một mục. |
| [`ProposalRepository`](ai/rut-trich.md#proposalrepositoryjava) | `ai/extract/persistence` | Mỗi dòng là một lần nhờ mô hình đọc văn bản để đề xuất đỉnh và cạnh. |
| [`ProposalReviewService`](ai/rut-trich.md#proposalreviewservicejava) | `ai/extract/application` | Người dùng xem từng mục của đề xuất, sửa lại, rồi nhận hoặc loại. |
| [`ProposalService`](ai/rut-trich.md#proposalservicejava) | `ai/extract/application` | Các đề xuất đang có: ai được xem, đếm các mục, và xóa. |
| [`ProposalValidator`](ai/rut-trich.md#proposalvalidatorjava) | `ai/extract/domain` | So từng mục đề xuất với schema và dữ liệu lúc này: ghi được chưa, và đã có sẵn trong đồ thị chưa. |
| [`ProposalWriter`](ai/rut-trich.md#proposalwriterjava) | `ai/extract/application` | Ghi những mục đã được duyệt vào đồ thị, bằng quyền của người duyệt. |
| [`Provider`](ai/cai-dat.md#providerjava) | `ai/gateway/domain` | Cách nói chuyện với dịch vụ mô hình. |
| [`PublishConfig`](ingest/ra-ngoai.md#publishconfigjava) | `ingest/publish/integration` | Thay bộ nghe mặc định của Spring Kafka bằng một bộ không ghi gì, vì bộ mặc định ghi ID của đỉnh vào nhật ký khi gửi hỏng. |

### Q

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Query`](query/hop-dong.md#queryjava) | `query/model` | Một câu cần chạy. |
| [`QueryAnswer`](query/hop-dong.md#queryanswerjava) | `query/application` | Gom kết quả của một câu, rồi trình bày thành ba dạng: hình, bảng và JSON. |
| [`QueryContext`](query/chay.md#querycontextjava) | `query/cypher/run` | Đồ nghề chung của một câu đang chạy. |
| [`QueryController`](query/hop-dong.md#querycontrollerjava) | `query/web` | Chạy câu Gremlin và Cypher, xem lại những câu đã chạy. |
| [`QueryEngine`](query/hop-dong.md#queryenginejava) | `query/api` | Hiểu và chạy một ngôn ngữ truy vấn. |
| [`QueryEngines`](query/hop-dong.md#queryenginesjava) | `query/application` | Chọn đúng bộ máy cho ngôn ngữ của câu. |
| [`QueryHistory`](query/lich-su.md#queryhistoryjava) | `query/domain` | Một lần chạy câu truy vấn. |
| [`QueryHistoryRepository`](query/lich-su.md#queryhistoryrepositoryjava) | `query/persistence` | Lịch sử các câu đã chạy, cùng vài con số tổng hợp cho màn hình thống kê. |
| [`QueryJournal`](query/hop-dong.md#queryjournaljava) | `query/api` | Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán vào lịch sử. |
| [`QueryLimits`](execution/chay.md#querylimitsjava) | `execution/runtime` | Mức dùng tối đa của một câu truy vấn. |
| [`QueryLog`](query/hop-dong.md#querylogjava) | `query/application` | Ghi lại mỗi lần chạy câu truy vấn hoặc thuật toán, để người dùng xem lại. |
| [`QueryMemory`](query/gia-tri.md#querymemoryjava) | `query/cypher/value` | Ước lượng chỗ trong bộ nhớ mà một câu đang chiếm, để một câu không ăn hết bộ nhớ máy chủ. |
| [`QueryPipeline`](query/chay.md#querypipelinejava) | `query/cypher/run` | Nối các mệnh đề của một câu thành chuỗi nơi nhận. |
| [`QueryPlan`](query/hop-dong.md#queryplanjava) | `query/model` | Câu được chạy thế nào: qua những bước nào, bước nào tốn nhất. |
| [`QueryService`](query/hop-dong.md#queryservicejava) | `query/application` | Chạy câu truy vấn, ngay hoặc ở nền, và nhớ lại những câu đã chạy. |
| [`QueryShape`](query/lich-su.md#queryshapejava) | `query/domain` | Dạng chung của một câu: câu đó sau khi thay các giá trị cụ thể bằng dấu hỏi. |
| [`QueryStatistics`](query/hop-dong.md#querystatisticsjava) | `query/api` | Câu truy vấn và thuật toán nào tốn thời gian của máy chủ nhất, tính trên lịch sử chạy của mọi người. |
| [`QueryTask`](query/hop-dong.md#querytaskjava) | `query/application` | Chạy một câu truy vấn ở nền. |
| [`QueryWriter`](ai/viet-cau.md#querywriterjava) | `ai/ask/application` | Nhờ mô hình viết câu truy vấn từ câu hỏi bằng lời. |
| [`QuotedNames`](ai/viet-cau.md#quotednamesjava) | `ai/ask/domain` | Bọc dấu ` cho những tên trong câu Cypher có khoảng trắng, gạch ngang hay ký tự lạ, như `nhân vật`. |

### R

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`RaftCluster`](cluster/raft.md#raftclusterjava) | `cluster/raft` | Xem và đổi thành phần của cụm. |
| [`RaftNode`](cluster/raft.md#raftnodejava) | `cluster/raft` | Máy này trong cụm: gửi thay đổi vào nhật ký chung và biết ai đang là máy chính. |
| [`RaftOptions`](cluster/raft.md#raftoptionsjava) | `cluster/raft` | Cấu hình của Ratis. |
| [`RandomWalks`](algorithm/duong-di-va-cau-truc.md#randomwalksjava) | `algorithm/olap/path` | Từ mỗi đỉnh, đi vài lượt ngẫu nhiên theo cạnh và ghi lại đường đi. |
| [`ReadClauseBuilder`](query/chay.md#readclausebuilderjava) | `query/cypher/run` | Dựng những mệnh đề chỉ đọc: MATCH, UNWIND và các lệnh `CALL db.…` liệt kê tên. |
| [`ReadContext`](graphdata/doc.md#readcontextjava) | `graphdata/read` | Những gì mọi phần của một lần đọc dùng chung. |
| [`ReadSession`](graphdata/phien.md#readsessionjava) | `graphdata/session` | Một lần đọc đồ thị. |
| [`ReasoningFilter`](ai/cai-dat.md#reasoningfilterjava) | `ai/gateway/integration` | Bỏ phần suy nghĩ mà vài mô hình viết ra trước câu trả lời, trong cặp `<think>` và `</think>`. |
| [`Relationship`](query/gia-tri.md#relationshipjava) | `query/cypher/value` | Cạnh trong lúc chạy câu. |
| [`Replica`](store/kho.md#replicajava) | `store/engine` | Bản sao ở máy này của các kho, làm theo từng thay đổi trong nhật ký chung. |
| [`RequestCache`](web/http.md#requestcachejava) | `web/api` | Những gì yêu cầu đang xử lý đã hỏi rồi thì không hỏi lại (mẫu Identity Map). |
| [`RequestId`](web/http.md#requestidjava) | `web/api` | Mã của một yêu cầu HTTP. |
| [`RequestTraceFilter`](web/http.md#requesttracefilterjava) | `web/config` | Đứng ngoài cùng: đặt mã cho từng yêu cầu. |
| [`ResultPart`](graphdata/hop-dong.md#resultpartjava) | `graphdata/api` | Một khúc của một kết quả tìm kiếm lớn. |
| [`ResultRows`](graphdata/chi-muc.md#resultrowsjava) | `graphdata/olap` | Cách xếp kết quả thuật toán thành dòng trong bảng OLAP. |
| [`ResultSender`](query/chay.md#resultsenderjava) | `query/cypher/operator` | Đưa các dòng của RETURN cho bên hỏi. |
| [`ResultSlice`](graphdata/kieu.md#resultslicejava) | `graphdata/model` | Một phần của một kết quả lớn. |
| [`ResultStore`](graphdata/dich-vu.md#resultstorejava) | `graphdata/application` | Kết quả của những thuật toán tính trên toàn đồ thị. |
| [`RetainedMemory`](query/gia-tri.md#retainedmemoryjava) | `query/cypher/value` | Phần bộ nhớ của những dòng và giá trị mà một bước đang giữ lại. |
| [`RingsAndRays`](algorithm/tu-vai-dinh.md#ringsandraysjava) | `algorithm/oltp` | Các hình đặc biệt quanh một đỉnh: vòng khép kín, đường tỏa ra tới tận cùng, chỗ hai đỉnh gặp nhau. |
| [`Role`](auth/luat-va-bang.md#rolejava) | `auth/domain` | Vai trò trong một không gian: một nhóm quyền đặt tên sẵn để giao cho nhiều người. |
| [`RoleController`](auth/api-va-bao-ve.md#rolecontrollerjava) | `auth/web` | Quản trị không gian đặt ra các vai trò. |
| [`RoleRepository`](auth/luat-va-bang.md#rolerepositoryjava) | `auth/persistence` | Các vai trò của từng không gian, kèm những quyền mà vai trò đó cho. |
| [`RoleService`](auth/dich-vu.md#roleservicejava) | `auth/application` | Các vai trò mà quản trị không gian tự đặt ra. |
| [`Row`](query/gia-tri.md#rowjava) | `query/cypher/value` | Một dòng đang đi qua các mệnh đề: tên biến và giá trị. |
| [`RowConsumer`](query/chay.md#rowconsumerjava) | `query/cypher/operator` | Nơi nhận các dòng mà mệnh đề phía trước đưa ra. |
| [`RowReader`](ingest/dinh-dang.md#rowreaderjava) | `ingest/format` | Đang đọc một nguồn. |
| [`RowScanner`](graphdata/ma-hoa.md#rowscannerjava) | `graphdata/storage` | Đọc các dòng của kho thành `Stream`, bên nhận lấy tới đâu thì đọc tới đó chứ không nạp hết vào bộ nhớ. |
| [`RowWriter`](ingest/nap.md#rowwriterjava) | `ingest/load` | Biến từng dòng của nguồn thành đỉnh và cạnh, theo ánh xạ và theo schema ở thời điểm ghi. |
| [`RunningWork`](execution/hop-dong.md#runningworkjava) | `execution/api` | Những việc đang chạy trên các đồ thị. |
| [`RunningWorkRegistry`](execution/chay.md#runningworkregistryjava) | `execution/runtime` | Những câu truy vấn và thuật toán đang chạy, để quản trị xem và dừng khi cần. |

### S

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`SampleController`](ingest/ra-ngoai.md#samplecontrollerjava) | `ingest/sample/web` | Một địa chỉ duy nhất: nạp dữ liệu mẫu vào đồ thị. |
| [`SampleService`](ingest/ra-ngoai.md#sampleservicejava) | `ingest/sample/application` | Nạp dữ liệu mẫu. |
| [`SavedQuery`](query/lich-su.md#savedqueryjava) | `query/domain` | Câu hay dùng mà một người lưu lại cho một đồ thị. |
| [`SavedQueryController`](query/hop-dong.md#savedquerycontrollerjava) | `query/web` | Các câu hay dùng. |
| [`SavedQueryRepository`](query/lich-su.md#savedqueryrepositoryjava) | `query/persistence` | Các câu truy vấn mà mỗi người lưu lại để dùng sau. |
| [`SavedQueryService`](query/hop-dong.md#savedqueryservicejava) | `query/application` | Các câu hay dùng của người đang gọi. |
| [`Schema`](schema/kieu.md#schemajava) | `schema/model` | Toàn bộ khai báo của một đồ thị tại một phiên bản. |
| [`SchemaCatalog`](schema/hop-dong.md#schemacatalogjava) | `schema/api` | Schema của từng đồ thị. |
| [`SchemaChangeListener`](graphdata/bao-tri.md#schemachangelistenerjava) | `graphdata/maintenance` | Khi schema đổi thì dữ liệu có sẵn phải đổi theo. |
| [`SchemaCopies`](schema/hop-dong.md#schemacopiesjava) | `schema/api` | Chép nguyên schema của một đồ thị ra ngoài và đưa trở lại, dùng cho sao lưu và khôi phục. |
| [`SchemaCopyService`](schema/dich-vu.md#schemacopyservicejava) | `schema/application` | Chép nguyên schema, kể cả số hiệu: sang đồ thị khác, vào bản sao lưu, và từ bản sao lưu trở lại. |
| [`SchemaCounter`](schema/luat.md#schemacounterjava) | `schema/domain` | Số hiệu đã cấp tới đâu trong một đồ thị. |
| [`SchemaCounterRepository`](schema/dich-vu.md#schemacounterrepositoryjava) | `schema/persistence` | Bộ đếm để cấp số cho các loại và thuộc tính. |
| [`SchemaDraft`](schema/luat.md#schemadraftjava) | `schema/domain` | Bản nháp của schema trong một lần đổi. |
| [`SchemaExamples`](ai/viet-cau.md#schemaexamplesjava) | `ai/ask/domain` | Vài câu Cypher mẫu viết bằng chính các loại của đồ thị đang hỏi. |
| [`SchemaForms`](schema/luat.md#schemaformsjava) | `schema/domain` | Những gì người dùng gửi lên để khai báo. |
| [`SchemaJob`](graphdata/bao-tri.md#schemajobjava) | `graphdata/maintenance` | Một tác vụ nền sửa dữ liệu có sẵn cho khớp với một thay đổi của schema. |
| [`SchemaJobConfiguration`](graphdata/bao-tri.md#schemajobconfigurationjava) | `graphdata/maintenance` | Các tác vụ đi theo thay đổi của schema. |
| [`SchemaLifecycle`](schema/dich-vu.md#schemalifecyclejava) | `schema/application` | Schema sinh ra và mất đi cùng đồ thị. |
| [`SchemaReader`](schema/dich-vu.md#schemareaderjava) | `schema/application` | Đọc schema và nhớ lại bản đã đọc, vì câu truy vấn nào cũng cần tới nó. |
| [`SchemaRow`](schema/dich-vu.md#schemarowjava) | `schema/persistence` | Một khai báo như nó nằm trong SQL. |
| [`SchemaRowRepository`](schema/dich-vu.md#schemarowrepositoryjava) | `schema/persistence` | Mỗi thuộc tính, loại đỉnh, loại cạnh và chỉ mục của một đồ thị là một dòng. |
| [`SchemaScript`](schema/kich-ban.md#schemascriptjava) | `schema/script` | Đọc và viết câu lệnh schema kiểu HugeGraph, ví dụ `graph.schema().propertyKey('tên').asText().ifNotExist().create()`. |
| [`SchemaScriptController`](schema/dich-vu.md#schemascriptcontrollerjava) | `schema/web` | Schema dưới dạng câu lệnh và dưới dạng hình. |
| [`SchemaScriptParser`](schema/kich-ban.md#schemascriptparserjava) | `schema/script` | Đọc câu lệnh schema thành từng lệnh, mỗi lệnh là một chuỗi lời gọi nối nhau. |
| [`SchemaScriptWriter`](schema/kich-ban.md#schemascriptwriterjava) | `schema/script` | Viết cả schema thành câu lệnh. |
| [`SchemaService`](schema/dich-vu.md#schemaservicejava) | `schema/application` | Đọc và đổi schema của một đồ thị. |
| [`SchemaStorage`](schema/dich-vu.md#schemastoragejava) | `schema/persistence` | Cất schema trong SQL: mỗi thuộc tính, mỗi loại là một dòng `SchemaRow`, phần khai báo viết bằng JSON. |
| [`SchemaSuggester`](ai/rut-trich.md#schemasuggesterjava) | `ai/extract/application` | Nhờ mô hình đọc văn bản mẫu và gợi ý schema. |
| [`SchemaTemplate`](schema/luat.md#schematemplatejava) | `schema/domain` | Câu lệnh schema được lưu lại để dùng cho nhiều đồ thị trong cùng không gian. |
| [`SchemaTemplateController`](schema/dich-vu.md#schematemplatecontrollerjava) | `schema/web` | Các mẫu cấu trúc của một không gian. |
| [`SchemaTemplateRepository`](schema/dich-vu.md#schematemplaterepositoryjava) | `schema/persistence` | Các mẫu schema mà người dùng lưu lại để dùng cho đồ thị khác. |
| [`SchemaTemplateService`](schema/dich-vu.md#schematemplateservicejava) | `schema/application` | Giữ các mẫu cấu trúc. |
| [`SchemaText`](ai/viet-cau.md#schematextjava) | `ai/ask/domain` | Viết schema thành chữ cho mô hình đọc. |
| [`SchemaViews`](schema/dich-vu.md#schemaviewsjava) | `schema/web` | Schema dưới dạng trả về cho giao diện. |
| [`ScriptCall`](schema/kich-ban.md#scriptcalljava) | `schema/script` | Một lần gọi trong câu lệnh schema, ví dụ `properties('tên', 'tuổi')`. |
| [`ScriptForms`](schema/kich-ban.md#scriptformsjava) | `schema/script` | Đổi các lời gọi của một lệnh `create()` thành mẫu khai báo, giống hệt mẫu mà giao diện gửi lên. |
| [`ScriptWords`](schema/kich-ban.md#scriptwordsjava) | `schema/script` | Mỗi giá trị trong schema ứng với từ nào trong câu lệnh, ví dụ `asText` là `DataType.TEXT`. |
| [`Search`](graphdata/kieu.md#searchjava) | `graphdata/model` | Tìm đỉnh hoặc cạnh thỏa mọi điều kiện. |
| [`SearchEstimate`](graphdata/kieu.md#searchestimatejava) | `graphdata/model` | Tìm theo một số điều kiện thì phải đọc chừng nào. |
| [`SearchService`](query/gremlin.md#searchservicejava) | `query/gremlin` | Tìm đỉnh theo từ, dùng chỉ mục SEARCH: `g.call('search', ['label': 'người', 'key': 'tên', 'text': 'nguyen'])`. |
| [`SearchSplitter`](query/tim-mau.md#searchsplitterjava) | `query/cypher/match` | Chia việc tìm mẫu thành nhiều chỗ (`MatchPlace`) để dừng được ở bất cứ đâu và để nhiều luồng cùng làm. |
| [`SearchStart`](query/ke-hoach.md#searchstartjava) | `query/cypher/plan` | Một chỗ bắt đầu tìm được: một đỉnh hoặc một cạnh của mẫu. |
| [`SearchStep`](query/gremlin.md#searchstepjava) | `query/gremlin` | Bước V() hoặc E() đã gộp các điều kiện has() đứng sau, để tìm bằng chỉ mục. |
| [`SearchStrategy`](query/gremlin.md#searchstrategyjava) | `query/gremlin` | Sửa câu trước khi TinkerPop chạy: chặn bước không được phép, kiểm tra tên loại và tên thuộc tính, và gộp các bước has() vào bước tìm đứng ngay trước để tìm được bằng chỉ mục thay vì đọc hết đồ thị. |
| [`Secrets`](shared/chung.md#secretsjava) | `shared/security` | Mã hóa những bí mật phải lưu lại để dùng, như mật khẩu của nguồn dữ liệu hay khóa của dịch vụ AI. |
| [`SecurityConfig`](auth/api-va-bao-ve.md#securityconfigjava) | `auth/security` | Hai lớp canh cửa. |
| [`SemanticChecker`](query/cu-phap.md#semanticcheckerjava) | `query/cypher/check` | Kiểm tra câu trước khi chạy: biến chưa có, loại hay thuộc tính chưa khai báo, hàm gộp đặt sai chỗ. |
| [`ServerController`](operations/theo-doi.md#servercontrollerjava) | `operations/monitor/web` | Các máy chủ trong cụm. |
| [`SessionService`](auth/dich-vu.md#sessionservicejava) | `auth/application` | Phiên đăng nhập trên trình duyệt, chung cho mọi cách đăng nhập: mở, đóng, và để không bao lâu thì hết. |
| [`ShortestPathCounter`](algorithm/toan-do-thi.md#shortestpathcounterjava) | `algorithm/olap/centrality` | Đếm có bao nhiêu đường ngắn nhất đi qua từng đỉnh (thuật toán Brandes). |
| [`ShortestPathFinder`](query/tim-mau.md#shortestpathfinderjava) | `query/cypher/match` | Tìm đường ngắn nhất giữa hai đỉnh đã biết, chỉ đi qua những cạnh và đỉnh đạt điều kiện của câu. |
| [`ShortestPaths`](execution/hop-dong.md#shortestpathsjava) | `execution/traversal` | Tìm những đường ít cạnh nhất giữa hai đỉnh. |
| [`ShortestPlanner`](query/ke-hoach.md#shortestplannerjava) | `query/cypher/plan` | Soạn bước tìm đường ngắn nhất. |
| [`ShownProperties`](graphdata/doc.md#shownpropertiesjava) | `graphdata/read` | Thuộc tính của một đỉnh hoặc cạnh, trừ những thuộc tính bị giấu. |
| [`ShownResults`](graphdata/chi-muc.md#shownresultsjava) | `graphdata/olap` | Kết quả tính toán cần hiện trên đỉnh như thuộc tính: của thuật toán chạy trong máy chủ, và của chương trình bên ngoài ghi vào. |
| [`SimilarController`](algorithm/dich-vu.md#similarcontrollerjava) | `algorithm/web` | Hai địa chỉ của chức năng "Tìm mục giống": tính vector cho cả đồ thị, và hỏi những đỉnh giống một đỉnh. |
| [`Similarities`](algorithm/duong-di-va-cau-truc.md#similaritiesjava) | `algorithm/olap/structure` | Với mỗi đỉnh, tìm những đỉnh có hàng xóm giống nó nhất. |
| [`Similarity`](algorithm/tu-vai-dinh.md#similarityjava) | `algorithm/oltp` | Tìm những đỉnh có phần lớn hàng xóm trùng với một đỉnh cho trước. |
| [`SimilarityAspect`](algorithm/giong-nhau.md#similarityaspectjava) | `algorithm/similar` | Giống nhau về mặt nào. |
| [`SimilarityScorer`](algorithm/giong-nhau.md#similarityscorerjava) | `algorithm/similar` | Chấm các vector khác giống vector này tới đâu: mỗi mặt một điểm từ 0 tới 1, điểm chung là trung bình các mặt. |
| [`SimilarResult`](algorithm/giong-nhau.md#similarresultjava) | `algorithm/similar` | Các đỉnh giống một đỉnh cho trước. |
| [`SimilarSearch`](algorithm/giong-nhau.md#similarsearchjava) | `algorithm/similar` | Một lần tìm đỉnh giống một đỉnh cho trước: chấm điểm mọi đỉnh cùng loại, rồi nói rõ những đỉnh đứng đầu giống ở đâu. |
| [`SimilarService`](algorithm/dich-vu.md#similarservicejava) | `algorithm/application` | Tìm đỉnh giống một đỉnh cho trước, bằng các vector mà thuật toán `AlgorithmResults.VECTORS` đã tính. |
| [`SingleServer`](cluster/mot-may.md#singleserverjava) | `cluster/single` | Chỉ có một máy chủ: nó luôn là máy chính. |
| [`SkipLimit`](query/chay.md#skiplimitjava) | `query/cypher/operator` | SKIP và LIMIT: bỏ những dòng đầu, rồi chỉ đưa đi tiếp đủ số dòng cần. |
| [`SnapshotReader`](store/kho.md#snapshotreaderjava) | `store/session` | Đọc kho qua một *ảnh chụp* của RocksDB: từ lúc mở tới lúc đóng luôn thấy đúng dữ liệu của một thời điểm, dù người khác đang ghi. |
| [`Sorting`](query/chay.md#sortingjava) | `query/cypher/operator` | ORDER BY. |
| [`Source`](ingest/noi-nguon.md#sourcejava) | `ingest/connector` | Cách đọc một loại nguồn dữ liệu. |
| [`SourceRow`](ingest/dinh-dang.md#sourcerowjava) | `ingest/format` | Một dòng đọc được từ nguồn. |
| [`SourceRowView`](ingest/nguon-khai-bao.md#sourcerowviewjava) | `ingest/web` | Một dòng của nguồn để hiện lên màn hình: xem thử nguồn, và xem những dòng không nhập được. |
| [`Space`](catalog/luat-va-bang.md#spacejava) | `catalog/domain` | Nhóm nhiều đồ thị. |
| [`SpaceAccess`](auth/hop-dong.md#spaceaccessjava) | `auth/model` | Một người được làm gì trong một không gian. |
| [`SpaceController`](catalog/dich-vu.md#spacecontrollerjava) | `catalog/web` | Controller trong dự án này luôn mỏng: đọc yêu cầu, gọi service, xếp kết quả thành JSON. |
| [`SpaceDeleted`](catalog/hop-dong.md#spacedeletedjava) | `catalog/event` | Không gian vừa bị xóa. |
| [`SpaceRepository`](catalog/luat-va-bang.md#spacerepositoryjava) | `catalog/persistence` | Các không gian đồ thị. |
| [`SpaceRoles`](auth/dich-vu.md#spacerolesjava) | `auth/application` | Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa. |
| [`SpaceRoleService`](auth/hop-dong.md#spaceroleservicejava) | `auth/api` | Quyền đi theo không gian và đồ thị: có từ lúc tạo, mất khi bị xóa. |
| [`SpaceService`](catalog/dich-vu.md#spaceservicejava) | `catalog/application` | Các việc với không gian đồ thị: tạo, sửa, xóa, và giới hạn số đồ thị bên trong. |
| [`SpanningTree`](algorithm/duong-di-va-cau-truc.md#spanningtreejava) | `algorithm/olap/structure` | Bộ khung của đồ thị: giữ ít cạnh nhất mà những đỉnh vốn nối được với nhau vẫn nối được, và tổng trọng số nhỏ nhất (Kruskal). |
| [`Splitter`](ingest/nap.md#splitterjava) | `ingest/load` | Chia một đợt dòng thành nhiều phần ghi được cùng lúc. |
| [`SqlFence`](cluster/raft.md#sqlfencejava) | `cluster/raft` | Bảng SQL không đi qua nhật ký chung mà nằm ở một PostgreSQL dùng chung, nên phải chặn riêng: chỉ máy chính được ghi, kể cả khi máy chính cũ vẫn sống và chưa biết mình đã bị thay. |
| [`StartedImports`](ingest/tu-bang.md#startedimportsjava) | `ingest/relational/web` | Những việc nhập vừa được lập và cho chạy, để giao diện theo dõi từng việc. |
| [`StartFinder`](query/tim-mau.md#startfinderjava) | `query/cypher/match` | Tìm chỗ bắt đầu của mẫu: những đỉnh hoặc cạnh lấy thẳng từ kho, theo ID, theo loại và theo chỉ mục. |
| [`StartVertices`](algorithm/dich-vu.md#startverticesjava) | `algorithm/application` | Hiểu tên ở những ô chọn đỉnh. |
| [`StatisticsController`](graphdata/dich-vu.md#statisticscontrollerjava) | `graphdata/web` | Số đỉnh, số cạnh và dung lượng của một đồ thị. |
| [`StatisticsResponse`](graphdata/dich-vu.md#statisticsresponsejava) | `graphdata/web` | Câu trả lời của trang Tổng quan: mỗi loại có bao nhiêu, dung lượng bao nhiêu, đếm lúc nào. |
| [`Status`](schema/kieu.md#statusjava) | `schema/model` | Trạng thái của một loại hoặc một chỉ mục. |
| [`StoreCleaner`](catalog/dich-vu.md#storecleanerjava) | `catalog/application` | Xóa thư mục của những kho đã bỏ. |
| [`StoreClosedException`](store/kho.md#storeclosedexceptionjava) | `store/error` | Kho đã đóng: đồ thị vừa bị xóa, vừa được thay kho mới, hoặc cả máy chủ đang tắt. |
| [`StoredElement`](graphdata/ma-hoa.md#storedelementjava) | `graphdata/storage` | Một đỉnh hoặc cạnh kèm những gì cần để ghi xuống. |
| [`StoreEngine`](store/kho.md#storeenginejava) | `store/engine` | Cấu hình RocksDB dùng chung, để mọi đồ thị cùng nằm trong một giới hạn bộ nhớ. |
| [`StoreException`](store/kho.md#storeexceptionjava) | `store/error` | Lỗi khi đọc hoặc ghi xuống đĩa. |
| [`StoreProperties`](store/kho.md#storepropertiesjava) | `store/config` | Các cài đặt có tiền tố `graph.store`. |
| [`StoreReader`](store/kho.md#storereaderjava) | `store/session` | Đọc các bảng của một đồ thị. |
| [`StoreStateMachine`](cluster/raft.md#storestatemachinejava) | `cluster/raft` | Nối Raft với các kho: Raft quyết định thứ tự các thay đổi, lớp này làm theo từng cái một. |
| [`StoreSessions`](store/kho.md#storesessionsjava) | `store/session` | Mở ảnh chụp và giao dịch, thử lại và phát lại nhật ký. |
| [`StoreTransaction`](store/kho.md#storetransactionjava) | `store/session` | Một giao dịch ghi. |
| [`SubgraphMatch`](algorithm/duong-di-va-cau-truc.md#subgraphmatchjava) | `algorithm/olap/structure` | Tìm mọi chỗ trong đồ thị khớp với một mẫu nhỏ. |
| [`SuggestedSchema`](ai/rut-trich.md#suggestedschemajava) | `ai/extract/domain` | Mẫu để mô hình điền khi đọc văn bản và gợi ý cấu trúc đồ thị. |
| [`SuggestedSchemaScript`](ai/rut-trich.md#suggestedschemascriptjava) | `ai/extract/domain` | Viết câu lệnh schema từ những gì mô hình đã điền, bỏ qua những loại đồ thị đã có. |
| [`Surroundings`](query/lich-su.md#surroundingsjava) | `query/domain` | Một đỉnh và những gì nối với nó, để kể cho người xem. |
| [`SurroundingsCollector`](ai/tra-loi.md#surroundingscollectorjava) | `ai/answer/application` | Loang ra từng bước quanh vài đỉnh, gom các cạnh gặp được vào hình. |

### T

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`Table`](store/kho.md#tablejava) | `store/model` | Các bảng của một đồ thị. |
| [`TableMetadataReader`](ingest/noi-nguon.md#tablemetadatareaderjava) | `ingest/connector` | Hỏi cơ sở dữ liệu xem một bảng có những cột nào, khóa nào. |
| [`Task`](task/tac-vu.md#taskjava) | `task/model` | Một tác vụ nền. |
| [`TaskCancelled`](task/tac-vu.md#taskcancelledjava) | `task/event` | Người dùng vừa hủy tác vụ này, trong cùng giao dịch. |
| [`TaskController`](task/tac-vu.md#taskcontrollerjava) | `task/web` | Địa chỉ API của màn hình Tác vụ: danh sách, chi tiết, hủy, xóa. |
| [`TaskFilter`](task/tac-vu.md#taskfilterjava) | `task/persistence` | Điều kiện tìm tác vụ của một đồ thị. |
| [`TaskHandler`](task/tac-vu.md#taskhandlerjava) | `task/api` | Miền ở trên viết lớp thực hiện interface này để có thêm một loại tác vụ. |
| [`TaskRepository`](task/tac-vu.md#taskrepositoryjava) | `task/persistence` | Mỗi lần đổi trạng thái đều kèm điều kiện về trạng thái cũ, nên hai bên cùng đổi thì chỉ một bên thắng. |
| [`TaskRun`](task/tac-vu.md#taskrunjava) | `task/api` | Một lần chạy của tác vụ, đưa cho `TaskHandler`. |
| [`TaskRunner`](task/tac-vu.md#taskrunnerjava) | `task/application` | Lấy tác vụ trong hàng đợi ra chạy. |
| [`TasksDeleted`](task/tac-vu.md#tasksdeletedjava) | `task/event` | Người dùng đã xóa các tác vụ này. |
| [`TaskService`](task/tac-vu.md#taskservicejava) | `task/application` | Gửi, xem và hủy tác vụ. |
| [`TaskSubmitted`](task/tac-vu.md#tasksubmittedjava) | `task/application` | Có tác vụ mới trong hàng đợi. |
| [`TextExtractor`](ai/rut-trich.md#textextractorjava) | `ai/extract/application` | Nhờ mô hình đọc vài đoạn văn bản cùng lúc, và trả về đỉnh, cạnh tìm thấy ở từng đoạn. |
| [`TextInput`](ingest/dinh-dang.md#textinputjava) | `ingest/format` | Đọc từng chữ của một file, biết đang ở dòng nào và đã qua bao nhiêu phần trăm. |
| [`TextReader`](ai/tai-lieu.md#textreaderjava) | `ai/document/integration` | Lấy phần chữ của một file: PDF, Word (.docx), hoặc file chữ thường như .txt, .md, .csv. |
| [`TextSplitter`](ai/tai-lieu.md#textsplitterjava) | `ai/document/domain` | Cắt chữ thành từng đoạn. |
| [`TimeoutInterrupter`](execution/chay.md#timeoutinterrupterjava) | `execution/runtime` | Hết giờ thì ngắt luồng đang chạy câu, vì có những vòng lặp nằm trong thư viện mà `ExecutionBudget` không xen vào được. |
| [`Token`](query/cu-phap.md#tokenjava) | `query/cypher/syntax` | Một từ hoặc một dấu trong câu, kèm vị trí để báo lỗi. |
| [`TokenController`](auth/api-va-bao-ve.md#tokencontrollerjava) | `auth/web` | API token của chính người đang đăng nhập. |
| [`TokenReader`](query/cu-phap.md#tokenreaderjava) | `query/cypher/syntax` | Đi lần lượt qua từng từ của câu: nhìn trước, nhận nếu đúng, hoặc báo lỗi ở đúng chỗ đang đọc. |
| [`TokenRepository`](auth/luat-va-bang.md#tokenrepositoryjava) | `auth/persistence` | Các mã truy cập cho chương trình khác gọi vào. |
| [`TokenService`](auth/dich-vu.md#tokenservicejava) | `auth/application` | API token của từng người. |
| [`TotalsResponse`](graphdata/dich-vu.md#totalsresponsejava) | `graphdata/web` | Hai con số ở đầu màn hình đồ thị. |
| [`TraversalResult`](algorithm/may-duyet.md#traversalresultjava) | `algorithm/oltp/engine` | Kết quả của một thuật toán: đỉnh và cạnh để vẽ, cùng những con số và danh sách đi kèm. |
| [`TraversalStep`](algorithm/may-duyet.md#traversalstepjava) | `algorithm/oltp/engine` | Cách đi một bước: theo cạnh nào, tới đỉnh nào, mỗi đỉnh xem bao nhiêu cạnh. |
| [`TraversedPath`](algorithm/may-duyet.md#traversedpathjava) | `algorithm/oltp/engine` | Một đường đi: đỉnh xuất phát và các cạnh theo thứ tự đi qua. |
| [`Triangles`](algorithm/toan-do-thi.md#trianglesjava) | `algorithm/olap/community` | Các đỉnh gắn với nhau chặt tới đâu. |
| [`TypedGraph`](algorithm/giong-nhau.md#typedgraphjava) | `algorithm/olap/embedding` | Cả đồ thị trong bộ nhớ, còn giữ loại và thuộc tính của từng đỉnh, từng cạnh. |

### U

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`UnionFind`](algorithm/may-toan-do-thi.md#unionfindjava) | `algorithm/olap/engine` | Gộp các đỉnh nối nhau thành nhóm (Union-Find). |
| [`UniqueConstraintChecker`](graphdata/chi-muc.md#uniqueconstraintcheckerjava) | `graphdata/index` | Giữ luật của chỉ mục UNIQUE: mỗi giá trị chỉ có một chủ. |
| [`UnusedStore`](catalog/luat-va-bang.md#unusedstorejava) | `catalog/domain` | Kho không còn đồ thị nào dùng, chờ xóa thư mục. |
| [`UnusedStoreRepository`](catalog/luat-va-bang.md#unusedstorerepositoryjava) | `catalog/persistence` | Các kho dữ liệu không còn đồ thị nào dùng, chờ được xóa khỏi ổ đĩa. |
| [`UnweightedPaths`](algorithm/tu-vai-dinh.md#unweightedpathsjava) | `algorithm/oltp` | Đường đi giữa các đỉnh, tính theo số cạnh. |
| [`UploadService`](ingest/nguon-khai-bao.md#uploadservicejava) | `ingest/datasource/application` | Nhận file người dùng tải lên và đoán cách đọc nó. |
| [`UploadStorage`](ingest/noi-nguon.md#uploadstoragejava) | `ingest/connector` | Các file người dùng tải lên. |

### V

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`ValueParser`](query/cu-phap.md#valueparserjava) | `query/cypher/syntax` | Đọc một giá trị đứng riêng: hằng số, biến, tham số, danh sách, CASE, lời gọi hàm, câu hỏi con. |
| [`Values`](schema/kieu.md#valuesjava) | `schema/model` | Đổi giá trị thuộc tính giữa JSON và Java. |
| [`ValueSamples`](ai/viet-cau.md#valuesamplesjava) | `ai/ask/application` | Vài giá trị có thật của các thuộc tính chữ. |
| [`VariableKind`](query/cu-phap.md#variablekindjava) | `query/cypher/check` | Một biến của câu mang thứ gì, biết được trước khi chạy. |
| [`Vertex`](graphdata/kieu.md#vertexjava) | `graphdata/model` | Một `record` ba trường. |
| [`VertexController`](graphdata/dich-vu.md#vertexcontrollerjava) | `graphdata/web` | Xem, thêm, sửa, xóa từng đỉnh. |
| [`VertexExpansion`](query/lich-su.md#vertexexpansionjava) | `query/domain` | Yêu cầu mở rộng một đỉnh: đi theo những cạnh nào để thêm vào hình. |
| [`VertexLabel`](schema/kieu.md#vertexlabeljava) | `schema/model` | Một loại đỉnh, ví dụ "người" hoặc "công ty": đỉnh loại này có những thuộc tính nào và ID được lấy từ đâu. |
| [`VertexLabelController`](schema/dich-vu.md#vertexlabelcontrollerjava) | `schema/web` | Khai báo loại đỉnh của một đồ thị. |
| [`VertexProfile`](algorithm/giong-nhau.md#vertexprofilejava) | `algorithm/similar` | Một đỉnh cùng đồ của nó làm gì và với ai, đọc thẳng từ đồ thị. |
| [`VertexReader`](graphdata/doc.md#vertexreaderjava) | `graphdata/read` | Đọc đỉnh: theo ID, hoặc tìm theo loại và điều kiện. |
| [`VertexRequest`](graphdata/dich-vu.md#vertexrequestjava) | `graphdata/web` | Thân yêu cầu thêm hoặc sửa đỉnh, ví dụ `{"label": "nguoi", "properties": {"ten": "Cúc"}}`. |
| [`VertexSearch`](query/hop-dong.md#vertexsearchjava) | `query/api` | Tìm đỉnh bằng lời, không cần biết ngôn ngữ truy vấn. |
| [`VertexService`](graphdata/dich-vu.md#vertexservicejava) | `graphdata/application` | Xem, thêm, sửa, xóa từng đỉnh. |
| [`VertexWriter`](graphdata/ghi.md#vertexwriterjava) | `graphdata/write` | Thêm, sửa, gộp, xóa đỉnh. |

### W

| File | Ở đâu | Việc của nó |
|---|---|---|
| [`WebConfig`](web/http.md#webconfigjava) | `web/config` | Cách viết thời gian trong JSON, cách đọc tham số phân trang và chỗ lấy file giao diện. |
| [`WebInterceptorConfig`](operations/dung-chung.md#webinterceptorconfigjava) | `operations/web` | Những việc làm quanh mọi yêu cầu gửi tới API. |
| [`WeightedPaths`](algorithm/tu-vai-dinh.md#weightedpathsjava) | `algorithm/oltp` | Đường đi có tổng trọng số nhỏ nhất, tìm bằng thuật toán Dijkstra. |
| [`WordTokenizer`](shared/chung.md#wordtokenizerjava) | `shared/text` | Tách chữ thành từ để tìm kiếm, không phân biệt hoa thường và dấu: gõ "nguyen" ra cả "Nguyễn". |
| [`WriteBehind`](shared/chung.md#writebehindjava) | `shared/runtime` | Gom những dòng chỉ ghi thêm rồi ghi cả lô trong một lần (mẫu Write-Behind), để người đang chờ câu trả lời không phải chờ ổ đĩa cho từng dòng. |
| [`WriteClauseBuilder`](query/chay.md#writeclausebuilderjava) | `query/cypher/run` | Dựng những mệnh đề ghi: CREATE, MERGE, SET, DELETE. |
| [`WriteClauses`](query/chay.md#writeclausesjava) | `query/cypher/run` | Các lệnh ghi: CREATE, SET, DELETE. |
| [`WriteContext`](graphdata/ghi.md#writecontextjava) | `graphdata/write` | Những gì mọi phần của một giao dịch ghi dùng chung. |
| [`WriteNeeded`](execution/hop-dong.md#writeneededjava) | `execution/session` | Câu đang chạy ở chế độ chỉ đọc nhưng lại cần ghi. |
| [`WritePermissions`](graphdata/ghi.md#writepermissionsjava) | `graphdata/write` | Người đang ghi được thêm, sửa, xóa loại nào. |
| [`WriteSession`](graphdata/phien.md#writesessionjava) | `graphdata/session` | Đọc và sửa một đồ thị trong một giao dịch. |
