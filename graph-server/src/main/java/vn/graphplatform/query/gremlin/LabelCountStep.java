package vn.graphplatform.query.gremlin;

import java.util.List;
import org.apache.tinkerpop.gremlin.process.traversal.Step;
import org.apache.tinkerpop.gremlin.process.traversal.Traversal;
import org.apache.tinkerpop.gremlin.process.traversal.Traverser;
import org.apache.tinkerpop.gremlin.process.traversal.step.util.AbstractStep;
import org.apache.tinkerpop.gremlin.process.traversal.util.FastNoSuchElementException;
import org.apache.tinkerpop.gremlin.structure.util.StringFactory;
import vn.graphplatform.execution.session.LimitedGraphSession;

/** Đếm đỉnh hoặc cạnh theo loại mà không đọc nội dung của chúng. */
final class LabelCountStep extends AbstractStep<Object, Long> {
    private final boolean vertices;
    private final List<String> labels;
    private boolean done;

    LabelCountStep(Traversal.Admin<?, ?> traversal, boolean vertices, List<String> labels) {
        super(traversal);
        this.vertices = vertices;
        this.labels = labels;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected Traverser.Admin<Long> processNextStart() {
        if (done) {
            throw FastNoSuchElementException.instance();
        }
        done = true;
        LimitedGraphSession data = ((GremlinGraph) getTraversal().getGraph().orElseThrow()).data;
        long count = vertices ? data.countVertices(labels) : data.countEdges(labels);
        return getTraversal().getTraverserGenerator().generate(count, (Step) this, 1);
    }

    @Override
    public void reset() {
        super.reset();
        done = false;
    }

    @Override
    public String toString() {
        return StringFactory.stepString(this, vertices ? "vertex" : "edge", labels);
    }
}
