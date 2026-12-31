package com.novamens.kbee.content.webapi.controller;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.novamens.service.ServiceLocator;

import io.swagger.annotations.ApiResponses;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.Authorization;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchResult;
import kbee.api.service.RagService;

@RestController
public class RagController {


    public RagController() {
    }

    @ApiOperation (
            value = "Rag Search",
            authorizations = {
                    @Authorization(value = "basicAuth"),
                    @Authorization(value = "bearerAuth")
            }
    )
    @ApiResponses(value = {
            @io.swagger.annotations.ApiResponse(
                    code = 200,
                    message = "Ok"
            ),
            @io.swagger.annotations.ApiResponse(
                    code = 404,
                    message = "1200 - Domain not found"
            )
    })
    @RequestMapping(
            value = "/{domain}/rag/search",
            method = RequestMethod.POST
    )
    public ResponseEntity<ApiResponse<ApiSearchResult>> searchFiles(
            @PathVariable("domain") String domain,
            @RequestBody ApiSearch search) {
    	
    	
    	ApiResponse<ApiSearchResult> response = ServiceLocator
    		.getService(RagService.class)
    		.search(search);
    	
    	return new ResponseEntity<ApiResponse<ApiSearchResult>>(
    		response, 
    		HttpStatus.OK);
    }
}