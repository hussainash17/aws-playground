package com.imageuploader.service;

import com.imageuploader.model.ImageMetadata;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DynamoDBService {

    private static final Logger LOGGER = Logger.getLogger(DynamoDBService.class.getName());

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public DynamoDBService() {
        String endpoint = System.getenv("LOCALSTACK_ENDPOINT") != null
                ? System.getenv("LOCALSTACK_ENDPOINT")
                : "http://localhost:4566";

        this.tableName = System.getenv("DYNAMODB_TABLE") != null
                ? System.getenv("DYNAMODB_TABLE")
                : "ImageMetadata";

        this.dynamoDbClient = DynamoDbClient.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("test", "test")))
                .region(Region.US_EAST_1)
                .build();

        LOGGER.info("DynamoDBService initialized with endpoint: " + endpoint + ", table: " + this.tableName);
    }

    /**
     * Saves image metadata to DynamoDB.
     */
    public void saveMetadata(ImageMetadata metadata) {
        LOGGER.info("Saving metadata for imageId: " + metadata.getImageId());

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("imageId", AttributeValue.builder().s(metadata.getImageId()).build());
        item.put("filename", AttributeValue.builder().s(metadata.getFilename()).build());
        item.put("s3Key", AttributeValue.builder().s(metadata.getS3Key()).build());
        item.put("s3Url", AttributeValue.builder().s(metadata.getS3Url()).build());
        item.put("uploadedAt", AttributeValue.builder().s(metadata.getUploadedAt()).build());
        item.put("contentType", AttributeValue.builder().s(metadata.getContentType()).build());
        item.put("sizeBytes", AttributeValue.builder().n(String.valueOf(metadata.getSizeBytes())).build());
        item.put("downloadCount", AttributeValue.builder().n(String.valueOf(metadata.getDownloadCount())).build());
        item.put("downloadLimit", AttributeValue.builder().n(String.valueOf(metadata.getDownloadLimit())).build());

        PutItemRequest putRequest = PutItemRequest.builder()
                .tableName(tableName)
                .item(item)
                .build();

        dynamoDbClient.putItem(putRequest);
        LOGGER.info("Metadata saved successfully for imageId: " + metadata.getImageId());
    }

    /**
     * Retrieves image metadata by imageId.
     *
     * @return ImageMetadata or null if not found
     */
    public ImageMetadata getMetadata(String imageId) {
        LOGGER.info("Getting metadata for imageId: " + imageId);

        Map<String, AttributeValue> key = new HashMap<>();
        key.put("imageId", AttributeValue.builder().s(imageId).build());

        GetItemRequest getRequest = GetItemRequest.builder()
                .tableName(tableName)
                .key(key)
                .build();

        GetItemResponse response = dynamoDbClient.getItem(getRequest);

        if (!response.hasItem() || response.item().isEmpty()) {
            LOGGER.info("No metadata found for imageId: " + imageId);
            return null;
        }

        return mapToMetadata(response.item());
    }

    /**
     * Lists all image metadata from the table.
     */
    public List<ImageMetadata> listAllMetadata() {
        LOGGER.info("Listing all image metadata");

        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(tableName)
                .build();

        ScanResponse response = dynamoDbClient.scan(scanRequest);

        List<ImageMetadata> metadataList = new ArrayList<>();
        for (Map<String, AttributeValue> item : response.items()) {
            metadataList.add(mapToMetadata(item));
        }

        LOGGER.info("Found " + metadataList.size() + " images");
        return metadataList;
    }

    /**
     * Atomically increments the download count for an image.
     * Uses a conditional expression to ensure the count doesn't exceed the limit.
     *
     * @param imageId the image ID
     * @return updated ImageMetadata
     * @throws DynamoDbException with ConditionalCheckFailedException if limit reached
     */
    public ImageMetadata incrementDownloadCount(String imageId) {
        LOGGER.info("Incrementing download count for imageId: " + imageId);

        Map<String, AttributeValue> key = new HashMap<>();
        key.put("imageId", AttributeValue.builder().s(imageId).build());

        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":inc", AttributeValue.builder().n("1").build());
        expressionValues.put(":limit", AttributeValue.builder().n("5").build());

        UpdateItemRequest updateRequest = UpdateItemRequest.builder()
                .tableName(tableName)
                .key(key)
                .updateExpression("SET downloadCount = downloadCount + :inc")
                .conditionExpression("downloadCount < :limit")
                .expressionAttributeValues(expressionValues)
                .returnValues(ReturnValue.ALL_NEW)
                .build();

        UpdateItemResponse response = dynamoDbClient.updateItem(updateRequest);
        LOGGER.info("Download count incremented successfully for imageId: " + imageId);

        return mapToMetadata(response.attributes());
    }

    /**
     * Maps a DynamoDB item to an ImageMetadata object.
     */
    private ImageMetadata mapToMetadata(Map<String, AttributeValue> item) {
        ImageMetadata metadata = new ImageMetadata();
        metadata.setImageId(getStringValue(item, "imageId"));
        metadata.setFilename(getStringValue(item, "filename"));
        metadata.setS3Key(getStringValue(item, "s3Key"));
        metadata.setS3Url(getStringValue(item, "s3Url"));
        metadata.setUploadedAt(getStringValue(item, "uploadedAt"));
        metadata.setContentType(getStringValue(item, "contentType"));

        String sizeBytes = getNumberValue(item, "sizeBytes");
        metadata.setSizeBytes(sizeBytes != null ? Long.parseLong(sizeBytes) : 0);

        String downloadCount = getNumberValue(item, "downloadCount");
        metadata.setDownloadCount(downloadCount != null ? Integer.parseInt(downloadCount) : 0);

        String downloadLimit = getNumberValue(item, "downloadLimit");
        metadata.setDownloadLimit(downloadLimit != null ? Integer.parseInt(downloadLimit) : 5);

        return metadata;
    }

    private String getStringValue(Map<String, AttributeValue> item, String key) {
        AttributeValue value = item.get(key);
        return value != null ? value.s() : null;
    }

    private String getNumberValue(Map<String, AttributeValue> item, String key) {
        AttributeValue value = item.get(key);
        return value != null ? value.n() : null;
    }
}
