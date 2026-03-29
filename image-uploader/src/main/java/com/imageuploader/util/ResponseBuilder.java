package com.imageuploader.util;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.util.HashMap;
import java.util.Map;

public class ResponseBuilder {

    private static final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    private static Map<String, String> defaultHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Access-Control-Allow-Origin", "*");
        return headers;
    }

    public static APIGatewayProxyResponseEvent ok(Object body) {
        return buildResponse(200, body);
    }

    public static APIGatewayProxyResponseEvent created(Object body) {
        return buildResponse(201, body);
    }

    public static APIGatewayProxyResponseEvent notFound(String message) {
        Map<String, String> errorBody = new HashMap<>();
        errorBody.put("error", message);
        return buildResponse(404, errorBody);
    }

    public static APIGatewayProxyResponseEvent forbidden(String message) {
        Map<String, String> errorBody = new HashMap<>();
        errorBody.put("error", message);
        return buildResponse(403, errorBody);
    }

    public static APIGatewayProxyResponseEvent forbidden(Map<String, String> body) {
        return buildResponse(403, body);
    }

    public static APIGatewayProxyResponseEvent error(String message) {
        Map<String, String> errorBody = new HashMap<>();
        errorBody.put("error", message);
        return buildResponse(500, errorBody);
    }

    public static APIGatewayProxyResponseEvent buildResponse(int statusCode, Object body) {
        APIGatewayProxyResponseEvent response = new APIGatewayProxyResponseEvent();
        response.setStatusCode(statusCode);
        response.setHeaders(defaultHeaders());
        try {
            String jsonBody = objectMapper.writeValueAsString(body);
            response.setBody(jsonBody);
        } catch (JsonProcessingException e) {
            response.setBody("{\"error\": \"Failed to serialize response\"}");
        }
        return response;
    }

    public static APIGatewayProxyResponseEvent buildBinaryResponse(int statusCode,
                                                                     String base64Body,
                                                                     Map<String, String> extraHeaders) {
        APIGatewayProxyResponseEvent response = new APIGatewayProxyResponseEvent();
        response.setStatusCode(statusCode);
        Map<String, String> headers = defaultHeaders();
        if (extraHeaders != null) {
            headers.putAll(extraHeaders);
        }
        response.setHeaders(headers);
        response.setBody(base64Body);
        response.setIsBase64Encoded(true);
        return response;
    }

    public static ObjectMapper getObjectMapper() {
        return objectMapper;
    }
}
