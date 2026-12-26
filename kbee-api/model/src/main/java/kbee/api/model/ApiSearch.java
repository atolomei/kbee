package kbee.api.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApiSearch implements Serializable {
    private static final long serialVersionUID = 1L;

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
}