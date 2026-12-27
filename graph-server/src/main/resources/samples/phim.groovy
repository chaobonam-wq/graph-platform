graph.schema().propertyKey('tên').asText().ifNotExist().create();
graph.schema().propertyKey('năm').asInt().ifNotExist().create();
graph.schema().propertyKey('đạo diễn').asText().ifNotExist().create();
graph.schema().propertyKey('điểm').asInt().ifNotExist().create();

graph.schema().vertexLabel('người xem').properties('tên').primaryKeys('tên').ifNotExist().create();
graph.schema().vertexLabel('phim').properties('tên', 'năm', 'đạo diễn').primaryKeys('tên').nullableKeys('năm', 'đạo diễn').ifNotExist().create();

graph.schema().edgeLabel('chấm').link('người xem', 'phim').properties('điểm').ifNotExist().create();

graph.schema().indexLabel('phim_theo_năm').onV('phim').by('năm').range().ifNotExist().create();
graph.schema().indexLabel('chấm_theo_điểm').onE('chấm').by('điểm').range().ifNotExist().create();
