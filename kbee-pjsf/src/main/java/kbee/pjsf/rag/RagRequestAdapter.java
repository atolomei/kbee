package kbee.pjsf.rag;


import kbee.api.model.ApiSearch;
import kbee.api.model.ApiSearchOptions;
import kbee.rag.api.request.RagRequest;

public class RagRequestAdapter {

    public RagRequest adapt(ApiSearch request) {

        ApiSearchOptions options = request.getOptions() == null
                ? new ApiSearchOptions()
                : request.getOptions();

        return new RagRequest(
                request.getText(),
                request.getFilters(),
                options.getTopK(),
                options.getLlm(),
                null,
                null
        );
    }

//    private Integer getInteger(Map<String, Object> options, String key) {
//
//        Object value = options.get(key);
//
//        return value instanceof Number number
//                ? number.intValue()
//                : null;
//    }
//
//    private String getString(Map<String, Object> options, String key) {
//
//        Object value = options.get(key);
//
//        return value instanceof String text
//                ? text
//                : null;
//    }
}