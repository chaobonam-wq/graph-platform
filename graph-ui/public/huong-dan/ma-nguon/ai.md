# ai: hỏi đồ thị bằng tiếng Việt

Muốn biết "An quen những ai làm ở Đất Lành", người dùng thường phải học ngôn ngữ truy vấn. Module này để họ hỏi bằng lời. Nó cũng làm chiều ngược lại: đọc một bài báo, một hợp đồng rồi đề xuất đỉnh và cạnh.

Module này **không chứa mô hình AI nào**. Mô hình chạy ở nơi khác: trên máy của bạn (Ollama), hoặc ở một dịch vụ trên mạng. Việc của module là chuẩn bị đúng thứ để hỏi, kiểm lại thứ mô hình trả về, và canh không cho dữ liệu đi ra khi chưa được phép.

## Vài từ cần biết trước

| Từ | Nghĩa đơn giản |
|---|---|
| **Mô hình ngôn ngữ** | Chương trình nhận chữ, viết tiếp ra chữ. Nó không biết gì về dữ liệu của bạn |
| **Lời dặn** (*prompt*) | Đoạn chữ gửi cho mô hình: phải làm gì, được dùng dữ liệu nào |
| **Token** | Mẩu chữ mô hình đọc và viết. Dịch vụ trên mạng tính tiền theo số token |
| **Bịa** (*hallucination*) | Mô hình không biết nhưng vẫn viết ra một câu nghe rất thật |
| **Vector** (*embedding*) | Một dãy số thay cho ý nghĩa của câu. Hai câu gần nghĩa thì hai dãy số gần nhau |
| **RAG** | Tìm dữ liệu thật trước, đưa kèm câu hỏi, rồi mới nhờ mô hình trả lời |
| **GraphRAG** | RAG mà nơi tìm là đồ thị |
| **MCP** | Cách chuẩn để trợ lý AI bên ngoài gọi vào chương trình của bạn |

## Năm việc AI làm trong dự án

