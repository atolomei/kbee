package kbee.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import kbee.api.model.ApiEvent;
import kbee.api.model.ApiResponse;
import kbee.api.model.ApiSearch;

class RecentQueriesTest {

    //private static final String BASE_URL =
    //        "http://localhost:8080/api";

    private static final String BASE_URL =
            "https://lex.kbee.io/api";

    private static final String DOMAIN = "pjsf";

    @Test
    void recentQueries() {

        RestTemplate restTemplate = new RestTemplate();

        String body = String.join("\n",
                "{",
                "  \"externalUser\": \"root\",",
                "  \"page\": 0,",
                "  \"pageSize\": 25",
                "}"
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(java.util.Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setBasicAuth("root@pjsf", "1Aqqqqqq");

        HttpEntity<String> request =
                new HttpEntity<>(body, headers);

        ResponseEntity<ApiResponse<ApiEvent<ApiSearch>>> response =
                restTemplate.exchange(
                        BASE_URL + "/" + DOMAIN + "/queries",
                        HttpMethod.POST,
                        request,
                        new ParameterizedTypeReference<
                                ApiResponse<ApiEvent<ApiSearch>>>() {}
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getPage());

        for (ApiEvent<ApiSearch> event : response.getBody().getPage()) {

            assertNotNull(event.getId());
            assertNotNull(event.getObject());

            assertEquals(
                    "root",
                    event.getObject().getExternalUser());
        }

        System.out.println(response.getBody());
    }
}