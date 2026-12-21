package kbee.api.model;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApiResponse<T> implements Serializable {
	private static final long serialVersionUID = 1L;
	
	private List<T> page;
	private long size;
	private long offset = 0;
	private long pageSize;
	private List<ApiFacet> facets;
	private Map<String, Object> metainfo;
	
	public T get(long index) {
		return page.get((Long.valueOf(index)).intValue());
	}
}
