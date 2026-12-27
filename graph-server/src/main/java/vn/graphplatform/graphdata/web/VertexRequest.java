package vn.graphplatform.graphdata.web;

import java.util.Map;

/** @param id chỉ cần với loại đỉnh do người dùng tự đặt ID */
record VertexRequest(Object id, String label, Map<String, Object> properties) {}
