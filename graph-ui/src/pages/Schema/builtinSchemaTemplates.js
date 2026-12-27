/** Mẫu schema đi kèm chương trình. Tên và mô tả nằm ở 'schema_template.builtin' trong file ngôn ngữ. */
const BUILTIN_SCHEMA_TEMPLATES = {
    quan_he: [
        'schema.propertyKey("tên").asText().ifNotExist().create()',
        'schema.propertyKey("từ năm").asInt().ifNotExist().create()',
        'schema.vertexLabel("người").properties("tên").primaryKeys("tên")',
        '      .ifNotExist().create()',
        'schema.edgeLabel("quen").sourceLabel("người").targetLabel("người")',
        '      .properties("từ năm").nullableKeys("từ năm").ifNotExist().create()',
    ].join('\n'),
    hang_hoa: [
        'schema.propertyKey("mã hàng").asText().ifNotExist().create()',
        'schema.propertyKey("vùng").asText().ifNotExist().create()',
        'schema.propertyKey("tên").asText().ifNotExist().create()',
        'schema.propertyKey("giá").asDouble().ifNotExist().create()',
        'schema.vertexLabel("sản phẩm").properties("mã hàng", "vùng", "tên", "giá")',
        '      .primaryKeys("mã hàng", "vùng").ifNotExist().create()',
        'schema.edgeLabel("mua kèm").sourceLabel("sản phẩm").targetLabel("sản phẩm")',
        '      .ifNotExist().create()',
        'schema.indexLabel("sản_phẩm_theo_giá").onV("sản phẩm").by("giá")',
        '      .range().ifNotExist().create()',
    ].join('\n'),
};

export default BUILTIN_SCHEMA_TEMPLATES;
export {BUILTIN_SCHEMA_TEMPLATES};
