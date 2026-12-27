package vn.graphplatform.query.cypher;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.api.ExecutionService;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.cypher.check.CypherSchemaCheck;
import vn.graphplatform.query.cypher.eval.Functions;
import vn.graphplatform.query.cypher.run.Interpreter;
import vn.graphplatform.query.cypher.syntax.Clause;
import vn.graphplatform.query.cypher.syntax.CypherParser;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;

/** Chạy câu Cypher: {@link CypherParser} đọc câu thành cây, rồi {@link Interpreter} chạy cây đó. */
@Component
class CypherEngine implements QueryEngine {
    @Override
    public Language language() {
        return Language.CYPHER;
    }

    @Override
    public void run(LimitedGraphSession data, Query query, Output output) {
        parsed(query, statement -> Interpreter.run(data, statement, output));
    }

    @Override
    public Query verify(LimitedGraphSession data, Query query) {
        AtomicReference<String> text = new AtomicReference<>();
        parsed(query, statement -> {
            check(!statement.writes(), "Câu Cypher này có lệnh ghi. %s", ExecutionService.READ_ONLY);
            Interpreter.verify(data, statement);
            text.set(CypherSchemaCheck.repair(data, statement, query.text()));
        });
        return new Query(query.language(), text.get(), query.parameters());
    }

    private static void parsed(Query query, Consumer<Clause.Statement> work) {
        try {
            work.accept(CypherParser.parse(query.text(), query.parameters(), Functions::verify));
        } catch (StackOverflowError e) {
            throw bad("Câu Cypher lồng nhau quá sâu");
        }
    }
}
