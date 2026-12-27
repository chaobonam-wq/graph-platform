package vn.graphplatform.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackages;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.library.dependencies.SliceAssignment;
import com.tngtech.archunit.library.dependencies.SliceIdentifier;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.repository.Repository;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.graphplatform.GraphPlatformApplication;

class ModuleTest {
    private static final int MOST_FILES = 15;
    /**
     * Thư mục được phép đông hơn, kèm lý do. Đông là dấu hiệu nên xem lại cách chia, không phải lúc nào cũng sai: những
     * lớp gắn chặt với nhau thì nên ở chung để giấu được với bên ngoài. Hiện chưa thư mục nào cần.
     */
    private static final Map<String, String> CROWDED_FOR_A_REASON = Map.of();

    private static final String[] CONTRACTS = {
        "vn.graphplatform.*.api..",
        "vn.graphplatform.*.model..",
        "vn.graphplatform.*.event..",
        "vn.graphplatform.catalog.storage..",
        "vn.graphplatform.catalog.version..",
        "vn.graphplatform.execution.session..",
        "vn.graphplatform.execution.traversal.."
    };
    /** Miền nghiệp vụ nào cũng chia theo tầng bằng đúng những tên này, nên biết một miền là biết tìm ở mọi miền. */
    private static final Set<String> LAYERS =
            Set.of("api", "model", "event", "web", "application", "domain", "persistence", "integration");

    /** Miền có nhiều việc khác hẳn nhau thì chia theo việc trước, trong mỗi việc lại chia theo tầng. */
    private static final Map<String, Set<String>> FEATURES = Map.of(
            "ai", Set.of("answer", "ask", "document", "extract", "gateway"),
            "ingest", Set.of("datasource", "export", "job", "publish", "relational", "sample"),
            "operations", Set.of("audit", "backup", "monitor"));

    /** Phần lõi xử lý không hợp với cách chia theo tầng, nên chia theo thứ tự xử lý. Có thêm thì phải khai ở đây. */
    private static final Map<String, Set<String>> ENGINES = Map.of(
            "ai", Set.of("mcp"),
            "algorithm", Set.of("olap", "oltp", "similar"),
            "auth", Set.of("security"),
            "catalog", Set.of("storage", "version"),
            "graphdata", Set.of("index", "maintenance", "olap", "outbox", "read", "session", "storage", "write"),
            "ingest", Set.of("connector", "format", "load"),
            "query", Set.of("cypher", "gremlin", "search"),
            "schema", Set.of("script"));

    private static final Set<String> TECHNICAL_MODULES = Set.of("cluster", "execution", "shared", "store", "web");

    private static final SliceAssignment EACH_FOLDER = new SliceAssignment() {
        @Override
        public SliceIdentifier getIdentifierOf(JavaClass type) {
            return SliceIdentifier.of(type.getPackageName());
        }

        @Override
        public String getDescription() {
            return "từng thư mục";
        }
    };
    private static final JavaClasses CLASSES =
            new ClassFileImporter().withImportOption(new DoNotIncludeTests()).importPackages("vn.graphplatform");

    @Test
    @DisplayName("CHU-2: miền chỉ gọi những miền đã khai báo, không vòng, không đụng phần riêng của miền khác")
    void boundaries() {
        ApplicationModules.of(GraphPlatformApplication.class).verify();
    }

    @Test
    @DisplayName("CHU-7: các thư mục con trong một miền không gọi vòng lẫn nhau")
    void noCyclesInside() {
        slices().matching("vn.graphplatform.(*).(*)..")
                .should()
                .beFreeOfCycles()
                .check(CLASSES);
        slices().matching("vn.graphplatform.(*).(*).(*)..")
                .should()
                .beFreeOfCycles()
                .check(CLASSES);
        // Hai luật trên bỏ sót vòng giữa một thư mục và thư mục nằm trong nó, nên coi mỗi thư mục là một phần riêng rồi
        // xét lại.
        slices().assignedFrom(EACH_FOLDER).should().beFreeOfCycles().check(CLASSES);
    }

