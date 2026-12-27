package vn.graphplatform.ai.document.integration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.Tokenizer;
import org.apache.lucene.analysis.miscellaneous.ASCIIFoldingFilter;
import org.apache.lucene.analysis.shingle.ShingleFilter;
import org.apache.lucene.analysis.standard.StandardTokenizer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.codecs.KnnVectorsFormat;
import org.apache.lucene.codecs.KnnVectorsReader;
import org.apache.lucene.codecs.KnnVectorsWriter;
import org.apache.lucene.codecs.lucene104.Lucene104Codec;
import org.apache.lucene.codecs.lucene99.Lucene99HnswVectorsFormat;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.KnnFloatVectorField;
import org.apache.lucene.document.NumericDocValuesField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.NumericDocValues;
import org.apache.lucene.index.ReaderUtil;
import org.apache.lucene.index.SegmentReadState;
import org.apache.lucene.index.SegmentWriteState;
import org.apache.lucene.index.Term;
import org.apache.lucene.index.VectorSimilarityFunction;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BoostQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.KnnFloatVectorQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.SearcherManager;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.store.LockObtainFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import vn.graphplatform.ai.document.domain.Chunk;
import vn.graphplatform.ai.document.persistence.ChunkRepository;
import vn.graphplatform.ai.document.persistence.DocumentRepository;

/**
 * Tìm trong tài liệu bằng Lucene, theo từ và theo nghĩa. Chỉ mục này chỉ là bản sao của các đoạn trong SQL để tìm cho
 * nhanh: trước mỗi lần tìm, tài liệu nào ở hai bên khác phiên bản thì được chép lại. Nhờ vậy ghi SQL xong mà máy chủ
 * chết, hay xóa hẳn thư mục chỉ mục, thì lần tìm sau vẫn đúng.
 */
@Component
public class DocumentIndex implements DisposableBean {
    private static final Logger LOG = LoggerFactory.getLogger(DocumentIndex.class);
    private static final String GRAPH = "graph";
    private static final String DOCUMENT = "document";
    private static final String VERSION = "version";
    private static final String CHUNK = "chunk";

    /**
     * Mỗi đoạn được ghi theo ba cách tách từ. Tiếng Việt phần lớn là từ hai âm tiết nên trùng cả cặp thì đáng giá nhất,
     * trùng từng âm tiết có dấu thì kém hơn, và trùng sau khi bỏ dấu thì kém nhất.
     */
    private enum Words {
        PAIRS(2),
        ACCENTED(1),
        PLAIN(0.5f);

        private final float weight;

        Words(float weight) {
            this.weight = weight;
        }
    }

    private static final Analyzer SPLITTER = new Analyzer(Analyzer.PER_FIELD_REUSE_STRATEGY) {
        @Override
        protected TokenStreamComponents createComponents(String field) {
            Tokenizer tokenizer = new StandardTokenizer();
            TokenStream lower = new LowerCaseFilter(tokenizer);
            return new TokenStreamComponents(
                    tokenizer,
                    switch (Words.valueOf(field)) {
                        case ACCENTED -> lower;
                        case PLAIN -> new ASCIIFoldingFilter(lower);
                        case PAIRS -> {
                            ShingleFilter pairs = new ShingleFilter(lower, 2, 2);
                            pairs.setOutputUnigrams(false);
                            yield pairs;
                        }
                    });
        }
    };

    /**
     * Mặc định Lucene chỉ nhận vector tới 1024 chiều, trong khi nhiều mô hình cho ra dài hơn. Cách lưu thì vẫn y
     * nguyên.
     */
    private static final KnnVectorsFormat LONG_VECTORS =
            new KnnVectorsFormat(new Lucene99HnswVectorsFormat().getName()) {
                private final KnnVectorsFormat usual = new Lucene99HnswVectorsFormat();

                @Override
                public KnnVectorsWriter fieldsWriter(SegmentWriteState state) throws IOException {
                    return usual.fieldsWriter(state);
                }

                @Override
                public KnnVectorsReader fieldsReader(SegmentReadState state) throws IOException {
                    return usual.fieldsReader(state);
                }

                @Override
                public int getMaxDimensions(String field) {
                    return 4096;
                }
            };

    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final FSDirectory directory;
    private final IndexWriter writer;
    private final SearcherManager searchers;
    private final ReentrantLock lock = new ReentrantLock();
    /** Những gì đang có trong chỉ mục: đồ thị → tài liệu → phiên bản. */
    private final Map<Long, Map<Long, Long>> known = new HashMap<>();

