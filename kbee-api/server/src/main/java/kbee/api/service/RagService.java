package kbee.api.service;

import kbee.api.model.ApiSearch;

import com.novamens.service.SystemService;

import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearchResult;

public interface RagService  extends SystemService {

    ApiResponse<ApiSearchResult> search(
            ApiSearch request
    );
    
    ApiResponse<ApiSearchResult> execute(
            ApiSearch request
    );

}