| Việc | Người dùng thấy gì | Bắt đầu đọc từ |
|---|---|---|
| Viết câu truy vấn | Gõ lời, nhận câu Cypher, xem rồi tự bấm chạy | [`QueryWriter`](ai/viet-cau.md#querywriterjava) |
| Trả lời câu hỏi | Gõ lời, nhận câu trả lời kèm nguồn | [`AnswerService`](ai/tra-loi.md#answerservicejava) |
| Tìm trong tài liệu | Tải PDF, Word lên, tìm theo từ và theo nghĩa | [`DocumentSearch`](ai/tai-lieu.md#documentsearchjava) |
| Dựng đồ thị từ văn bản | Dán bài báo, duyệt từng đỉnh, từng cạnh | [`ProposalService`](ai/rut-trich.md#proposalservicejava) |
| Mở cửa cho trợ lý AI | Nối trợ lý AI của mình vào đồ thị | [`GraphTools`](ai/mcp.md#graphtoolsjava) |

## Bản đồ thư mục

```text
ai/
  package-info.java
    application/
      AnswerService.java
      GraphSearch.java
      SurroundingsCollector.java
    domain/
      AnswerSource.java
      GraphText.java
    web/
      AnswerController.java
    application/
      EntityLinker.java
      QueryWriter.java
      ValueSamples.java
    domain/
      GeneralQuestion.java
      LinkedQuestion.java
      MisplacedPath.java
      OneStepQuestion.java
      QuotedNames.java
      SchemaExamples.java
      SchemaText.java
    web/
      AskController.java
    application/
      DocumentSearch.java
      DocumentService.java
      DocumentTask.java
    domain/
      Chunk.java
      Document.java
      TextSplitter.java
    integration/
      DocumentIndex.java
      TextReader.java
    persistence/
      ChunkRepository.java
      DocumentRepository.java
    web/
      DocumentController.java
    application/
      ExistingVertexFinder.java
      ExtractionService.java
      ExtractTask.java
      ProposalReviewService.java
      ProposalService.java
      ProposalWriter.java
      SchemaSuggester.java
      TextExtractor.java
    domain/
      ExtractionResult.java
      Proposal.java
      ProposalItem.java
      ProposalMerger.java
      ProposalValidator.java
      SuggestedSchema.java
      SuggestedSchemaScript.java
    persistence/
      ProposalItemRepository.java
      ProposalRepository.java
    web/
      ProposalController.java
    application/
      AiOptions.java
      ModelSettings.java
    domain/
      AiOption.java
      ModelPurpose.java
      ModelSetting.java
      Prompt.java
      Provider.java
    integration/
      AiGateway.java
      ModelErrors.java
      ModelFactory.java
      ReasoningFilter.java
    persistence/
      AiOptionRepository.java
      ModelSettingRepository.java
    web/
      AiSettingController.java
  mcp/
    GraphTools.java
    McpConfig.java
    McpGate.java
  web/
    AiStatusController.java
```

| Thư mục | Câu hỏi nó trả lời |
|---|---|
| `gateway` | Dùng mô hình nào, khóa gì, lời dặn ra sao? Gọi mô hình thế nào, lỗi thì nói gì? |
| `ask` | Từ lời nói ra câu truy vấn bằng cách nào? |
| `answer` | Trả lời một câu hỏi bằng dữ liệu thật thế nào? |
| `document` | Đọc, cắt, tìm trong tài liệu ra sao? |
| `extract` | Biến văn bản thành đỉnh và cạnh, có người duyệt? |
| `mcp` | Trợ lý AI bên ngoài được làm gì? |
| `web` | Người này dùng được phần AI nào, hỏi chung cho cả module |

Trong mỗi việc là cùng bốn lớp như mọi module: `web` (địa chỉ API), `application` (dịch vụ), `domain` (luật), `persistence` (bảng SQL).

Mọi thư mục khác đều đi qua `gateway` khi cần mô hình. Không có chỗ nào khác gọi thẳng ra ngoài.

## Một câu hỏi đi đâu

```text
"An làm ở đâu?"
   │
   ▼
AnswerController.stream     kiểm quyền, mở luồng gửi dần (SSE)
   ▼
AnswerService.question      được phép gửi dữ liệu cho mô hình chưa?
   ▼
AnswerService.search        ba việc chạy cùng lúc
   ├─ QueryWriter ─► GraphQueries      viết câu Cypher, chạy:  An, Đất Lành
   ├─ GraphSearch                      vùng đồ thị quanh An, tối đa 150 cạnh
   └─ DocumentSearch                   sáu đoạn tài liệu gần nhất
   ▼
Source.fit                  thu gọn cho vừa sức đọc của mô hình
   ▼
AiGateway.write                "# Nguồn … # Câu hỏi …"
   ▼
từng chữ chạy về trình duyệt:  "An làm ở công ty Đất Lành [1]."
```

Mọi bước tìm đều dùng **quyền của người hỏi**. Hai người hỏi cùng một câu có thể nhận hai câu trả lời khác nhau, vì họ được xem những phần khác nhau.

## Ý quan trọng nhất: không tin mô hình

Mô hình nhỏ chạy trên máy cá nhân sai khá thường xuyên. Cả module được dựng quanh điều đó.

| Mô hình hay sai | Module làm gì |
|---|---|
| Bịa ra câu trả lời | Đưa dữ liệu thật vào, bắt dẫn nguồn |
| Viết sai cú pháp Cypher | Kiểm bằng bộ đọc câu thật, chữa vài lỗi quen, rồi cho viết lại một lần |
| Viết câu xóa dữ liệu | Chỉ nhận câu đọc |
| Viết ngược chiều cạnh | Đưa ví dụ cả hai chiều. Lúc rút trích thì tự đảo lại |
| Chép sai số dài | Viết `15.000.000` thay cho `15000000` |
| Đếm sai vì chỉ thấy một phần | Ghi rõ trong nguồn "loại này mới lấy một phần" |
| Trả lời không đúng mẫu | Hỏi lại một lần, vẫn sai thì báo lỗi |
| Đọc nhầm bài báo | Không ghi gì khi chưa có người duyệt |

## Ý thứ hai: câu dễ thì khỏi hỏi mô hình

"An quen ai?" không cần tới AI. [`GeneralQuestion`](ai/viet-cau.md#generalquestionjava) và [`OneStepQuestion`](ai/viet-cau.md#onestepquestionjava) tự viết câu Cypher khi hiểu **mọi chữ** trong câu hỏi. Còn một chữ không hiểu thì nhường cho mô hình.

Đo trên máy phát triển, không có card đồ họa, mô hình `qwen3.5` 4B: câu máy chủ tự viết mất 0,1 giây, câu phải nhờ mô hình mất hơn 30 giây.

## Dữ liệu nào rời khỏi máy chủ

Đây là phần cần đọc kỹ nếu bạn dùng dịch vụ trên mạng.

| Tình trạng | Thứ được gửi đi |
|---|---|
| Chưa bật mô hình (mặc định) | Không gì cả |
| Bật, chưa cho gửi dữ liệu | Câu hỏi, tên loại, tên thuộc tính |
| Bật, cho gửi dữ liệu | Thêm giá trị mẫu, đỉnh, cạnh, đoạn tài liệu |

Cho phép riêng **từng mô hình**: mô hình chạy trên máy mình thì cho, dịch vụ trên mạng thì không. Hai mức này là [`AiGateway.Sends`](ai/cai-dat.md#aigatewayjava), và chỗ canh duy nhất là [`AiGateway.obstacle`](ai/cai-dat.md#aigatewayobstacle).

Khóa dịch vụ được mã hóa khi cất, không bao giờ trả về trình duyệt. Đổi địa chỉ dịch vụ thì phải nhập lại khóa, để không ai lừa máy chủ gửi khóa đi nơi khác.

## Tìm trong tài liệu

```text
quy-dinh.pdf ─► TextReader ─► TextSplitter ─► document_chunk (SQL, bản chính)
                 lấy chữ       đoạn ~1.200 chữ        │
                                                      ├─► DocumentTask: nhờ mô hình đổi thành vector
                                                      ▼
                                              DocumentIndex (Lucene, bản sao)
```

Chưa có mô hình tạo vector thì vẫn tìm được theo từ. Có rồi thì trộn hai cách, xem [`DocumentSearch.fuse`](ai/tai-lieu.md#documentsearchfuse).

## Dựng đồ thị từ văn bản

```text
Văn bản ─► cắt đoạn ─► mô hình đọc bốn đoạn một lúc ─► ProposalMerger gom các mục trùng nhau
                                                               ▼
                                            người duyệt: Nhận / Sửa / Loại từng mục
                                                               ▼
                                            ProposalWriter ghi vào đồ thị
```

Ba câu hỏi khó và lời giải:

- **"Nguyễn Văn An" trong bài là ai trong đồ thị?** Đúng một người tên đó thì lấy mã của người đó. Nhiều người thì hỏi người duyệt. Xem [`ProposalMerger.recognize`](ai/rut-trich.md#proposalmergerrecognize).
- **Máy tắt lúc đang ghi thì có ra hai người An không?** Không, vì ID được chọn và cất trước khi ghi. Xem [`ProposalWriter`](ai/rut-trich.md#proposalwriterjava).
- **Người mới thì mã là gì?** Nhìn cách đặt mã đang có (`NG00012`) rồi đếm tiếp. Xem [`ExistingVertexFinder.free`](ai/rut-trich.md#existingvertexfinderfree).

## Cửa cho trợ lý AI bên ngoài

Địa chỉ là `/api/v1.3/mcp`. Mặc định **đóng**; quản trị viên mở ở phần cài đặt AI. Trợ lý đăng nhập bằng API token và có đúng quyền của chủ token. Sáu công cụ, không cái nào ghi thẳng: muốn thêm dữ liệu thì gửi đề xuất cho người duyệt.

## Bảng trong cơ sở dữ liệu

| Bảng | Chứa gì |
|---|---|
| `model_setting` | Mỗi việc dùng mô hình nào. Khóa đã mã hóa |
| `ai_option` | Lời dặn đã sửa, cửa MCP mở hay đóng |
| `document`, `document_chunk` | Tài liệu, từng đoạn và vector của nó |
| `proposal`, `proposal_item` | Đề xuất và từng mục chờ duyệt |

Tất cả được tạo trong file `V6__ai.sql`.

## Cấu hình

| Khóa trong `application.properties` | Nghĩa |
|---|---|
| `graph.ai.concurrent` | Số yêu cầu gửi cùng lúc tới mô hình, mặc định 8 |
| `graph.ai.timeout` | Chờ một câu trả lời bao lâu, mặc định 5 phút |
| `graph.ai.document-limit` | Tài liệu lớn nhất được nhận, mặc định 20 MB |
| `graph.ai.search-directory` | Nơi cất chỉ mục Lucene. Xóa được, sẽ tự dựng lại |
| `spring.ai.mcp.server.…` | Tên, địa chỉ và các phần được bật của cổng MCP |

Mô hình, địa chỉ và khóa **không** nằm trong file này. Chúng nằm trong cơ sở dữ liệu và đổi được trên màn hình, không phải khởi động lại.

Lời dặn có sẵn nằm ở `src/main/resources/ai/`:

| File | Dùng khi |
|---|---|
| `query.txt`, `cypher.txt`, `gremlin.txt` | Viết câu truy vấn |
| `plan.txt` | Đọc lại cuộc trò chuyện để biết "anh ấy" là ai |
| `answer.txt` | Trả lời dựa trên nguồn |
| `free.txt` | Trả lời khi người dùng tắt cả hai nơi tìm |
| `extract.txt` | Tìm đỉnh và cạnh trong văn bản |
| `schema.txt` | Gợi ý cấu trúc |
| `mcp.txt` | Lời dặn gửi cho trợ lý bên ngoài |

## Muốn sửa thì đụng vào đâu

| Muốn | Làm |
|---|---|
| Câu trả lời ngắn hơn, lịch sự hơn | Sửa lời dặn trên màn hình cài đặt AI, không cần đụng code |
| Thêm một dịch vụ nói theo kiểu OpenAI | Không cần code. Chọn `OPENAI` rồi nhập địa chỉ của nó |
| Thêm một dịch vụ nói kiểu khác hẳn | Thêm vào [`Provider`](ai/cai-dat.md#providerjava), thêm nhánh ở [`ModelFactory.chat`](ai/cai-dat.md#modelfactorychat), [`ModelFactory.options`](ai/cai-dat.md#modelfactoryoptions) và cách đọc lỗi ở [`ModelErrors`](ai/cai-dat.md#modelerrorsjava) |
| Máy chủ hiểu thêm một kiểu câu hỏi dễ | Thêm từ vào [`OneStepQuestion`](ai/viet-cau.md#onestepquestionjava) hoặc [`GeneralQuestion`](ai/viet-cau.md#generalquestionjava), thêm ví dụ vào `AskTest` |
| Đọc thêm loại file, ví dụ PowerPoint | Thêm nhánh ở [`TextReader.read`](ai/tai-lieu.md#textreaderread) |
| Cho trợ lý AI thêm một công cụ | Viết thêm hàm `@McpTool` ở [`GraphTools`](ai/mcp.md#graphtoolsjava), đi qua `open` và `answer` như các hàm có sẵn |
| Cho mô hình trên máy mình đọc nhiều hơn | Tăng số ở [`Provider`](ai/cai-dat.md#providerjava), và tăng cả giới hạn của chính Ollama |

## Chỗ còn yếu, biết để không ngạc nhiên

- Khi mô hình còn đang đọc các đoạn sau mà người duyệt đã nhận hoặc loại mục của đoạn trước, lần ghi kế tiếp của [`ExtractTask`](ai/rut-trich.md#extracttaskjava) **có thể đè** quyết định đó, vì [`ProposalMerger`](ai/rut-trich.md#proposalmergerjava) giữ bản cũ trong bộ nhớ. Nên đợi đọc xong rồi duyệt.
- [`McpGate`](ai/mcp.md#mcpgatejava) so địa chỉ chưa giải mã, nên địa chỉ viết kiểu `%6dcp` có thể lọt qua công tắc đóng cửa. Người gọi vẫn phải đăng nhập và vẫn chỉ có quyền của mình.
- Đóng trình duyệt giữa lúc câu trả lời đang chạy về thì nhật ký có một dòng lỗi vô hại.
- Mới chạy thật với Ollama. Claude và OpenAI chỉ mới thử với máy chủ giả, chưa thử bằng khóa thật.
- Cổng MCP được kiểm bằng thư viện MCP chính thức, chưa thử với một trợ lý AI thật.

## Kiểm thử

Kiểm thử không gọi mô hình thật. `FakeModel` là một máy chủ giả: ghi lại mọi yêu cầu nhận được, trả lời theo kịch bản. Nhờ vậy kiểm được cả điều quan trọng nhất: **thứ không được gửi thì đã không được gửi**.

| File | Kiểm gì |
|---|---|
| `ai/ask/AskTest` | Viết câu truy vấn, câu tự viết, sửa câu sai, không bao giờ ghi, chỉ thấy phần được xem |
| `ai/answer/AnswerTest` | Hỏi đáp, nguồn, quyền, cuộc trò chuyện nhiều lượt |
| `ai/answer/StreamTest` | Câu trả lời gửi dần qua mạng thật |
| `ai/document/DocumentTest` | Tải lên, cắt đoạn, tìm hai cách |
| `ai/extract/ExtractTest` | Rút trích, duyệt, gợi ý cấu trúc |
| `ai/gateway/AiGatewayTest` | Cài đặt, khóa, lỗi của dịch vụ |
| `ai/mcp/McpTest` | Trợ lý bên ngoài, bằng đúng thư viện MCP |
| `ai/answer/domain/AnswerSourceTest` | Thu gọn nguồn cho vừa |
| `ai/ask/domain/MisplacedPathTest` | Chữa câu viết sai chỗ |
| `ai/document/application/DocumentSearchTest` | Trộn hai danh sách |
| `ai/extract/application/ProposalWriterTest` | Máy tắt giữa hai kho |

## Mã nguồn từng dòng

- [Cửa ra dịch vụ AI và cài đặt](ai/cai-dat.md): 16 file, thư mục `ai`, `ai/web`, `ai/gateway/web`, `ai/gateway/application`, `ai/gateway/domain`, `ai/gateway/persistence`, `ai/gateway/integration`.
- [Viết câu truy vấn từ câu hỏi](ai/viet-cau.md): 11 file, thư mục `ai/ask/web`, `ai/ask/application`, `ai/ask/domain`.
- [Trả lời câu hỏi](ai/tra-loi.md): 6 file, thư mục `ai/answer/web`, `ai/answer/application`, `ai/answer/domain`.
- [Tài liệu và tìm trong tài liệu](ai/tai-lieu.md): 11 file, thư mục `ai/document/web`, `ai/document/application`, `ai/document/domain`, `ai/document/persistence`, `ai/document/integration`.
- [Rút đỉnh, cạnh từ văn bản](ai/rut-trich.md): 18 file, thư mục `ai/extract/web`, `ai/extract/application`, `ai/extract/domain`, `ai/extract/persistence`.
- [Công cụ cho trợ lý AI (MCP)](ai/mcp.md): 3 file, thư mục `ai/mcp`.
