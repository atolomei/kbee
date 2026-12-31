package kbee.api.service;

import com.novamens.service.SystemService;

import kbee.api.model.ApiEvent;
import kbee.api.model.ApiEventType;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;

public interface AuditService extends SystemService  {

    <T> ApiEvent<T> getEvent(
    	String id,
    	Class<T> payloadClass);
    
	<T> ApiResponse<ApiEvent<T>> search(
		ApiEventType type,
		ApiSearch search,
		Class<T> payloadClass);
    
    void publish(
    	ApiEvent<?> event);
}