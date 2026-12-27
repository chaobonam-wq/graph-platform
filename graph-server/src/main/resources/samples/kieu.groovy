graph.schema().propertyKey('tên').asText().ifNotExist().create();
graph.schema().propertyKey('giới tính').asText().ifNotExist().create();
graph.schema().propertyKey('vai').asText().ifNotExist().create();
graph.schema().propertyKey('ghi chú').asText().ifNotExist().create();

graph.schema().vertexLabel('nhân vật').properties('tên', 'giới tính', 'vai').primaryKeys('tên').ifNotExist().create();
graph.schema().vertexLabel('nơi chốn').properties('tên', 'ghi chú').primaryKeys('tên').nullableKeys('ghi chú').ifNotExist().create();

graph.schema().edgeLabel('sinh ra').link('nhân vật', 'nhân vật').ifNotExist().create();
graph.schema().edgeLabel('là anh chị của').link('nhân vật', 'nhân vật').ifNotExist().create();
graph.schema().edgeLabel('yêu').link('nhân vật', 'nhân vật').ifNotExist().create();
graph.schema().edgeLabel('kết duyên với').link('nhân vật', 'nhân vật').ifNotExist().create();
graph.schema().edgeLabel('giúp').link('nhân vật', 'nhân vật').properties('ghi chú').nullableKeys('ghi chú').ifNotExist().create();
graph.schema().edgeLabel('hãm hại').link('nhân vật', 'nhân vật').properties('ghi chú').nullableKeys('ghi chú').ifNotExist().create();
graph.schema().edgeLabel('từng ở').link('nhân vật', 'nơi chốn').ifNotExist().create();

graph.schema().indexLabel('nhân_vật_theo_giới_tính').onV('nhân vật').by('giới tính').secondary().ifNotExist().create();
graph.schema().indexLabel('tìm_vai').onV('nhân vật').by('vai').search().ifNotExist().create();
