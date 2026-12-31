package kbee.api.handler;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.novamens.beans.BeansService;
import com.novamens.content.library.Library;
import com.novamens.indexer.query.ResultSet;
import com.novamens.kbee.content.webapi.controller.ApiDao;
import com.novamens.kbee.content.webapi.type.SearchResultAdapter;
import com.novamens.kbee.content.webapi.type.SingleResultAdapter;
import com.novamens.kbee.security.KbeeUser;
import com.novamens.portal6.model.Site;
import com.novamens.security.User;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;

import kbee.api.model.ApiEvent;
import kbee.api.model.ApiEventType;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;
import kbee.api.service.AuditService;

public class LexicalSearchHandler implements SearchHandler {

	
	public ApiResponse<ApiSearchResult> handle(ApiSearch search) {
        ResultSet resultSet = null;
        
        try {
	        Library library = null;
	        
	        if (search.getSite()!=null) {
	          	Site site = getApiDao().findSiteByName(search.getSite());
	          	library = site.getLibrary();
	        }
	        
	        resultSet = getApiDao().getFiles(
	        	library, 
	        	search.getFilters(), 
	        	search.getSort(), 
	        	search.getFacets());
	        
	       	int offset = search.getPage()*search.getPageSize();
	       	if (offset==0) offset=1;
	        resultSet.absolute(offset);
	
	        ApiResponse<ApiSearchResult> iResultSet = (new SearchResultAdapter(
	        	((KbeeUser)getUser()).getDomain(),
	        	library!=null ? library.getKey() : "all",
	        	new SingleResultAdapter(search.getAttributes()), 
	        	search.getPageSize(), 
	        		search.getFacets(),
	        		search.getOptions()))
	        		.adapt(resultSet);
	        
	        if (search.getOptions() == null ||
	        	!Boolean.FALSE.equals(search.getOptions().isAudit())) {
	        	UUID eventId = UUID.randomUUID();
	            ApiEvent<ApiSearch> event = ApiEvent.<ApiSearch>builder()
	            	.type(ApiEventType.Search)
	            	.id(eventId)
	            	.object(search)
	            	.build();
	            ServiceLocator
	            	.getService(AuditService.class)
	            	.publish(event);
	            Map<String, Object> metainfo = iResultSet.getMetainfo()==null
	            	? new HashMap<>()
	            	: iResultSet.getMetainfo();
	            metainfo.put("queryId", eventId);
	            iResultSet.setMetainfo(metainfo);
	        }
	        iResultSet.setOffset(offset==1?0:offset);
	        return iResultSet;
        }
        finally {
            if (resultSet!=null) resultSet.close();
        }
	}
	
    private ApiDao getApiDao() {
        return (ApiDao) ServiceLocator
        	.getService(BeansService.class)
        	.getBean("apiDao");
    }
    
    private User getUser() {
        return ServiceLocator
        	.getService(SecurityService.class)
        	.getSessionUser();
    }
}
