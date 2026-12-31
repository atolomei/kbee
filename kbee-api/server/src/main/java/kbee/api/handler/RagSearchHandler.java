package kbee.api.handler;


import java.util.UUID;

import com.novamens.service.ServiceLocator;

import kbee.api.model.ApiEvent;
import kbee.api.model.ApiEventType;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;
import kbee.api.service.AuditService;
import kbee.api.service.RagService;

public class RagSearchHandler implements SearchHandler {

	
	public ApiResponse<ApiSearchResult> handle(ApiSearch search) {
		
	  	ApiResponse<ApiSearchResult> response = ServiceLocator
	  			.getService(RagService.class)
	    		.search(search);
	  	
        if (search.getOptions() == null ||
        	!Boolean.FALSE.equals(search.getOptions().isAudit())) {
        	
        	String queryId = (String)response
        		.getMetainfo()
        		.get("queryId");
        	
        	search.setQueryId(UUID.fromString(queryId));
        	
        	ApiEvent<ApiSearch> event = ApiEvent.<ApiSearch>builder()
        		.type(ApiEventType.Search)
        		.object(search)
        		.build();
        	ServiceLocator
        		.getService(AuditService.class)
        		.publish(event);
	        }
	  	
	  	return response;
	}
}
