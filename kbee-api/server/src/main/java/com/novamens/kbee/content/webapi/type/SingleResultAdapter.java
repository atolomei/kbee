package com.novamens.kbee.content.webapi.type;

import java.util.List;

import com.novamens.indexer.query.SearchResult;
import com.novamens.kbee.content.document.KbeeIDoc;

import kbee.api.model.ApiFile;
import kbee.api.model.ApiSearchResult;

public class SingleResultAdapter implements Adapter<SearchResult, ApiSearchResult>{
	
	private List<String> attributes;

	public SingleResultAdapter() {
	}

	public SingleResultAdapter(List<String> attributes) {
		this.attributes = attributes;
	}
	
	public ApiSearchResult adapt(SearchResult result) {
		ApiSearchResult iresult = new ApiSearchResult();
		IDocAdapter adapter = new IDocAdapter(attributes);
		ApiFile file = adapter.adapt((KbeeIDoc)result.getObject());
		iresult.setFile(file);
		iresult.setScore(result.getScore());
		return iresult;
	}
}
