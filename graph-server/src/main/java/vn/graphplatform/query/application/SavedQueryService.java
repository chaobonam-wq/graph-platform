package vn.graphplatform.query.application;

import static vn.graphplatform.shared.error.DomainException.bad;
import static vn.graphplatform.shared.error.DomainException.check;
import static vn.graphplatform.shared.error.DomainException.missing;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import vn.graphplatform.auth.api.CurrentUser;
import vn.graphplatform.catalog.model.Graph;
import vn.graphplatform.query.domain.SavedQuery;
import vn.graphplatform.query.model.Language;
import vn.graphplatform.query.model.Query;
import vn.graphplatform.query.persistence.SavedQueryRepository;

/** Các câu hay dùng của người đang gọi. */
@Service
public class SavedQueryService {
    private static final int LONGEST_NAME = 48;
    private static final int MOST = 500;

    private final SavedQueryRepository saved;

    SavedQueryService(SavedQueryRepository saved) {
        this.saved = saved;
    }

    /** Mới nhất đứng trước. */
    public List<SavedQuery> mine(Graph graph, Language language) {
        return saved.findByGraphIdAndUsernameAndLanguageOrderByIdDesc(graph.id(), CurrentUser.name(), language);
    }

    public SavedQuery create(Graph graph, String name, String content, Language language) {
        check(language != null, "Chưa chọn ngôn ngữ của câu");
        check(mine(graph, language).size() < MOST, "Mỗi đồ thị lưu được tối đa %d câu", MOST);
        return saved.save(new SavedQuery(
                null,
                graph.id(),
                CurrentUser.name(),
                language,
                name(graph, language, name, null),
                checked(content),
                LocalDateTime.now()));
    }

    public SavedQuery update(Graph graph, long id, String name, String content) {
        SavedQuery old = get(graph, id);
        return saved.save(new SavedQuery(
                id,
                old.graphId(),
                old.username(),
                old.language(),
                name(graph, old.language(), name, old.id()),
                checked(content),
                old.createdAt()));
    }

    public void delete(Graph graph, long id) {
        saved.deleteById(get(graph, id).id());
    }

    public SavedQuery get(Graph graph, long id) {
        return saved.findById(id)
                .filter(query ->
                        query.graphId() == graph.id() && query.username().equals(CurrentUser.name()))
                .orElseThrow(() -> missing("Không có câu lưu sẵn này"));
    }

    private String name(Graph graph, Language language, String raw, Long self) {
        check(raw != null && !raw.isBlank(), "Chưa đặt tên cho câu");
        String name = raw.strip();
        check(name.length() <= LONGEST_NAME, "Tên câu dài tối đa %d ký tự", LONGEST_NAME);
        if (mine(graph, language).stream()
                .anyMatch(other -> other.name().equals(name) && !other.id().equals(self))) {
            throw bad("Đã có câu tên '%s'", name);
        }
        return name;
    }

    private static String checked(String content) {
        Query.checkText(content);
        return content;
    }
}