    @Test
    @DisplayName("CHU-11: api, model và event là hợp đồng, không gọi vào phần thực hiện")
    void contractsStandAlone() {
        classes()
                .that()
                .resideInAnyPackage(CONTRACTS)
                .should()
                .onlyDependOnClassesThat(resideInAnyPackage(CONTRACTS)
                        .or(resideInAnyPackage("vn.graphplatform.shared..", "vn.graphplatform.store.."))
                        .or(resideOutsideOfPackage("vn.graphplatform..")))
                .check(CLASSES);
    }

    @Test
    @DisplayName(
            "CHU-12: controller chỉ đổi HTTP rồi gọi dịch vụ, không đụng thẳng vào bảng, kết nối SQL hay kho dữ liệu")
    void thinControllers() {
        noClasses()
                .that()
                .areMetaAnnotatedWith(Controller.class)
                .should()
                .dependOnClassesThat(assignableTo(Repository.class)
                        .or(resideInAnyPackage(
                                "java.sql..",
                                "javax.sql..",
                                "org.springframework.jdbc..",
                                "org.springframework.data.jdbc..",
                                "org.rocksdb..",
                                "vn.graphplatform.store..",
                                "vn.graphplatform.catalog.storage..")))
                .check(CLASSES);
    }

    @Test
    @DisplayName("CHU-12: tầng web không dùng gì của tầng persistence, và không controller nào nhờ controller khác")
    void webStaysOnItsOwnFloor() {
        noClasses()
                .that()
                .resideInAPackage("vn.graphplatform..web..")
                .should()
                .dependOnClassesThat(resideInAnyPackage("vn.graphplatform..persistence.."))
                .check(CLASSES);
        noClasses()
                .should()
                .dependOnClassesThat(DescribedPredicate.describe(
                        "là controller",
                        (JavaClass type) -> type.getPackageName().startsWith("vn.graphplatform.")
                                && type.isMetaAnnotatedWith(Controller.class)))
                .check(CLASSES);
    }

    @Test
    @DisplayName("CHU-13: bộ máy nhập dữ liệu không biết tới HTTP, nên câu trả lời tải file nằm ở tầng web")
    void ingestEngineKnowsNoHttp() {
        noClasses()
                .that()
                .resideInAnyPackage(
                        "vn.graphplatform.ingest.connector..",
                        "vn.graphplatform.ingest.format..",
                        "vn.graphplatform.ingest.load..")
                .should()
                .dependOnClassesThat(resideInAnyPackage(
                        "org.springframework.http..", "org.springframework.web..", "jakarta.servlet.."))
                .check(CLASSES);
    }

    @Test
    @DisplayName("CHU-13: luật nghiệp vụ và phần lõi đọc ghi chỉ là Java, không biết tới Spring, HTTP hay SQL")
    void plainJavaInside() {
        noClasses()
                .that()
                .resideInAnyPackage(
                        "vn.graphplatform..domain..",
                        "vn.graphplatform.graphdata.read..",
                        "vn.graphplatform.graphdata.write..",
                        "vn.graphplatform.graphdata.index..",
                        "vn.graphplatform.graphdata.olap..")
                .should()
                .dependOnClassesThat(
                        resideInAnyPackage("org.springframework..", "jakarta..", "java.sql..", "javax.sql..")
                                // Nhãn cho biết lớp nằm ở bảng nào, tự nó không làm gì.
                                .and(resideOutsideOfPackages(
                                        "org.springframework.data.annotation..",
                                        "org.springframework.data.relational.core.mapping.."))
                                .or(resideInAnyPackage(
                                        "vn.graphplatform..web..",
                                        "vn.graphplatform..application..",
                                        "vn.graphplatform..persistence..",
                                        "vn.graphplatform..integration..",
                                        "vn.graphplatform..listener..",
                                        "vn.graphplatform..mapping..")))
                .check(CLASSES);
    }

