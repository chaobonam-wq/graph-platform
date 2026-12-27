package vn.graphplatform.ingest.relational.web;

import java.util.List;
import vn.graphplatform.ingest.job.domain.ImportJob;

/** Những việc nhập vừa được lập và cho chạy, để giao diện theo dõi từng việc. */
record StartedImports(List<StartedImport> jobs) {
    record StartedImport(long id, String name) {}

    static StartedImports of(List<ImportJob> jobs) {
        return new StartedImports(jobs.stream()
                .map(job -> new StartedImport(job.id(), job.name()))
                .toList());
    }
}
