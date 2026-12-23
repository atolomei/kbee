package com.novamens.kbee.content.webapi.query;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.novamens.beans.BeansService;
import com.novamens.content.dao.ContentDao;
import com.novamens.content.library.Library;
import com.novamens.content.model.Attribute;
import com.novamens.content.model.Classifier;
import com.novamens.content.user.UserProfile;
import com.novamens.content.user.UserService;
import com.novamens.dom.Domain;
import com.novamens.indexer.iql.IqlService;
import com.novamens.indexer.query.Criteria;
import com.novamens.indexer.service.Index;

import com.novamens.kbee.security.acl.KbeeGroup;
import com.novamens.security.User;
import com.novamens.security.acl.Group;
import com.novamens.security.acl.KbeeGlobalRole;
import com.novamens.service.SecurityService;
import com.novamens.service.ServiceLocator;
import com.novamens.solr.indexer.query.SolrParametersQuery;

import software.amazon.awssdk.services.ses.model.GetIdentityDkimAttributesRequest;

public class LibraryQuery extends SolrParametersQuery {
	private static final long serialVersionUID = 1L;
	

	public LibraryQuery(Index index, 
		Library library, 
		User user, 
		boolean facets, 
		Map<String, Object> filters) {
		
		super(index);
		
		setIncludeFacets(facets);
		
		if (library!=null) {
			Criteria criteria = library.getCriteria();
			if (criteria!=null) {
				Map<String, Object> parameters = criteria.getParameters();
				for (String parametername : parameters.keySet()) {
					getFilterParameters().put(parametername, parameters.get(parametername));
				}
			}
		}
		
		getParameters().put("type", "[text, idoc]");
		getParameters().put("sort", "modified");
		getParameters().put("head", "true");
		
		getParameters().put("state", ENABLED);

		
		getParameters().put("domain", String.valueOf(getDomain().getId()));
		getParameters().put("ascending", "false");
		
		
		if (filters!=null) {
			List<String> members = new ArrayList<String>();
			for (String filter : filters.keySet()) {
				if ("text".equals(filter)) {
					getParameters().put("text", filters.get(filter));
				}
				else
				if ("facets".equals(filter)) {
					members.addAll((List<String>)filters.get(filter));
				}
				else {
					Attribute attribute = getAttribute(filter);
					if (attribute!=null) {
						if (attribute.isFilterable() && attribute.isDate()) {
							String range = toSolrDateRange((String)filters.get(filter));
							String memberid = attribute.getUniqueName()+"datemember/"+range;
							members.add(memberid);
						}
						else {
							getParameters().put(attribute.getUniqueName()+"name", filters.get(filter));
						}
					}
					else {
						Classifier classifier = getClassifier(filter);
						if (classifier!=null) {
							List<String> values = (List<String>)filters.get(filter);
							for (String value : values) {
								String memberid = classifier.getUniqueName()+"member/"+value;
								members.add(memberid);
							}
						}
					}
				}
			}
			if (!members.isEmpty()) {
				getParameters().put("members", members);
			}
		}
				
		SecurityService service = ServiceLocator.getService(SecurityService.class);
		
		boolean admin = service.isMember(KbeeGlobalRole.DOMAIN_ADMIN.getId()); 
		boolean support = service.isMember(KbeeGlobalRole.SUPPORT.getId()); 
		
		if (!service.isRoot() && !admin && !support) {
			String readers = String.valueOf(user.getId());
			for (Group group : user.getGroups()) {
				readers = getReaders(group, readers);
			}
			getParameters().put("reader", "["+readers.trim()+"]");
		}
	}
	
	protected String getReaders(Group group, String readers) {
		
		StringBuilder str =new StringBuilder();
		
		String id = ((KbeeGroup)group).getId().toString();
		
		if (readers.contains(" "+id)) 
			return readers;
		
		str.append(readers);
		
		if (!" ".equals(readers)) 
			str.append(", ");
		
		str.append(((KbeeGroup)group).getId());
		String ret = str.toString();
		
		for (Group parent : ((KbeeGroup)group).getGroups()) {
			ret = getReaders(parent, ret);
		}
		return ret;
	}
	
	public Domain getDomain() {
		UserProfile profile = ServiceLocator.getService(UserService.class).getSessionUserProfile();
		Domain domain = profile.getDomain();
		return domain;
	}
	
	public User getSessionUser() {
		UserProfile profile = ServiceLocator.getService(UserService.class).getSessionUserProfile();
		return profile.getUser();
	}
	
	@Override
	public IqlService getIqlService() {
		return getDomain().getService(IqlService.class);
	}
	
	@Override
	public String[] fields() {
		String fields[] = { "id", "title", "score" };
		return fields;
	}
	

	private String toSolrDateRange(String value) {

	    String[] parts = value.trim().split("\\s+TO\\s+");

	    if (parts.length != 2) {
	        throw new IllegalArgumentException(
	                "Invalid date range: " + value);
	    }

	    return "[" + toSolrDate(parts[0])
	            + " TO " + toSolrDate(parts[1]) + "]";
	}

	private String toSolrDate(String value) {

	    value = value.trim();

	    if ("*".equals(value)) {
	        return value;
	    }

	    return LocalDate.parse(value) + "T00:00:00.000Z";
	}
	
	private Attribute getAttribute(String name) {
		for (Attribute attribute : getContentDao().getAttributes(getDomain())) {
			if (name.equalsIgnoreCase(attribute.getName()) || name.equalsIgnoreCase(attribute.getAlias())) {
				return attribute;
			}
		}
		return null;
	}
	
	private Classifier getClassifier(String name) {
		Classifier classifier = getContentDao().findClassifierByName(name, getDomain().getId());
		return classifier;
	}
	
	private ContentDao getContentDao() {
		return (ContentDao) ServiceLocator.getService(BeansService.class).getBean("contentDao");
	}
}
