package vn.graphplatform.query.gremlin;

import org.apache.tinkerpop.gremlin.structure.Graph.Features;
import org.apache.tinkerpop.gremlin.structure.VertexProperty.Cardinality;

/** Nói cho TinkerPop biết đồ thị này làm được gì. */
record GremlinFeatures(GremlinGraph owner) implements Features {
    @Override
    public GraphFeatures graph() {
        return new GraphFeatures() {
            @Override
            public boolean supportsComputer() {
                return false;
            }

            @Override
            public boolean supportsTransactions() {
                return false;
            }

            @Override
            public boolean supportsThreadedTransactions() {
                return false;
            }
        };
    }

    @Override
    public VertexFeatures vertex() {
        return new VertexFeatures() {
            @Override
            public Cardinality getCardinality(String key) {
                return owner.cardinality(key);
            }

            @Override
            public boolean supportsMetaProperties() {
                return false;
            }

            @Override
            public boolean supportsNullPropertyValues() {
                return false;
            }
        };
    }

    @Override
    public EdgeFeatures edge() {
        return new EdgeFeatures() {
            @Override
            public boolean supportsNullPropertyValues() {
                return false;
            }
        };
    }
}
