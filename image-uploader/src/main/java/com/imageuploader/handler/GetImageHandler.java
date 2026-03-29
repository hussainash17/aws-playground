package com.imageuploader.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.imageuploader.model.ImageMetadata;
import com.imageuploader.service.DynamoDBService;
import com.imageuploader.util.ResponseBuilder;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GetImageHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private static final Logger LOGGER = Logger.getLogger(GetImageHandler.class.getName());

    private final DynamoDBService dynamoDBService;

    public GetImageHandler() {
        this.dynamoDBService = new DynamoDBService();
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent event, Context context) {
        LOGGER.info("GetImageHandler invoked");

        try {
            // Extract imageId from path parameters
            Map<String, String> pathParams = event.getPathParameters();
            if (pathParams == null || !pathParams.containsKey("imageId")) {
                return ResponseBuilder.buildResponse(400, Map.of("error", "imageId path parameter is required"));
            }

            String imageId = pathParams.get("imageId");
            LOGGER.info("Fetching metadata for imageId: " + imageId);

            // Get metadata from DynamoDB
            ImageMetadata metadata = dynamoDBService.getMetadata(imageId);

            if (metadata == null) {
                return ResponseBuilder.notFound("Image not found");
            }

            // Calculate downloads remaining
            int downloadsRemaining = metadata.getDownloadLimit() - metadata.getDownloadCount();
            metadata.setDownloadsRemaining(downloadsRemaining);

            LOGGER.info("Returning metadata for imageId: " + imageId);
            return ResponseBuilder.ok(metadata);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error getting image metadata", e);
            return ResponseBuilder.error("Internal server error: " + e.getMessage());
        }
    }
}
