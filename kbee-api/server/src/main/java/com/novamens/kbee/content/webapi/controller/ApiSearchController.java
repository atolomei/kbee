package com.novamens.kbee.content.webapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.novamens.kbee.content.webapi.traffic.TrafficControlService;
import com.novamens.kbee.content.webapi.traffic.TrafficPass;
import com.novamens.metrics.SystemMetricsService;
import com.novamens.service.ServiceLocator;

import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiResponses;
import io.swagger.annotations.Authorization;

import kbee.api.handler.QueryExecutionHandler;
import kbee.api.handler.SearchHandler;
import kbee.api.model.ApiEvent;
import kbee.api.model.ApiEventType;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchMode;
import kbee.api.model.ApiSearchResult;
import kbee.api.service.AuditService;

@RestController
public class ApiSearchController extends ApiBaseController {

    @ApiOperation(
        value = "Search Files",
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
            message = "1200 - Domain not found\n"
                    + "1275 - Device not found"
        )
    })
    @RequestMapping(
        value = "/{domain}/search",
        method = RequestMethod.POST
    )
    public ResponseEntity<ApiResponse<ApiSearchResult>> search(
            @PathVariable("domain") String domain,
            @RequestBody ApiSearch search,
            @RequestHeader(value = "Device", required = false) String deviceId) {

        checkDevice(deviceId);

        TrafficControlService trafficService =
                ServiceLocator.getService(TrafficControlService.class);

        TrafficPass pass = trafficService.getPass();

        try {
            ServiceLocator.getService(SystemMetricsService.class)
                    .getMeterAPIGet().mark();

            ApiSearchMode mode =
                    search.getOptions() != null
                    && search.getOptions().getMode() != null
                    ? search.getOptions().getMode()
                    : ApiSearchMode.LEXICAL;

            SearchHandler handler =
                    (SearchHandler) getHandler(
                            "search-" + mode.name().toLowerCase());

            ApiResponse<ApiSearchResult> response =
                    handler.handle(search);

            return ResponseEntity.ok(response);

        } finally {
            trafficService.release(pass);
        }
    }

    @ApiOperation(
        value = "Search Recent Queries",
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
        value = "/{domain}/queries",
        method = RequestMethod.POST
    )
    public ResponseEntity<ApiResponse<ApiEvent<ApiSearch>>> searchRecentQueries(
            @PathVariable("domain") String domain,
            @RequestBody ApiSearch search) {

        ApiResponse<ApiEvent<ApiSearch>> response =
                ServiceLocator.getService(AuditService.class)
                        .search(
                            ApiEventType.Search,
                            search,
                            ApiSearch.class
                        );

        return ResponseEntity.ok(response);
    }

    @ApiOperation(
        value = "Execute Query",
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
            message = "1200 - Domain not found\n"
                    + "1275 - Device not found"
        )
    })
    @RequestMapping(
        value = "/{domain}/queries/{queryId}/execute",
        method = RequestMethod.POST
    )
    public ResponseEntity<ApiResponse<ApiSearchResult>> executeQuery(
            @PathVariable("domain") String domain,
            @PathVariable("queryId") String queryId,
            @RequestHeader(value = "Device", required = false) String deviceId) {

        checkDevice(deviceId);

        TrafficControlService trafficService =
                ServiceLocator.getService(TrafficControlService.class);

        TrafficPass pass = trafficService.getPass();

        try {
            ServiceLocator.getService(SystemMetricsService.class)
                    .getMeterAPIGet().mark();

            ApiEvent<ApiSearch> event =
                    ServiceLocator.getService(AuditService.class)
                            .getEvent(queryId, ApiSearch.class);

            if (event == null) {
                return ResponseEntity.notFound().build();
            }

            ApiSearch search = event.getObject();

            ApiSearchMode mode =
                    search.getOptions() != null
                    && search.getOptions().getMode() != null
                    ? search.getOptions().getMode()
                    : ApiSearchMode.LEXICAL;

            QueryExecutionHandler handler =
                    (QueryExecutionHandler) getHandler(
                            "query-execution-" + mode.name().toLowerCase());

            ApiResponse<ApiSearchResult> response =
                    handler.handle(search);

            return ResponseEntity.ok(response);

        } finally {
            trafficService.release(pass);
        }
    }
}