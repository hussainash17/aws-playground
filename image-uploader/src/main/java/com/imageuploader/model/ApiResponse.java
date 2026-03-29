package com.imageuploader.model;

import java.util.HashMap;
import java.util.Map;

public class ApiResponse {

    private int statusCode;
    private Map<String, String> headers;
    private String body;

    public ApiResponse() {
        this.headers = new HashMap<>();
    }

    public static ApiResponse builder() {
        return new ApiResponse();
    }

    public ApiResponse statusCode(int statusCode) {
        this.statusCode = statusCode;
        return this;
    }

    public ApiResponse headers(Map<String, String> headers) {
        this.headers = headers;
        return this;
    }

    public ApiResponse body(String body) {
        this.body = body;
        return this;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public void setHeaders(Map<String, String> headers) {
        this.headers = headers;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }
}
