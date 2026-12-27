package vn.graphplatform.query.gremlin;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.time.DateTimeException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Token;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinAntlrToJava;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinBaseVisitor;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinLexer;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinParser;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinParserException;
import org.apache.tinkerpop.gremlin.language.grammar.GremlinQueryParser;
import org.apache.tinkerpop.gremlin.language.grammar.VariableResolver.DefaultVariableResolver;
import org.apache.tinkerpop.gremlin.language.grammar.VariableResolverException;
import org.apache.tinkerpop.gremlin.process.traversal.Traversal;
import org.apache.tinkerpop.gremlin.process.traversal.dsl.graph.GraphTraversalSource;
import org.apache.tinkerpop.gremlin.process.traversal.step.sideEffect.FailStep.FailException;
import org.apache.tinkerpop.gremlin.process.traversal.util.TraversalInterruptedException;
import org.apache.tinkerpop.gremlin.process.traversal.util.TraversalMetrics;
import org.apache.tinkerpop.gremlin.structure.util.empty.EmptyGraph;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.execution.session.WriteNeeded;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.shared.error.DomainException;

/**
 * Chạy câu Gremlin bằng TinkerPop. Câu được đọc theo văn phạm gremlin-lang chứ không phải như một đoạn mã Groovy, nên
 * không thể gọi tới mã Java hay hệ điều hành của máy chủ.
 */
@Component
class GremlinEngine implements QueryEngine {
    private static final Pattern POSITION =
            Pattern.compile("at line (\\d+), character position at (\\d+), error message : (.*)", Pattern.DOTALL);
    private static final Pattern SYNTAX = Pattern.compile(
            "(?s)^(?:no viable alternative at input|mismatched input|extraneous input|token recognition "
                    + "error at:|missing .{1,60} at) '(.*?)'(?: expecting .*)?$");
    private static final Pattern LAST_WORD = Pattern.compile("[\\p{L}\\p{N}_]+$");
    private static final Pattern CAST = Pattern.compile(
            "class (?:\\w+[.$])*(?:Gremlin)?(\\w+) cannot be cast to class (?:\\w+[.$])*(\\w+).*", Pattern.DOTALL);
    /** Từ khóa của những bước ghi vào đồ thị hoặc ra file. Tên nằm trong dấu nháy không bị nhầm với chúng. */
    private static final Set<Integer> WRITES = Set.of(
            GremlinLexer.K_ADDV,
            GremlinLexer.K_ADDE,
            GremlinLexer.K_MERGEV,
            GremlinLexer.K_MERGEE,
            GremlinLexer.K_PROPERTY,
            GremlinLexer.K_DROP,
            GremlinLexer.K_IO,
            GremlinLexer.K_TX);

    private static final Pattern CLASS_NAME =
            Pattern.compile("(?:class )?\\b(?:[a-z]\\w*\\.){2,}(?:\\w+\\$)?([A-Z]\\w*)");

    @Override
    public Language language() {
        return Language.GREMLIN;
    }

    @Override
    public void run(LimitedGraphSession data, Query query, Output output) {
        GremlinGraph graph = new GremlinGraph(data);
        try {
            Object result = GremlinQueryParser.parse(query.text(), new Script(graph.traversal(), query.parameters()));
            send(result, data, output);
        } catch (StackOverflowError e) {
            throw bad("Câu Gremlin lồng nhau quá sâu");
        } catch (RuntimeException e) {
            throw explain(e, data);
        }
    }

    @Override
    public Query verify(LimitedGraphSession data, Query query) {
        try {
            // Chỉ dựng cây cú pháp, vì phải biết câu không ghi gì rồi mới dựng tới các bước.
            GremlinQueryParser.parse(query.text(), new GremlinBaseVisitor<>());
        } catch (StackOverflowError e) {
            throw bad("Câu Gremlin lồng nhau quá sâu");
        } catch (RuntimeException e) {
            throw explain(e, data);
        }
        for (Token token : new GremlinLexer(CharStreams.fromString(query.text())).getAllTokens()) {
            check(
                    !WRITES.contains(token.getType()),
                    "Câu Gremlin này có bước ghi '%s'. %s%s",
                    token.getText(),
                    ExecutionService.READ_ONLY,
                    token.getType() == GremlinLexer.K_PROPERTY
                            ? ". Muốn lọc theo thuộc tính thì dùng has('tên thuộc tính', giá trị)"
                            : "");
        }
        fit(data, query);
        return query;
    }

    /**
     * Dựng các bước trên một đồ thị rỗng: nhiều lỗi chỉ lộ ra lúc dựng, mà dù câu có next() thì cũng không đọc gì của
     * đồ thị thật.
     */
    private static void fit(LimitedGraphSession data, Query query) {
        try {
            Object result = GremlinQueryParser.parse(
                    query.text(), new Script(EmptyGraph.instance().traversal(), query.parameters()));
            if (result instanceof Traversal<?, ?> traversal) {
                GremlinSchemaCheck.check(data.schema(), traversal.asAdmin());
            }
        } catch (NoSuchElementException _) {
            // Câu có next() thì trên đồ thị rỗng không lấy ra được gì, chứ không phải viết sai.
        } catch (RuntimeException e) {
            throw explain(e, data);
        }
    }