    /** Lớp là một phần của ứng dụng đang chạy, hoặc khai báo bên trong một lớp như vậy. */
    private static final DescribedPredicate<JavaClass> PART_OF_A_BEAN =
            DescribedPredicate.describe("thuộc về một Spring bean", type -> {
                for (JavaClass outer = type;
                        outer != null;
                        outer = outer.getEnclosingClass().orElse(null)) {
                    if (outer.isMetaAnnotatedWith(Component.class)) {
                        return true;
                    }
                }
                return false;
            });

    @Test
    @DisplayName("CHU-13: domain không biết ai dùng nó, nên không nhắc tới dịch vụ nào, "
            + "kể cả kiểu dữ liệu khai báo bên trong dịch vụ")
    void domainKnowsNoService() {
        noClasses()
                .that()
                .resideInAnyPackage("vn.graphplatform..domain..", "vn.graphplatform..model..")
                .should()
                .dependOnClassesThat(PART_OF_A_BEAN)
                .check(CLASSES);
    }

    @Test
    @DisplayName("CHU-13: lõi, kho và những kiểu dùng chung không dính tới HTTP, kể cả đi vòng qua lớp khác")
    void coreKnowsNoHttp() {
        noClasses()
                .that()
                .resideInAnyPackage(
                        "vn.graphplatform.shared..",
                        "vn.graphplatform.store..",
                        "vn.graphplatform..domain..",
                        "vn.graphplatform..model..",
                        "vn.graphplatform.graphdata.read..",
                        "vn.graphplatform.graphdata.write..",
                        "vn.graphplatform.graphdata.index..",
                        "vn.graphplatform.graphdata.olap..")
                .should()
                .transitivelyDependOnClassesThat(resideInAnyPackage(
                        "org.springframework.http..", "org.springframework.web..", "jakarta.servlet.."))
                .check(CLASSES);
    }

    @Test
    @DisplayName("CHU-8: thư mục nào quá 15 file thì phải chia lại, hoặc ghi rõ vì sao nên để chung")
    void smallFolders() throws IOException {
        try (Stream<Path> all = Files.walk(Path.of("src"))) {
            List<Path> crowded = all.filter(Files::isDirectory)
                    .filter(folder -> files(folder) > MOST_FILES)
                    .toList();
            assertThat(crowded.stream().map(folder -> folder.toString().replace('\\', '/')))
                    .isSubsetOf(CROWDED_FOR_A_REASON.keySet());
        }
    }

    @Test
    @DisplayName("CHU-16: miền nào cũng chia bằng cùng một bộ thư mục")
    void sameLayoutEverywhere() {
        assertThat(CLASSES.stream()
                        .map(type -> type.getPackageName().split("\\."))
                        .filter(names -> names.length > 3 && !TECHNICAL_MODULES.contains(names[2]))
                        .filter(names -> !isKnownFolder(names))
                        .map(names -> String.join(".", names))
                        .distinct())
                .isEmpty();
    }

    @Test
    @DisplayName("CHU-16: gốc mỗi miền chỉ có mô tả, lớp Java phải có thư mục theo trách nhiệm")
    void moduleRootsOnlyDescribeModules() throws IOException {
        Path root = Path.of("src/main/java/vn/graphplatform");
        try (Stream<Path> files = Files.walk(root, 2)) {
            assertThat(files.filter(path -> root.relativize(path).getNameCount() == 2)
                            .filter(path -> path.toString().endsWith(".java") && !path.endsWith("package-info.java"))
                            .map(root::relativize)
                            .toList())
                    .isEmpty();
        }
    }

    /** @param names từng phần của tên package: vn, graphplatform, miền, thư mục… */
    private static boolean isKnownFolder(String[] names) {
        String module = names[2];
        String folder = names[3];
        if (FEATURES.getOrDefault(module, Set.of()).contains(folder)) {
            return names.length == 5 && LAYERS.contains(names[4]);
        }
        return names.length == 4 && LAYERS.contains(folder)
                || ENGINES.getOrDefault(module, Set.of()).contains(folder);
    }

