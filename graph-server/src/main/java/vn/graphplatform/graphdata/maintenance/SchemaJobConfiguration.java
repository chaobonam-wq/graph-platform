package vn.graphplatform.graphdata.maintenance;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.graphplatform.catalog.api.GraphCatalog;
import vn.graphplatform.graphdata.session.GraphSessions;
import vn.graphplatform.schema.api.SchemaCatalog;
import vn.graphplatform.task.api.TaskHandler;

/**
 * Các tác vụ đi theo thay đổi của schema. Dựng và dựng lại chỉ mục là cùng một việc, chỉ khác tên để người xem phân
 * biệt.
 */
@Configuration(proxyBeanMethods = false)
class SchemaJobConfiguration {
    private final GraphCatalog graphs;
    private final SchemaCatalog schemas;
    private final GraphSessions data;
    private final DataSweep sweep;

    SchemaJobConfiguration(GraphCatalog graphs, SchemaCatalog schemas, GraphSessions data, DataSweep sweep) {
        this.graphs = graphs;
        this.schemas = schemas;
        this.data = data;
        this.sweep = sweep;
    }

    @Bean
    TaskHandler indexBuilder() {
        return new IndexBuildJob(IndexBuildJob.BUILD, graphs, schemas, data, sweep);
    }

    @Bean
    TaskHandler indexRebuilder() {
        return new IndexBuildJob(IndexBuildJob.REBUILD, graphs, schemas, data, sweep);
    }

    @Bean
    TaskHandler indexCleaner() {
        return new IndexCleanupJob(graphs, schemas, sweep);
    }

    @Bean
    TaskHandler labelCleaner() {
        return new LabelCleanupJob(graphs, schemas, data, sweep);
    }

    @Bean
    TaskHandler olapCleaner() {
        return new OlapCleanupJob(graphs, sweep);
    }
}