    /** Một đoạn có thể gồm nhiều câu. TinkerPop chỉ chạy câu cuối, còn ở đây câu nào cũng được chạy, theo thứ tự. */
    private static final class Script extends GremlinAntlrToJava {
        Script(GraphTraversalSource g, Map<String, Object> parameters) {
            super(g, new DefaultVariableResolver(parameters));
        }

        @Override
        public Object visitQueryList(GremlinParser.QueryListContext script) {
            Object result = null;
            for (GremlinParser.QueryContext query : script.query()) {
                if (result instanceof Traversal<?, ?> before) {
                    finish(before);
                }
                result = visitQuery(query);
            }
            return result;
        }

        private static void finish(Traversal<?, ?> traversal) {
            while (traversal.hasNext()) {
                traversal.next();
            }
            close(traversal);
        }
    }

    private static void send(Object result, LimitedGraphSession data, Output output) {
        GremlinResults results = new GremlinResults(data.budget());
        switch (result) {
            case null -> {}
            case GraphTraversalSource _ -> throw bad("Câu mới chỉ có g, hãy viết tiếp, ví dụ g.V().limit(10)");
            case Traversal<?, ?> traversal -> {
                send(traversal, results, data, output);
                close(traversal);
            }
            case Iterator<?> items -> send(items, results, data, output);
            case List<?> items -> send(items.iterator(), results, data, output);
            case Optional<?> item -> send(item.stream().iterator(), results, data, output);
            case String text when text.isEmpty() -> {}
            default -> send(List.of(result).iterator(), results, data, output);
        }
    }

    private static void send(Iterator<?> items, GremlinResults results, LimitedGraphSession data, Output output) {
        boolean wanted = true;
        // Câu ghi phải chạy tới hết, kể cả khi đã đủ kết quả để hiện.
        while ((wanted || data.writing()) && items.hasNext()) {
            Object item = items.next();
            data.budget().step();
            if (item instanceof TraversalMetrics metrics) {
                output.plan(GremlinProfile.of(metrics));
                continue;
            }
            if (wanted) {
                wanted = output.row(Collections.singletonList(results.plain(item)));
            }
        }
    }

    private static void close(Traversal<?, ?> traversal) {
        try {
            traversal.close();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Đổi lỗi của TinkerPop thành lỗi người viết câu đọc hiểu được. */
    private static RuntimeException explain(RuntimeException error, LimitedGraphSession data) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof DomainException || cause instanceof WriteNeeded) {
                return (RuntimeException) cause;
            }
        }
        return switch (error) {
            case TraversalInterruptedException _ -> data.budget().timeout();
            case GremlinParserException _ -> wrong(readable(error));
            case VariableResolverException _ ->
                bad(
                        "Chưa có giá trị cho tham số trong câu Gremlin: %s",
                        error.getMessage().replaceFirst(".* ", ""));
            case FailException _ -> bad("Câu Gremlin tự dừng: %s", error.getMessage());
            case NoSuchElementException _ -> bad("Câu Gremlin không có kết quả nào để lấy ra");
            case IllegalArgumentException _,
                    IllegalStateException _,
                    UnsupportedOperationException _,
                    ClassCastException _,
                    ArithmeticException _,
                    DateTimeException _ -> bad("Câu Gremlin không chạy được: %s", readable(error));
            case NullPointerException _, IndexOutOfBoundsException _
            when insideTinkerPop(error) ->
                bad("Câu Gremlin không chạy được: có bước thiếu tham số hoặc nhận tham số null");
            default -> error;
        };
    }

    /**
     * TinkerPop không kiểm tra hết tham số của người dùng. Lỗi loại này mà nằm trong mã của mình thì vẫn phải lộ ra để
     * sửa.
     */
    private static boolean insideTinkerPop(RuntimeException error) {
        return Arrays.stream(error.getStackTrace())
                .map(StackTraceElement::getClassName)
                .filter(name -> !name.startsWith("java.") && !name.startsWith("jdk."))
                .findFirst()
                .filter(name -> name.startsWith("org.apache.tinkerpop."))
                .isPresent();
    }

    /** Lỗi của TinkerPop hay kèm tên lớp Java dài, người viết câu không cần thấy. */
    private static String readable(RuntimeException error) {
        String message =
                CAST.matcher(String.valueOf(error.getMessage())).replaceFirst("có bước cần $2 nhưng nhận được $1");
        return CLASS_NAME.matcher(message).replaceAll("$1");
    }

    private static DomainException wrong(String message) {
        Matcher position = POSITION.matcher(message);
        if (!position.find()) {
            return bad("Câu Gremlin viết sai: %s", message);
        }
        return bad(
                "Câu Gremlin sai ở dòng %s, ký tự %d: %s",
                position.group(1), Integer.parseInt(position.group(2)) + 1, syntax(position.group(3)));
    }

    /** Lời của bộ phân tích cú pháp là tiếng Anh, chỉ giữ lại chỗ mà nó không hiểu. */
    private static String syntax(String message) {
        Matcher part = SYNTAX.matcher(message.strip());
        if (!part.find()) {
            return message;
        }
        String found = part.group(1);
        Matcher last = LAST_WORD.matcher(found);
        return last.find()
                ? "không hiểu chỗ '" + last.group() + "'"
                : "câu viết chưa xong ở đây, hãy xem lại dấu ngoặc và dấu phẩy";
    }
}
