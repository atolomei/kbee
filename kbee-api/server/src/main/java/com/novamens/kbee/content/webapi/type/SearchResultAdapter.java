package com.novamens.kbee.content.webapi.type;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.novamens.content.multidimensional.FacetService;
import com.novamens.content.multidimensional.FacetWrapper;
import com.novamens.dom.Domain;
import com.novamens.indexer.query.Facet;
import com.novamens.indexer.query.Member;
import com.novamens.indexer.query.Query;
import com.novamens.indexer.query.ResultSet;
import com.novamens.indexer.query.SearchResult;
import com.novamens.solr.indexer.query.SolrResultSet;

import kbee.api.model.ApiSearchResult;
//import kbee.api.model.ApiViewMode;
import kbee.api.model.ApiFacet;
import kbee.api.model.ApiMember;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearchOptions;

public class SearchResultAdapter implements Adapter<ResultSet, ApiResponse<ApiSearchResult>>{
	
	private Adapter<SearchResult, ApiSearchResult> adapter;
	private int pageSize;
	private boolean includeFacets = false;
	private Domain domain = null;
	private String context;
	private ApiSearchOptions options;
	
	public SearchResultAdapter(Domain domain, 
			String context, 
			Adapter<SearchResult, ApiSearchResult> adapter, 
			int pageSize, 
			boolean includeFacets,
			ApiSearchOptions options) {
		this.domain = domain;
		this.context = context;
		this.adapter = adapter;
		this.pageSize = pageSize;
		this.includeFacets = includeFacets;
		this.options = options;
	}
	
	public Adapter<SearchResult, ApiSearchResult> getAdapter() {
		return adapter;
	}
	
	public ApiResponse<ApiSearchResult> adapt(ResultSet resultSet) {
		List<ApiSearchResult> page = new ArrayList<>();
		int i = 0;
		while (resultSet.hasNext() && i<pageSize) {
			SearchResult object = resultSet.next();
			if (object!=null) {
				ApiSearchResult iobject = getAdapter().adapt(object);
				if (iobject!=null) {
					page.add(iobject);
					i++;
				}
			}
		}
		ApiResponse<ApiSearchResult> iResultSet = new ApiResponse<>();  
		iResultSet.setPage(page);
		iResultSet.setPageSize(pageSize);
		iResultSet.setSize(resultSet.size());
		
		if (includeFacets) {
			iResultSet.setFacets(getFacets(resultSet));
		}
		
		return iResultSet;
	}
	
	private List<ApiFacet> getFacets(ResultSet resultSet) {
		List<ApiFacet> facets = new ArrayList<ApiFacet>();
 		for (Facet facet : getVisibleFacets(resultSet)) {
			ApiFacet ifacet = new ApiFacet();
			ifacet.setId(String.valueOf(((FacetWrapper)facet).getFacet().getId()));
			ifacet.setName(facet.getName());
			ifacet.setDisplayName(facet.getDisplayName());
			List<ApiMember> imembers = new ArrayList<ApiMember>();
			int maxMembers = options!=null 
				? options.getFacetLimit()
				: 200;
			String filter = null; 
			if (options!=null && 
				options.getFacetOptions()!=null &&
				options.getFacetOptions().get(facet.getName())!=null) {
				filter = options.getFacetOptions().get(facet.getName()).getFilter();
				maxMembers = options.getFacetOptions().get(facet.getName()).getLimit();
			}
			List<Member> members = resultSet.getMembers(facet, filter, maxMembers);
			for (Member member : members) {
				ApiMember imember = new ApiMember();
				imember.setId(member.getPath());
				imember.setPath(member.getPath());
				imember.setDisplayName(member.getDisplayName());
				imember.setCount(member.getCount());
				imembers.add(imember);
			}
			ifacet.setValues(imembers);
			facets.add(ifacet);
		}
		return facets;
		
	}
	
	private Domain getDomain() {
		return domain;
	}
	
	private List<Facet> getVisibleFacets(ResultSet resultSet) {
		List<Facet> facets = new ArrayList<Facet>();
		if (resultSet instanceof SolrResultSet) {
			Query query = ((SolrResultSet)resultSet).getQuery();
			for (Facet facet : getDomain().getService(FacetService.class).getFacets(query)) {
				if (context==null || ((FacetWrapper)facet).isVisible(context)) {
					facets.add(facet);
				}
			};
		}
		return facets;
	}
}