    @Test
    @DisplayName("CHU-17: controller ở web, dịch vụ và giao dịch ở application, bảng SQL ở persistence")
    void eachKindInItsLayer() {
        classes()
                .that()
                .areMetaAnnotatedWith(Controller.class)
                .should()
                .resideInAPackage("..web..")
                .check(CLASSES);
        classes()
                .that()
                .areAnnotatedWith(Service.class)
                .should()
                .resideInAPackage("..application..")
                .check(CLASSES);
        classes()
                .that()
                .areAssignableTo(Repository.class)
                .should()
                .resideInAPackage("..persistence..")
                .check(CLASSES);
        noMethods()
                .that()
                .areDeclaredInClassesThat()
                .resideOutsideOfPackage("..application..")
                .should()
                .beAnnotatedWith(Transactional.class)
                .check(CLASSES);
    }

    /** {@code web} không phải một miền: {@code web.api} là đồ dùng cho mọi controller, nên không tính. */
    @Test
    @DisplayName("CHU-17: api chỉ nói nhờ làm được việc gì; dữ liệu trao qua lại thì ở model")
    void contractsAndDataApart() {
        assertThat(CLASSES.stream()
                        .filter(JavaClass::isTopLevelClass)
                        .filter(type -> type.getPackageName().endsWith(".api"))
                        .filter(type -> !type.getPackageName().equals("vn.graphplatform.web.api"))
                        .filter(type -> type.isRecord() || type.isEnum())
                        .map(JavaClass::getName))
                .isEmpty();
    }

    @Test
    @DisplayName("CHU-18: controller gọi dịch vụ bằng tên của việc cần làm, không đưa cách làm vào cho dịch vụ chạy")
    void noCodeAcrossTheHttpBoundary() {
        noClasses()
                .that()
                .areMetaAnnotatedWith(Controller.class)
                .should()
                .callMethodWhere(DescribedPredicate.describe(
                        "hàm của tầng application có tham số là một đoạn mã",
                        call -> call.getTargetOwner().getPackageName().contains(".application")
                                && call.getTarget().getRawParameterTypes().stream()
                                        .anyMatch(ModuleTest::isCode)))
                .check(CLASSES);
    }

    /** Consumer thì được: nó chỉ nhận kết quả từng phần để gửi dần về trình duyệt, không quyết định gì. */
    private static boolean isCode(JavaClass type) {
        return type.getPackageName().equals("java.util.function")
                && !type.getSimpleName().endsWith("Consumer");
    }

    @Test
    @DisplayName("CHU-20: hàm nghe mang tên sự kiện: on… chạy ngay trong giao dịch của bên phát, after… thì chờ xong")
    void listenersNamedAfterTheirEvent() {
        for (JavaClass type : CLASSES) {
            for (JavaMethod method : type.getMethods()) {
                String when = method.isAnnotatedWith(TransactionalEventListener.class) ? "after" : "on";
                for (Class<?> event : ourEvents(method)) {
                    assertThat(method.getName()).as(method.getFullName()).isEqualTo(when + event.getSimpleName());
                }
            }
        }
    }

    /** Những sự kiện của dự án mà hàm này nghe: ghi ở tham số, hoặc ghi ngay trong nhãn khi hàm không cần nội dung. */
    private static List<Class<?>> ourEvents(JavaMethod method) {
        if (!method.isMetaAnnotatedWith(EventListener.class)) {
            return List.of();
        }
        Method listener = method.reflect();
        EventListener label = AnnotatedElementUtils.findMergedAnnotation(listener, EventListener.class);
        return Stream.of(listener.getParameterTypes(), label.classes())
                .flatMap(Arrays::stream)
                .filter(event -> event.getName().startsWith("vn.graphplatform."))
                .toList();
    }

    private static long files(Path folder) {
        try (Stream<Path> inside = Files.list(folder)) {
            return inside.filter(file -> file.toString().endsWith(".java") && !file.endsWith("package-info.java"))
                    .count();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
