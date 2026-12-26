package kbee.pjsf.rag;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

import kbee.api.model.ApiSearch;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearchResult;
import kbee.api.service.RagService;
import kbee.rag.api.request.RagRequest;
import kbee.rag.api.response.RagResponse;

public class PjsfRagService implements RagService {

    private final WebClient webClient;
    private final Duration requestTimeout;

    private final RagRequestAdapter requestAdapter;
    private final RagResponseAdapter responseAdapter;

    public PjsfRagService(
            @Value("${rag.base-url}") String baseUrl,
            @Value("${rag.request-timeout-ms:120000}") long requestTimeoutMs,
            RagRequestAdapter requestAdapter,
            RagResponseAdapter responseAdapter) {


        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeaders(headers ->
                        headers.setBasicAuth("admin", "kbeerag"))
                .build();


        this.requestTimeout = Duration.ofMillis(requestTimeoutMs);
        this.requestAdapter = requestAdapter;
        this.responseAdapter = responseAdapter;
    }

    @Override
    public ApiResponse<ApiSearchResult> search(ApiSearch request) {

        RagRequest ragRequest = requestAdapter.adapt(request);

        RagResponse ragResponse = webClient.post()
                .uri("/api/rag/search")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .bodyValue(ragRequest)
                .retrieve()
                .bodyToMono(RagResponse.class)
                .block(requestTimeout);

        if (ragResponse == null) {
            throw new IllegalStateException("Empty RAG response");
        }

        ApiResponse<ApiSearchResult> response = responseAdapter.adapt(
        	request, 
        	ragResponse);
        
        return response;
        
    }
}