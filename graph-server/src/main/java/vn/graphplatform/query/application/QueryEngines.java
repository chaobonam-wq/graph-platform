package vn.graphplatform.query.application;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.graphplatform.execution.session.LimitedGraphSession;
import vn.graphplatform.query.api.QueryEngine;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;

/** Chọn đúng bộ máy cho ngôn ngữ của câu. */
@Component
class QueryEngines {
    private final Map<Language, QueryEngine> engines;

    QueryEngines(List<QueryEngine> engines) {
        this.engines = engines.stream().collect(Collectors.toMap(QueryEngine::language, Function.identity()));
    }

    QueryAnswer run(LimitedGraphSession graph, Query query) {
        QueryAnswer queryAnswer = new QueryAnswer(graph);
        engines.get(query.language()).run(graph, query, queryAnswer);
        return queryAnswer.finish();
    }

    Query verify(LimitedGraphSession graph, Query query) {
        return engines.get(query.language()).verify(graph, query);
    }
}
