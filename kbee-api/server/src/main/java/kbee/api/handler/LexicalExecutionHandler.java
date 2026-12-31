package kbee.api.handler;

import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;

public class LexicalExecutionHandler implements QueryExecutionHandler {
	
	public ApiResponse<ApiSearchResult> handle(ApiSearch search) {
		search.getOptions()
			.setAudit(false);
        return new LexicalSearchHandler()
        	.handle(search);	
	}
}
