package com.research.tasktracker.dto;

public class WebhookDispatchResult {

    private boolean success;
    private Integer httpStatusCode;
    private String responseBody;
    private String errorMessage;

    public WebhookDispatchResult() {
    }

    public WebhookDispatchResult(boolean success, Integer httpStatusCode, String responseBody, String errorMessage) {
        this.success = success;
        this.httpStatusCode = httpStatusCode;
        this.responseBody = responseBody;
        this.errorMessage = errorMessage;
    }

    public static WebhookDispatchResult success(int httpStatusCode, String responseBody) {
        return new WebhookDispatchResult(true, httpStatusCode, responseBody, null);
    }

    public static WebhookDispatchResult failure(Integer httpStatusCode, String responseBody, String errorMessage) {
        return new WebhookDispatchResult(false, httpStatusCode, responseBody, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public Integer getHttpStatusCode() {
        return httpStatusCode;
    }

    public void setHttpStatusCode(Integer httpStatusCode) {
        this.httpStatusCode = httpStatusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }

    public void setResponseBody(String responseBody) {
        this.responseBody = responseBody;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}