package vn.graphplatform.ingest.connector;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.unreachable;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import tools.jackson.databind.json.JsonMapper;
import vn.graphplatform.ingest.connector.DatabaseSource.Config;
import vn.graphplatform.ingest.connector.Source.Part;
import vn.graphplatform.ingest.format.RowReader;
import vn.graphplatform.ingest.format.SourceRow;
import vn.graphplatform.ingest.format.TextInput;

/**
 * Đọc một bảng hoặc một câu SELECT, xếp theo khóa. Chỗ đang đọc là giá trị khóa của dòng cuối cùng, nên đọc tiếp không
 * phải đi lại từ đầu. Không có khóa thì chỉ đọc được một mạch từ đầu tới cuối.
 */
final class DatabaseReader implements RowReader {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int FETCH = 1000;

    private final Connection connection;
    private final String quote;
    private final List<String> columns = new ArrayList<>();
    private final List<Integer> types = new ArrayList<>();
    /** Thứ tự của các cột khóa trong {@link #columns}, rỗng là không có khóa. */
    private final int[] keys;

    private final PreparedStatement statement;
    private final ResultSet rows;
    private List<Object> last;
    private String position;
    private long count;

    DatabaseReader(Connection connection, Config config, Part part) throws SQLException {
        this.connection = connection;
        String mark = connection.getMetaData().getIdentifierQuoteString();
        this.quote = mark == null || mark.isBlank() ? "" : mark;
        String from = config.hasQuery() ? "(" + config.query().strip() + ") nguon" : table(config);
        readColumns("select * from " + from + " where 1 = 0");
        keys = orderColumns(config).stream().mapToInt(this::column).toArray();
        position = part.from();

        List<Object> values = new ArrayList<>();
        List<String> conditions = new ArrayList<>();
        if (part.from() != null) {
            conditions.add(compare(decode(part.from()), ">", ">", values));
        }
        if (part.to() != null) {
            conditions.add(compare(decode(part.to()), "<", "<=", values));
        }
        String where = conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
        String sorted = Arrays.stream(keys).mapToObj(this::quoted).collect(Collectors.joining(", "));
        String orderBy = sorted.isEmpty() ? "" : " order by " + sorted;
        statement = connection.prepareStatement("select * from " + from + where + orderBy);
        statement.setFetchSize(FETCH);
        for (int i = 0; i < values.size(); i++) {
            statement.setObject(i + 1, values.get(i));
        }
        rows = statement.executeQuery();
    }

    /** Đọc theo thứ tự nào. Câu truy vấn tự viết mà không nói thứ tự thì không đoán thay được. */
    private List<String> orderColumns(Config config) throws SQLException {
        if (!config.orderBy().isEmpty()) {
            return config.orderBy();
        }
        return config.hasQuery() ? List.of() : primaryKey(config);
    }

    @Override
    public List<String> columns() {
        return columns;
    }

    @Override
    public SourceRow next() {
        try {
            if (!rows.next()) {
                return null;
            }
            count++;
            Map<String, Object> values = LinkedHashMap.newLinkedHashMap(columns.size());
            for (int i = 0; i < columns.size(); i++) {
                values.put(columns.get(i), value(i));
            }
            if (keys.length == 0) {
                return SourceRow.of("" + count, values);
            }
            List<Object> key = Arrays.stream(keys)
                    .mapToObj(i -> values.get(columns.get(i)))
                    .toList();
            // Hai dòng cùng khóa mà dừng ở giữa thì lần đọc tiếp sẽ bỏ sót dòng sau.
            check(
                    !key.equals(last),
                    "Có hai dòng cùng %s nên không đánh dấu được chỗ đang đọc, hãy chọn cột khác",
                    place(key));
            last = key;
            position = encode(key);
            return SourceRow.of(place(key), values);
        } catch (SQLException e) {
            throw unreachable("Đang đọc thì cơ sở dữ liệu báo lỗi: %s", DatabaseSource.reason(e));
        }
    }

    @Override
    public String position() {
        return position;
    }

    @Override
    public void close() {
        DatabaseSource.close(connection);
    }

    private String table(Config config) {
        String schema = config.schema() == null || config.schema().isBlank() ? "" : quoted(config.schema()) + ".";
        return schema + quoted(config.table());
    }

    private void readColumns(String sql) throws SQLException {
        try (PreparedStatement empty = connection.prepareStatement(sql);
                ResultSet none = empty.executeQuery()) {
            ResultSetMetaData about = none.getMetaData();
            for (int i = 1; i <= about.getColumnCount(); i++) {
                String name = about.getColumnLabel(i);
                check(!columns.contains(name), "Có hai cột cùng tên '%s', hãy đặt tên khác bằng AS", name);
                columns.add(name);
                types.add(about.getColumnType(i));
            }
        }
    }

