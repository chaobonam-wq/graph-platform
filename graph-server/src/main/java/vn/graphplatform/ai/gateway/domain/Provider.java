package vn.graphplatform.ai.gateway.domain;

/** Cách nói chuyện với dịch vụ mô hình. */
public enum Provider {
    /** Mọi dịch vụ theo cách gọi của OpenAI: OpenAI, vLLM, LM Studio, DeepSeek, Gemini… */
    OPENAI("https://api.openai.com/v1", 40_000),
    /** Ollama chạy trên máy của mình, cũng theo cách gọi của OpenAI. */
    OLLAMA("http://localhost:11434/v1", 4_000),
    ANTHROPIC("https://api.anthropic.com", 40_000);

    private final String address;
    private final int room;

    Provider(String address, int room) {
        this.address = address;
        this.room = room;
    }

    /** Địa chỉ dùng khi người dùng để trống. */
    public String address() {
        return address;
    }

    /**
     * Nên đưa nhiều nhất bao nhiêu ký tự dữ liệu trong một câu hỏi. Mô hình chạy trên máy mình chỉ nhớ được vài nghìn
     * chữ, đưa quá thì nó không trả lời, mà đưa gần đủ thì phải chờ rất lâu.
     */
    public int room() {
        return room;
    }
}