    DocumentIndex(
            DocumentRepository documents,
            ChunkRepository chunks,
            @Value("${graph.ai.search-directory:./data/search}") Path root)
            throws IOException {
        this.documents = documents;
        this.chunks = chunks;
        this.directory =
                FSDirectory.open(Files.createDirectories(root.toAbsolutePath().normalize()));
        this.writer = open(root.toAbsolutePath().normalize());
        this.searchers = new SearcherManager(writer, null);
    }

    private IndexWriter open(Path root) throws IOException {
        try {
            return new IndexWriter(directory, config());
        } catch (LockObtainFailedException e) {
            throw e;
        } catch (IOException | IllegalArgumentException e) {
            // File hỏng hoặc do bản Lucene quá cũ viết ra. Đây chỉ là bản sao nên bỏ đi dựng lại là xong.
            LOG.warn("Không mở được chỉ mục tìm kiếm tài liệu, sẽ dựng lại từ đầu", e);
            FileSystemUtils.deleteRecursively(root);
            Files.createDirectories(root);
            return new IndexWriter(directory, config());
        }
    }

    private static IndexWriterConfig config() {
        return new IndexWriterConfig(SPLITTER).setCodec(new Lucene104Codec() {
            @Override
            public KnnVectorsFormat getKnnVectorsFormatForField(String field) {
                return LONG_VECTORS;
            }
        });
    }

    /** Số hiệu các đoạn có nhiều từ của câu hỏi nhất, hợp nhất đứng trước. */
    public List<Long> byWords(long graphId, String question, int limit) {
        BooleanQuery.Builder any = new BooleanQuery.Builder();
        for (Words words : Words.values()) {
            for (String word : split(words, question)) {
                any.add(new BoostQuery(new TermQuery(new Term(words.name(), word)), words.weight), Occur.SHOULD);
            }
        }
        BooleanQuery wanted = any.build();
        return wanted.clauses().isEmpty()
                ? List.of()
                : search(
                        graphId,
                        new BooleanQuery.Builder()
                                .add(wanted, Occur.MUST)
                                .add(in(graphId), Occur.FILTER)
                                .build(),
                        limit);
    }

    /** Số hiệu các đoạn có nghĩa gần câu hỏi nhất. Chỉ xét những đoạn mà vector do cùng mô hình này tính ra. */
    public List<Long> byMeaning(long graphId, String model, float[] question, int limit) {
        return search(
                graphId, new KnnFloatVectorQuery(field(model, question.length), question, limit, in(graphId)), limit);
    }

    private static Query in(long graphId) {
        return new TermQuery(new Term(GRAPH, Long.toString(graphId)));
    }

    /**
     * Vector của các mô hình khác nhau phải nằm ở các trường khác nhau, vì chúng có thể khác số chiều và không so được
     * với nhau.
     */
    private static String field(String model, int dimensions) {
        return "vector " + dimensions + " " + model;
    }

