package vn.graphplatform.graphdata.web;

import java.util.Map;

/** @param id chỉ cần khi sửa; thêm mới thì cần loại và hai đầu */
record EdgeRequest(String id, String label, Object source, Object target, Map<String, Object> properties) {}
