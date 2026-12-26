package kbee.pjsf.io;


import com.novamens.content.model.DataSet;
import com.novamens.content.model.DataSetMember;
import com.novamens.dom.ObjectState;
import com.novamens.indexer.service.Index;

import kbee.web.query.ContentQuery;

public class FallosQuery extends ContentQuery {
	private static final long serialVersionUD = 1L;

	public FallosQuery(Index index) {
		super(index);
		getFilterParameters().put("state", String.valueOf(ObjectState.ENABLED.getId()));
		getFilterParameters().put("head", "true");
		getFilterParameters().put("type", "[idoc]");
		setAsParameter(getFalloType());
	}
	
	private DataSetMember getFalloType() {
		DataSetMember member = getContentDao().findMemberByValue(getDataSet("tipo"), "Fallo");
		return member;
	}
	
	private DataSet getDataSet(String name) {
		for (DataSet dataset : getContentDao().getDataSets(getDomain())) {
			if (name.toLowerCase().equals(dataset.getAlias().toLowerCase()) || name.equals(dataset.getName())) {
				return dataset;
			}
		}
		return null;
	}
	

}
	