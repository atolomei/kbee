package kbee.pjsf.rag;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.aop.target.AbstractBeanFactoryBasedTargetSource;

import com.novamens.beans.BeansService;
import com.novamens.content.base.Content;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.dao.PortalDao;
import com.novamens.content.library.Library;
import com.novamens.content.model.Attribute;
import com.novamens.content.user.UserService;
import com.novamens.dom.Domain;
import com.novamens.indexer.java.JavaIndexerService;
import com.novamens.indexer.query.Query;
import com.novamens.indexer.query.ResultSet;
import com.novamens.indexer.service.Index;
import com.novamens.kbee.content.webapi.query.LibraryQuery;
import com.novamens.kbee.content.webapi.type.SearchResultAdapter;
import com.novamens.kbee.content.webapi.type.SingleResultAdapter;
import com.novamens.portal6.model.Site;
import com.novamens.security.User;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;

import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;
import kbee.api.model.IResultSet;
import kbee.rag.api.model.Source;
import kbee.rag.api.response.RagResponse;

public class RagResponseAdapter {

	
	public record SortCriteria(
			String field,
			boolean ascending
	) {
		
	};		

    public RagResponseAdapter() {
    }

    public ApiResponse<ApiSearchResult> adapt(
            ApiSearch request,
            RagResponse response) {

    	
    	Map<String, Content> contentMap = getContentMap(response);
    	Map<String, Source> sourcetMap = getSourceMap(response);
    	
        Library library = null;
        
        if (request.getSite()!=null) {
          	Site site = getPortalDao()
          		.findSiteByURI(request.getSite(), getDomain());
          	library = site.getLibrary();
        }
    	
    	String ids = "";
    	for (Content content : contentMap.values()) {
    		String id = content.getExternalId();
    		if (!"".equals(ids)) {
    			ids+= ",";
    		}
    		ids += id.toString();
    	}
    	
		Query query = new LibraryQuery(getQueryIndex(), 
				library, 
				getUser(), 
				request.getFacets(),
				request.getFilters());
		
		query.setParameter("externalid", "["+ids+"]");
    	
    	ResultSet resultSet = query.execute();
    	
       	int offset = request.getPage()*request.getPageSize();
       	if (offset==0) offset=1;
        resultSet.absolute(offset);
        
        SortCriteria sortCriteria = getSortCriteria(request);
        if (sortCriteria!=null) {
			query
				.getParameters()
				.put("sort", 
					sortCriteria.field());
			query.getParameters()
				.put("ascending", 
					sortCriteria.ascending() ? "true" : "false");	
        }
    	
        ApiResponse<ApiSearchResult> iResultSet = (new SearchResultAdapter(
        		getDomain(),
        		"portals",
        		new SingleResultAdapter(request.getAttributes()), 
        		request.getPageSize(), 
        		true,
        		null)).adapt(resultSet);
        
        
        for (ApiSearchResult result : iResultSet.getPage()) {
        	Source source = sourcetMap.get(result.getFile().getExternalId());
        	if (source!=null) {
            	Map<String, Object> metainfo = new HashMap<>();
            	metainfo.put("level", source.level());
            	metainfo.put("stance", source.stance());
            	result.setMetainfo(metainfo);
        	}
        }
        
    	Map<String, Object> metainfo = new HashMap<>();
    	metainfo.put("queryId", response.queryId());
    	metainfo.put("model", response.model());
    	metainfo.put("llm", response.llm());
    	metainfo.put("exploreMoreResults", response.exploreMoreResults());
        iResultSet.setMetainfo(metainfo);
        iResultSet.setOffset(offset==1?0:offset);
    	
        return iResultSet;
    }
    
    private Map<String, Content> getContentMap(RagResponse response) { 
    	Map<String, Content> map = new HashMap<>();
    	for (Source source : response.sources()) {
    		String id = getFalloId(source.documentId());
    		Content content = getContentDao()
    			.findContentByExternalId(
    				"pjsf", 
    				id);
    		if (content!=null) {
    			map.put(id, content);
    		}
    	}
    	return map;
    }
    
    private Map<String, Source> getSourceMap(RagResponse response) { 
    	Map<String, Source> map = new HashMap<>();
    	for (Source source : response.sources()) {
    		String id = getFalloId(source.documentId());
   			map.put(id, source);
    	}
    	return map;
    }
    
    private static final Pattern FALLO_ID_PATTERN =
            Pattern.compile("^(?:sumario-)?fallo-(\\d+)(?:-\\d+)?$");
    
    

    private static String getFalloId(String documentId) {

        if (documentId == null) {
            return null;
        }

        Matcher matcher = FALLO_ID_PATTERN.matcher(documentId);

        return matcher.matches() ? matcher.group(1) : null;
    }
    
    
    private SortCriteria getSortCriteria(ApiSearch request) {
    	String field = request.getSort();
    	if (field!=null) {
    		if ("modified".equals(field)) {
    			return new SortCriteria("modified", false);
    		}
    		else {
    			if ("title".equals(field)) {
    				return new SortCriteria("title_sort", true);
    			}
    			else {
    				if ("relevance".equals(field)) {
    					return new SortCriteria("relevance", false);
    				}
    				else {
    					Attribute attribute = getContentDao().findAttributeByName(field,  getDomain().getId());
    					if (attribute!=null) {
    						return new SortCriteria(attribute.getUniqueName()+"name_sort", false);
    					}
    				}
    			}
    		}	
    	}	
    	return null;
	}
 	
	private Index getQueryIndex() {
		return getDomain().getService(JavaIndexerService.class).getIndex();
	}
	
	private Domain getDomain() {
		Domain domain = ServiceLocator.getService(UserService.class).getDomain();
		return domain;
	}
	
	private ContentDao getContentDao() {
		return (ContentDao) ServiceLocator
			.getService(BeansService.class)
			.getBean("contentDao");
	}
	
	private PortalDao getPortalDao() {
		return (PortalDao)ServiceLocator
			.getService(BeansService.class)
			.getBean("portalDao");
	}
	
    protected User getUser() {
        return ServiceLocator
        	.getService(SecurityService.class)
        	.getSessionUser();
    }

}