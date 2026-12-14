package kbee.api.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

@JsonInclude(Include.NON_NULL)
public class ApiAttributeProxy extends ApiProxy {
	private static final long serialVersionUID = 1L;
	
	public ApiAttributeProxy() {
	}
	
	public ApiAttributeProxy(String name) {
		setName(name);
	}
}
