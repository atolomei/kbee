package kbee.api.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(Include.NON_NULL)
public class ApiSearch implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID queryId;
    private String text;
    private Map<String, Object> filters;
    private ApiSearchOptions options;
    private String site;
    private Boolean facets = true;
    private INode node;
    private Integer page = 0;
    private Integer pageSize = 25;
    private String sort;
    private List<String> attributes;
    
    private String externalUser;
}