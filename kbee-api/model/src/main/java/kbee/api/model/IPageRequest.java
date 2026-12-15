package kbee.api.model;

import java.io.Serializable;

public interface IPageRequest<T> extends Serializable{
	public ApiResponse<T> execute(long offset);
}
