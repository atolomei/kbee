package kbee.api.handler;

import com.novamens.kbee.content.webapi.handler.RequestHandler;

import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;

public interface SearchHandler extends RequestHandler {

	public ApiResponse<ApiSearchResult> handle(ApiSearch search);

}
