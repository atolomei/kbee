package kbee.api.model;

import java.io.Serializable;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(Include.NON_NULL)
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
    
    private boolean audit = true;
}