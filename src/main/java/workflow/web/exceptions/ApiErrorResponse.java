package workflow.web.exceptions;

import java.util.Map;

public class ApiErrorResponse {
    public String code;
    public String message;
    public Map<String, String> fieldErrors;

    public ApiErrorResponse(String code, String message) {
        this.code = code;
        this.message = message;
        this.fieldErrors = Map.of();
    }

    public ApiErrorResponse(String code, String message, Map<String, String> fieldErrors) {
        this.code = code;
        this.message = message;
        this.fieldErrors = fieldErrors;
    }
}