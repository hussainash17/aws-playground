package com.imageuploader.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.imageuploader.model.ImageMetadata;
import com.imageuploader.service.DynamoDBService;
import com.imageuploader.util.ResponseBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ListImagesHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private static final Logger LOGGER = Logger.getLogger(ListImagesHandler.class.getName());

    private final DynamoDBService dynamoDBService;

    public ListImagesHandler() {
        this.dynamoDBService = new DynamoDBService();
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent event, Context context) {
        LOGGER.info("ListImagesHandler invoked");

        try {
            // Get all metadata from DynamoDB
            List<ImageMetadata> images = dynamoDBService.listAllMetadata();

            // Calculate downloads remaining for each image
            for (ImageMetadata image : images) {
                int downloadsRemaining = image.getDownloadLimit() - image.getDownloadCount();
                image.setDownloadsRemaining(downloadsRemaining);
            }

            // Build response
            Map<String, Object> responseBody = new LinkedHashMap<>();
            responseBody.put("images", images);
            responseBody.put("count", images.size());

            LOGGER.info("Returning " + images.size() + " images");
            return ResponseBuilder.ok(responseBody);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error listing images", e);
            return ResponseBuilder.error("Internal server error: " + e.getMessage());
        }
    }
}