    private static List<String> split(Words words, String text) {
        List<String> found = new ArrayList<>();
        try (TokenStream tokens = SPLITTER.tokenStream(words.name(), text)) {
            CharTermAttribute word = tokens.addAttribute(CharTermAttribute.class);
            tokens.reset();
            while (tokens.incrementToken()) {
                found.add(word.toString());
            }
            tokens.end();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return found.stream()
                .distinct()
                .limit(IndexSearcher.getMaxClauseCount() / 4)
                .toList();
    }

    private List<Long> search(long graphId, Query query, int limit) {
        update(graphId);
        try {
            IndexSearcher searcher = searchers.acquire();
            try {
                List<Long> found = new ArrayList<>();
                for (ScoreDoc hit : searcher.search(query, limit).scoreDocs) {
                    found.add(number(searcher, hit.doc, CHUNK));
                }
                return found;
            } finally {
                searchers.release(searcher);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Làm cho chỉ mục giống hệt những gì đang có trong SQL. */
    public void update(long graphId) {
        lock.lock();
        try {
            Map<Long, Long> have = known.computeIfAbsent(graphId, this::indexed);
            Map<Long, Long> want = new HashMap<>();
            documents
                    .findByGraphIdOrderByIdDesc(graphId)
                    .forEach(document -> want.put(document.id(), document.version()));
            if (have.equals(want)) {
                return;
            }
            // Hỏng giữa chừng thì lần sau xem lại từ đầu.
            known.remove(graphId);
            for (long id : have.keySet()) {
                if (!want.containsKey(id)) {
                    writer.deleteDocuments(new Term(DOCUMENT, Long.toString(id)));
                }
            }
            for (Map.Entry<Long, Long> document : want.entrySet()) {
                if (!document.getValue().equals(have.get(document.getKey()))) {
                    write(graphId, document.getKey(), document.getValue());
                }
            }
            writer.commit();
            searchers.maybeRefreshBlocking();
            known.put(graphId, want);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            lock.unlock();
        }
    }

    private void write(long graphId, long documentId, long version) throws IOException {
        List<org.apache.lucene.document.Document> rows = new ArrayList<>();
        for (Chunk chunk : chunks.findByDocumentIdOrderBySeq(documentId)) {
            org.apache.lucene.document.Document row = new org.apache.lucene.document.Document();
            row.add(new StringField(GRAPH, Long.toString(graphId), Store.NO));
            row.add(new StringField(DOCUMENT, Long.toString(documentId), Store.NO));
            row.add(new NumericDocValuesField(DOCUMENT, documentId));
            row.add(new NumericDocValuesField(VERSION, version));
            row.add(new NumericDocValuesField(CHUNK, chunk.id()));
            for (Words words : Words.values()) {
                row.add(new TextField(words.name(), chunk.content(), Store.NO));
            }
            if (chunk.vector() != null) {
                float[] vector = chunk.floats();
                row.add(new KnnFloatVectorField(
                        field(chunk.embeddedBy(), vector.length), vector, VectorSimilarityFunction.DOT_PRODUCT));
            }
            rows.add(row);
        }
        // Bỏ các đoạn cũ của tài liệu này và thêm các đoạn mới trong cùng một bước.
        writer.updateDocuments(new Term(DOCUMENT, Long.toString(documentId)), rows);
    }

    /** Đọc lại từ chính chỉ mục xem nó đang có những tài liệu nào của đồ thị, ở phiên bản nào. */
    private Map<Long, Long> indexed(long graphId) {
        try {
            IndexSearcher searcher = searchers.acquire();
            try {
                Map<Long, Long> found = new HashMap<>();
                int most = Math.max(1, searcher.getIndexReader().maxDoc());
                for (ScoreDoc hit : searcher.search(in(graphId), most).scoreDocs) {
                    found.put(number(searcher, hit.doc, DOCUMENT), number(searcher, hit.doc, VERSION));
                }
                return found;
            } finally {
                searchers.release(searcher);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static long number(IndexSearcher searcher, int doc, String field) throws IOException {
        List<LeafReaderContext> parts = searcher.getIndexReader().leaves();
        LeafReaderContext part = parts.get(ReaderUtil.subIndex(doc, parts));
        NumericDocValues values = part.reader().getNumericDocValues(field);
        values.advanceExact(doc - part.docBase);
        return values.longValue();
    }

    /** Đồ thị đã bị xóa thì chữ của tài liệu cũng không được nằm lại trên đĩa. */
    public void forget(long graphId) {
        lock.lock();
        try {
            known.remove(graphId);
            writer.deleteDocuments(new Term(GRAPH, Long.toString(graphId)));
            writer.commit();
            searchers.maybeRefreshBlocking();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void destroy() throws IOException {
        searchers.close();
        writer.close();
        directory.close();
    }
}
