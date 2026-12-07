package com.orange.wholesale.agent;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.List;
import java.util.Map;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "${owi.cors.allowed-origin:http://localhost:4200}")

public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);
    private static final Set<String> RAG_KEYWORDS = Set.of(
            "pdf", "contract", "contrat", "sla", "penalty", "pénalité", "clause", "restoration", "rétablissement"
    );

    private final ChatClient chatClient;
    private  SimpleVectorStore vectorStore;
    private final RestClient ollamaRestClient;
    private final File vectorStoreFile;
    private final EmbeddingModel embeddingModel;

    public AgentController(
            ChatClient.Builder builder,
            ClickPortalTools clickTools,
            @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String ollamaBaseUrl,
            @Value("${owi.vector-store.path:./data/owi-vector-store.json}") String vectorStorePath, EmbeddingModel embeddingModel) {

        this.vectorStoreFile = new File(vectorStorePath);
        this.ollamaRestClient = RestClient.create(ollamaBaseUrl);
        this.embeddingModel = embeddingModel;

        ChatMemory chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .build();
        this.vectorStore = SimpleVectorStore.builder(embeddingModel).build();

        this.chatClient = builder
                .defaultSystem("""
                        You are an internal Orange Wholesale International AI assistant.
                        Use your Click tools to query remote APIs for pricing (TMF620) or trouble tickets (TMF621).
                        STRICT RAG RULE: When answering questions about contracts, SLAs, or uploaded PDFs,
                        use ONLY the exact figures, percentages, and terms present in the retrieved document context.
                        NEVER guess or invent numbers. If a detail is not in the context, state that it is not specified.
                        CRITICAL GUARDRAIL: Before calling 'placeClickOrder', ALWAYS ask the user for explicit
                        confirmation by summarizing the route, bandwidth, and monthly price.
                        Always respond in the exact language requested in the user's language directive.
                        """)

                .defaultTools(clickTools)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        QuestionAnswerAdvisor.builder(this.vectorStore)
                                .searchRequest(SearchRequest.builder().topK(2).build())
                                .build()
                )
                .build();
    }

    @PostConstruct
    public void loadVectorStoreFromDisk() {
        if (vectorStoreFile.exists()) {
            vectorStore.load(vectorStoreFile);
            log.info("Loaded persisted PDF vector store from: {}", vectorStoreFile.getAbsolutePath());
        }
    }

    @GetMapping("/models")
    @SuppressWarnings("unchecked")
    public List<String> listInstalledOllamaModels() {
        try {
            Map<String, Object> response = ollamaRestClient.get()
                    .uri("/api/tags")
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.get("models") instanceof List<?> modelsList) {
                return modelsList.stream()
                        .map(item -> (String) ((Map<String, Object>) item).get("name"))
                        .filter(name -> name != null && !name.contains("embed"))
                        .toList();
            }
        } catch (Exception e) {
            log.warn("Could not reach Ollama /api/tags, returning defaults: {}", e.getMessage());
        }
        return List.of("qwen3.5:4b", "qwen3.8:27b", "llama3.1:latest");
    }

    @PostMapping("/chat")
    public Map<String, String> chat(@RequestBody Map<String, String> payload) {
        String session = payload.getOrDefault("session", "owi-session-1");
        String question = payload.getOrDefault("question", "");
        String selectedModel = payload.getOrDefault("model", "qwen3.5:4b");
        String lang = payload.getOrDefault("lang", "en").toLowerCase();

        log.info("[Chat] Model={} | Lang={} | Question={}", selectedModel, lang, question);

        String lowerQuestion = question.toLowerCase();
        boolean isDocumentQuery = RAG_KEYWORDS.stream().anyMatch(lowerQuestion::contains);

        String langInstruction = "fr".equals(lang)
                ? "[Réponds impérativement en français professionnel] "
                : "[Respond strictly in professional English] ";

        String finalPrompt = langInstruction + (isDocumentQuery ? question : question + " /no_think");

        var options = OllamaOptions.builder()
                .model(selectedModel)
                .temperature(0.1)
                .numCtx(2048)
                .build();

        String rawResponse = chatClient.prompt()
                .user(finalPrompt)
                .options(options)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, session))
                .call()
                .content();

        String cleanResponse = rawResponse != null
                ? rawResponse.replaceAll("(?s)<think>.*?</think>\\s*", "").trim()
                : "";

        return Map.of("reply", cleanResponse);
    }

    @PostMapping("/upload-pdf")
    public Map<String, String> uploadPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "lang", defaultValue = "en") String lang) {
        try {
            if (vectorStoreFile.getParentFile() != null) {
                vectorStoreFile.getParentFile().mkdirs();
            }
            this.vectorStore = SimpleVectorStore.builder(this.embeddingModel).build(); // Clea
            var reader = new PagePdfDocumentReader(file.getResource());
            var splitter = TokenTextSplitter.builder()
                    .withChunkSize(400)
                    .withMinChunkSizeChars(150)
                    .build();

            vectorStore.add(splitter.apply(reader.get()));
            vectorStore.save(vectorStoreFile);

            String msg = "fr".equalsIgnoreCase(lang)
                    ? "Document '" + file.getOriginalFilename() + "' indexé et sauvegardé sur disque !"
                    : "Document '" + file.getOriginalFilename() + "' indexed and saved to local disk!";
            return Map.of("message", msg);
        } catch (Exception e) {
            String err = "fr".equalsIgnoreCase(lang)
                    ? "Erreur lors de la lecture du PDF : " + e.getMessage()
                    : "Error reading PDF file: " + e.getMessage();
            return Map.of("message", err);
        }
    }
}
