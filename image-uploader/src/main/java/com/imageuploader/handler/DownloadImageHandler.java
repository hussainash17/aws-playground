package com.imageuploader.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.imageuploader.model.ImageMetadata;
import com.imageuploader.service.DynamoDBService;
import com.imageuploader.service.S3Service;
import com.imageuploader.util.ResponseBuilder;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DownloadImageHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private static final Logger LOGGER = Logger.getLogger(DownloadImageHandler.class.getName());

    private final S3Service s3Service;
    private final DynamoDBService dynamoDBService;

    public DownloadImageHandler() {
        this.s3Service = new S3Service();
        this.dynamoDBService = new DynamoDBService();
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent event, Context context) {
        LOGGER.info("DownloadImageHandler invoked");

        try {
            // Extract imageId from path parameters
            Map<String, String> pathParams = event.getPathParameters();
            if (pathParams == null || !pathParams.containsKey("imageId")) {
                return ResponseBuilder.buildResponse(400, Map.of("error", "imageId path parameter is required"));
            }

            String imageId = pathParams.get("imageId");
            LOGGER.info("Download requested for imageId: " + imageId);

            // Check if image exists
            ImageMetadata metadata = dynamoDBService.getMetadata(imageId);
            if (metadata == null) {
                return ResponseBuilder.notFound("Image not found");
            }

            // Try to atomically increment download count
            ImageMetadata updatedMetadata;
            try {
                updatedMetadata = dynamoDBService.incrementDownloadCount(imageId);
            } catch (Exception e) {
                // Check if it's a ConditionalCheckFailedException (download limit reached)
                if (e.getMessage() != null && e.getMessage().contains("ConditionalCheckFailedException")) {
                    LOGGER.warning("Download limit reached for imageId: " + imageId);
                    Map<String, String> errorBody = new LinkedHashMap<>();
                    errorBody.put("error", "Download limit reached");
                    errorBody.put("message", "This image has reached its maximum download limit of 5 and can no longer be downloaded.");
                    return ResponseBuilder.forbidden(errorBody);
                }
                // Check the exception class name as well (different SDK versions may wrap differently)
                String exceptionClassName = e.getClass().getSimpleName();
                if (exceptionClassName.contains("ConditionalCheckFailed")) {
                    LOGGER.warning("Download limit reached for imageId: " + imageId);
                    Map<String, String> errorBody = new LinkedHashMap<>();
                    errorBody.put("error", "Download limit reached");
                    errorBody.put("message", "This image has reached its maximum download limit of 5 and can no longer be downloaded.");
                    return ResponseBuilder.forbidden(errorBody);
                }
                throw e;
            }

            // Download image bytes from S3
            byte[] imageBytes = s3Service.downloadImage(metadata.getS3Key());

            // Base64 encode the image
            String base64Image = Base64.getEncoder().encodeToString(imageBytes);

            int newDownloadCount = updatedMetadata.getDownloadCount();
            int downloadsRemaining = 5 - newDownloadCount;

            // Build response with binary content
            Map<String, String> extraHeaders = new LinkedHashMap<>();
            extraHeaders.put("Content-Type", metadata.getContentType());
            extraHeaders.put("X-Download-Count", String.valueOf(newDownloadCount));
            extraHeaders.put("X-Downloads-Remaining", String.valueOf(downloadsRemaining));

            LOGGER.info("Image downloaded successfully. Download count: " + newDownloadCount
                    + ", remaining: " + downloadsRemaining);

            return ResponseBuilder.buildBinaryResponse(200, base64Image, extraHeaders);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error downloading image", e);
            return ResponseBuilder.error("Internal server error: " + e.getMessage());
        }
    }
}
