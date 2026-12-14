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
public class ApiSearchResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private ApiFile file;
    
    private Float score;
    
    private Map<String, Object> metainfo;
    

}