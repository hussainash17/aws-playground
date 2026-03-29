package com.imageuploader.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.imageuploader.model.ImageMetadata;
import com.imageuploader.service.DynamoDBService;
import com.imageuploader.service.S3Service;
import com.imageuploader.util.ResponseBuilder;

import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UploadImageHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private static final Logger LOGGER = Logger.getLogger(UploadImageHandler.class.getName());
    private static final ObjectMapper objectMapper = ResponseBuilder.getObjectMapper();

    private final S3Service s3Service;
    private final DynamoDBService dynamoDBService;

    public UploadImageHandler() {
        this.s3Service = new S3Service();
        this.dynamoDBService = new DynamoDBService();
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent event, Context context) {
        LOGGER.info("UploadImageHandler invoked");

        try {
            // Parse the request body
            String body = event.getBody();
            if (body == null || body.isBlank()) {
                return ResponseBuilder.buildResponse(400, Map.of("error", "Request body is required"));
            }

            JsonNode requestNode = objectMapper.readTree(body);

            String filename = requestNode.has("filename") ? requestNode.get("filename").asText() : null;
            String contentType = requestNode.has("contentType") ? requestNode.get("contentType").asText() : null;
            String imageBase64 = requestNode.has("imageBase64") ? requestNode.get("imageBase64").asText() : null;

            // Validate required fields
            if (filename == null || filename.isBlank()) {
                return ResponseBuilder.buildResponse(400, Map.of("error", "filename is required"));
            }
            if (contentType == null || contentType.isBlank()) {
                return ResponseBuilder.buildResponse(400, Map.of("error", "contentType is required"));
            }
            if (imageBase64 == null || imageBase64.isBlank()) {
                return ResponseBuilder.buildResponse(400, Map.of("error", "imageBase64 is required"));
            }

            // Decode Base64 image
            byte[] imageBytes = Base64.getDecoder().decode(imageBase64);
            LOGGER.info("Decoded image: " + imageBytes.length + " bytes");

            // Generate imageId and S3 key
            String imageId = UUID.randomUUID().toString();
            String s3Key = "uploads/" + imageId + "/" + filename;

            // Upload to S3
            String s3Url = s3Service.uploadImage(s3Key, imageBytes, contentType);

            // Build metadata
            ImageMetadata metadata = new ImageMetadata();
            metadata.setImageId(imageId);
            metadata.setFilename(filename);
            metadata.setS3Key(s3Key);
            metadata.setS3Url(s3Url);
            metadata.setUploadedAt(Instant.now().toString());
            metadata.setContentType(contentType);
            metadata.setSizeBytes(imageBytes.length);
            metadata.setDownloadCount(0);
            metadata.setDownloadLimit(5);

            // Save to DynamoDB
            dynamoDBService.saveMetadata(metadata);

            // Build success response
            Map<String, Object> responseBody = new LinkedHashMap<>();
            responseBody.put("imageId", imageId);
            responseBody.put("filename", filename);
            responseBody.put("s3Url", s3Url);
            responseBody.put("uploadedAt", metadata.getUploadedAt());
            responseBody.put("message", "Image uploaded successfully");

            LOGGER.info("Image uploaded successfully: " + imageId);
            return ResponseBuilder.created(responseBody);

        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Invalid Base64 input", e);
            return ResponseBuilder.buildResponse(400, Map.of("error", "Invalid Base64 encoded image data"));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error uploading image", e);
            return ResponseBuilder.error("Internal server error: " + e.getMessage());
        }
    }
}
