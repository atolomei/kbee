package kbee.pjsf.rag;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.novamens.beans.BeansService;
import com.novamens.content.base.Content;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.user.UserService;
import com.novamens.dom.Domain;
import com.novamens.indexer.java.JavaIndexerService;
import com.novamens.indexer.query.ResultSet;
import com.novamens.indexer.service.Index;
import com.novamens.kbee.content.webapi.type.SearchResultAdapter;
import com.novamens.kbee.content.webapi.type.SingleResultAdapter;
import com.novamens.service.ServiceLocator;
import com.novamens.solr.indexer.query.SolrParametersQuery;

import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;
import kbee.rag.api.model.Source;
import kbee.rag.api.response.RagResponse;

public class RagResponseAdapter {


    public RagResponseAdapter() {
    }

    public ApiResponse<ApiSearchResult> adapt(
            ApiSearch request,
            RagResponse response) {

    	
    	Map<String, Content> map = getContentMap(response);
    	
    	SolrParametersQuery solrQuery = new SolrParametersQuery(getQueryIndex());
    	
    	String ids = "";
    	for (Content content : map.values()) {
    		String id = content.getExternalId();
    		if (!"".equals(ids)) {
    			ids+= ",";
    		}
    		ids += id.toString();
    	}
    	
    	solrQuery.setParameter("externalid", "["+ids+"]");
    	solrQuery.setIncludeFacets(true);
    	
    	ResultSet resultSet = solrQuery.execute();
    	
        ApiResponse<ApiSearchResult> iResultSet = (new SearchResultAdapter(
        		getDomain(),
        		"portals",
        		new SingleResultAdapter(), 
        		request.getPageSize(), 
        		true,
        		null)).adapt(resultSet);
        
    	Map<String, Object> metainfo = new HashMap<>();
    	metainfo.put("llm", response.llm());
    	metainfo.put("model", response.model());
        iResultSet.setMetainfo(metainfo);
    	
        return iResultSet;
    }
    
    private Map<String, Content> getContentMap(RagResponse response) { 
    	Map<String, Content> map = new HashMap<String, Content>();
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
    
    private static final Pattern FALLO_ID_PATTERN =
            Pattern.compile("^(?:sumario-)?fallo-(\\d+)(?:-\\d+)?$");

    private static String getFalloId(String documentId) {

        if (documentId == null) {
            return null;
        }

        Matcher matcher = FALLO_ID_PATTERN.matcher(documentId);

        return matcher.matches() ? matcher.group(1) : null;
    }
    
 	
	protected Index getQueryIndex() {
		return getDomain().getService(JavaIndexerService.class).getIndex();
	}
	
	protected Domain getDomain() {
		Domain domain = ServiceLocator.getService(UserService.class).getDomain();
		return domain;
	}

    
	private ContentDao getContentDao() {
		return (ContentDao) ServiceLocator.getService(BeansService.class).getBean("contentDao");
	}

}