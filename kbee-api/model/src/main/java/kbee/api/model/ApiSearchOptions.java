package kbee.api.model;

import java.io.Serializable;
import java.util.Map;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApiSearchOptions implements Serializable {

    private static final long serialVersionUID = 1L;

    private ApiSearchMode mode = ApiSearchMode.LEXICAL;

    // Faceting
    private Integer facetLimit;
    private Map<String, ApiFacetOptions> facetOptions;

    // RAG
    private String llm;
    private Integer topK;
    private String reasoningEffort;
}