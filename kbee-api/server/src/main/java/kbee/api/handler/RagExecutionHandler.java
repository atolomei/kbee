package kbee.api.handler;

import com.novamens.service.ServiceLocator;

import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;
import kbee.api.service.RagService;

public class RagExecutionHandler implements QueryExecutionHandler {
	
	public ApiResponse<ApiSearchResult> handle(ApiSearch search) {
			
		  	ApiResponse<ApiSearchResult> response = ServiceLocator
		  			.getService(RagService.class)
		    		.execute(search);
		  	
		  	
		  	return response;
		
  }
}