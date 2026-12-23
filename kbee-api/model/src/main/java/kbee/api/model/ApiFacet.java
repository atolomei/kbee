package kbee.api.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonInclude(Include.NON_NULL)
@JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
public class ApiFacet extends ApiObject {
	private static final long serialVersionUID = 1L;

	private String name;
	private List<IKeyValue> visibility;
	private List<ApiMember> values;
	
	public String getName() {
		return name;
	}
	
	public void setName(String name) {
		this.name = name;
	}

	public List<IKeyValue> getVisibility() {
		return visibility;
	}

	public void setVisibility(List<IKeyValue> visibility) {
		this.visibility = visibility;
	}

	public List<ApiMember> getValues() {
		return values;
	}

	public void setValues(List<ApiMember> values) {
		this.values = values;
	}

}