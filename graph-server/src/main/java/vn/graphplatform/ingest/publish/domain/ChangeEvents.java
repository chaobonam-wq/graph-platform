package vn.graphplatform.ingest.publish.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.graphdata.api.GraphChangeReader.Change;
import vn.graphplatform.graphdata.api.GraphChangeReader.Row;

/** Viết thay đổi thành tin theo chuẩn CloudEvents 1.0, để bên nhận dùng được thư viện có sẵn. */
public final class ChangeEvents {
    public static final String CONTENT_TYPE = "application/cloudevents+json; charset=UTF-8";
    private static final String TYPE = "vn.graphplatform.";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * @param key các tin cùng khóa vào cùng một phân vùng nên giữ đúng thứ tự; null nếu tin này phải tới mọi phân vùng
     * @param body nội dung tin
     */
    public record Event(String key, byte[] body) {}

    private ChangeEvents() {}

    public static List<Event> of(Graph graph, Row row) {
        List<Event> events = new ArrayList<>();
        for (Change change : row.changes()) {
            byte[] body = JSON.writeValueAsBytes(envelope(graph, change, number(row, events.size()), row.time()));
            events.add(new Event(change.action().whole() ? null : change.kind() + "/" + change.id(), body));
        }
        return events;
    }

    /**
     * Gửi lại thì vẫn cùng số này. Đủ số 0 ở đầu, nên so như chữ cũng ra đúng trước sau: một đợt gửi hỏng nửa chừng có
     * thể làm tin mới tới trước rồi tin cũ mới tới, và bên nhận cần biết để bỏ tin cũ.
     */
    private static String number(Row row, int index) {
        return String.format(Locale.ROOT, "%016d-%03d", row.number(), index);
    }

    private static Map<String, Object> envelope(Graph graph, Change change, String number, long time) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("specversion", "1.0");
        event.put("id", number);
        event.put("source", "/graphspaces/" + graph.space() + "/graphs/" + graph.name());
        event.put("type", TYPE + change.kind() + "." + change.action().name().toLowerCase(Locale.ROOT));
        event.put("subject", change.id());
        event.put("time", Instant.ofEpochMilli(time).toString());
        event.put("sequence", number);
        event.put("datacontenttype", "application/json");
        event.put("data", change.data());
        return event;
    }
}