    private List<String> primaryKey(Config config) throws SQLException {
        Map<Integer, String> found = new TreeMap<>();
        String schema = config.schema() == null || config.schema().isBlank() ? connection.getSchema() : config.schema();
        try (ResultSet keys =
                connection.getMetaData().getPrimaryKeys(connection.getCatalog(), schema, config.table())) {
            while (keys.next()) {
                found.put(keys.getInt("KEY_SEQ"), keys.getString("COLUMN_NAME"));
            }
        }
        return List.copyOf(found.values());
    }

    private int column(String name) {
        return IntStream.range(0, columns.size())
                .filter(i -> columns.get(i).equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> bad("Không có cột '%s' để đánh dấu chỗ đang đọc", name));
    }

    private String quoted(int column) {
        return quoted(columns.get(column));
    }

    private String quoted(String name) {
        return quote + (quote.isEmpty() ? name : name.replace(quote, quote + quote)) + quote;
    }

    /**
     * So cả bộ khóa với một bộ giá trị, theo thứ tự từ trái sang. Viết thành từng cột vì SQL Server và Oracle không so
     * được cả bộ một lúc.
     *
     * @param end dấu so sánh ở cột cuối cùng
     */
    private String compare(List<Object> key, String sign, String end, List<Object> values) {
        check(key.size() == keys.length, "Khóa của nguồn đã đổi nên không đọc tiếp được, hãy chạy lại từ đầu");
        List<String> either = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            StringBuilder all = new StringBuilder("(");
            for (int before = 0; before < i; before++) {
                all.append(quoted(keys[before])).append(" = ? and ");
                values.add(key.get(before));
            }
            either.add(all.append(quoted(keys[i]))
                    .append(' ')
                    .append(i == keys.length - 1 ? end : sign)
                    .append(" ?)")
                    .toString());
            values.add(key.get(i));
        }
        return "(" + String.join(" or ", either) + ")";
    }

    private Object value(int i) throws SQLException {
        int at = i + 1;
        Object value = switch (types.get(i)) {
            case Types.TIMESTAMP -> rows.getTimestamp(at);
            case Types.CLOB, Types.NCLOB, Types.LONGVARCHAR, Types.LONGNVARCHAR, Types.SQLXML -> rows.getString(at);
            default -> rows.getObject(at);
        };
        return switch (value) {
            case null -> null;
            case java.sql.Timestamp time -> time.toLocalDateTime();
            case java.sql.Date day -> day.toLocalDate();
            case Time time -> time.toString();
            case OffsetDateTime time ->
                time.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
            case Array array -> Arrays.asList((Object[]) array.getArray());
            case Clob text -> text.getSubString(1, (int) Math.min(text.length(), TextInput.LONGEST));
            case Number _, Boolean _, String _, byte[] _, UUID _, LocalDate _, LocalDateTime _ -> value;
            // Kiểu riêng của từng loại cơ sở dữ liệu, như json hay enum của PostgreSQL.
            default -> value.toString();
        };
    }

    private String place(List<Object> key) {
        return IntStream.range(0, keys.length)
                .mapToObj(i -> columns.get(keys[i]) + "=" + key.get(i))
                .collect(Collectors.joining(", "));
    }

    /** Khóa kèm kiểu của nó, vì có cơ sở dữ liệu không chịu so số với chữ. */
    private static String encode(List<Object> key) {
        return JSON.writeValueAsString(key.stream()
                .map(value -> switch (value) {
                    case Long _, Integer _, Short _, Byte _ -> "long:" + value;
                    case Number _ -> "number:" + value;
                    case String _ -> "text:" + value;
                    case UUID _ -> "uuid:" + value;
                    case LocalDate _ -> "day:" + value;
                    case LocalDateTime _ -> "time:" + value;
                    case null -> throw bad("Cột đánh dấu chỗ đang đọc có giá trị trống, hãy chọn cột khác");
                    default ->
                        throw bad(
                                "Kiểu %s không dùng để đánh dấu chỗ đang đọc được, hãy chọn cột khác",
                                value.getClass().getSimpleName());
                })
                .toList());
    }

    private static List<Object> decode(String position) {
        return Arrays.stream(JSON.readValue(position, String[].class))
                .map(text -> {
                    String value = text.substring(text.indexOf(':') + 1);
                    return (Object)
                            switch (text.substring(0, text.indexOf(':'))) {
                                case "long" -> Long.valueOf(value);
                                case "number" -> new BigDecimal(value);
                                case "uuid" -> UUID.fromString(value);
                                case "day" -> LocalDate.parse(value);
                                case "time" -> LocalDateTime.parse(value);
                                default -> value;
                            };
                })
                .toList();
    }
}
