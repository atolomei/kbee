package com.novamens.kbee.content.webapi.type;

import com.novamens.indexer.query.SearchResult;
import com.novamens.kbee.content.document.KbeeIDoc;

import kbee.api.model.ApiFile;
import kbee.api.model.ApiSearchResult;

public class SingleResultAdapter implements Adapter<SearchResult, ApiSearchResult>{
	
	public ApiSearchResult adapt(SearchResult result) {
		ApiSearchResult iresult = new ApiSearchResult();
		IDocAdapter adapter = new IDocAdapter(false);
		ApiFile file = adapter.adapt((KbeeIDoc)result.getObject());
		iresult.setFile(file);
		iresult.setScore(result.getScore());
		return iresult;
	}
}
