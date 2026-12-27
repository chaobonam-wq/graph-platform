graph.schema().propertyKey('tên').asText().ifNotExist().create();
graph.schema().propertyKey('tuổi').asInt().ifNotExist().create();
graph.schema().propertyKey('thành phố').asText().ifNotExist().create();
graph.schema().propertyKey('ngôn ngữ').asText().valueSet().ifNotExist().create();
graph.schema().propertyKey('giá').asDouble().ifNotExist().create();
graph.schema().propertyKey('từ ngày').asDate().ifNotExist().create();
graph.schema().propertyKey('đóng góp').asDouble().ifNotExist().create();

graph.schema().vertexLabel('người').properties('tên', 'tuổi', 'thành phố').primaryKeys('tên').nullableKeys('tuổi', 'thành phố').ifNotExist().create();
graph.schema().vertexLabel('phần mềm').properties('tên', 'ngôn ngữ', 'giá').primaryKeys('tên').nullableKeys('ngôn ngữ', 'giá').ifNotExist().create();

graph.schema().edgeLabel('quen').link('người', 'người').properties('từ ngày').nullableKeys('từ ngày').ifNotExist().create();
graph.schema().edgeLabel('làm ra').link('người', 'phần mềm').properties('từ ngày', 'đóng góp').nullableKeys('từ ngày', 'đóng góp').ifNotExist().create();

graph.schema().indexLabel('người_theo_tuổi').onV('người').by('tuổi').range().ifNotExist().create();
graph.schema().indexLabel('người_theo_thành_phố_và_tuổi').onV('người').by('thành phố', 'tuổi').shard().ifNotExist().create();
graph.schema().indexLabel('phần_mềm_theo_ngôn_ngữ').onV('phần mềm').by('ngôn ngữ').secondary().ifNotExist().create();
graph.schema().indexLabel('làm_ra_theo_đóng_góp').onE('làm ra').by('đóng góp').range().ifNotExist().create();
