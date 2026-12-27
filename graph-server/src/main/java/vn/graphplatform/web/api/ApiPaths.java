package vn.graphplatform.web.api;

/** Các đường dẫn gốc của API. Số phiên bản chỉ nằm ở đây. */
public final class ApiPaths {
    public static final String ROOT = "/api/v1.3";
    public static final String SPACES = ROOT + "/graphspaces";
    public static final String SPACE = SPACES + "/{space}";
    public static final String GRAPHS = SPACE + "/graphs";
    public static final String GRAPH = GRAPHS + "/{graph}";

    private ApiPaths() {}
}
