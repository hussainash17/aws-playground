package com.imageuploader.service;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;
import java.util.logging.Level;
import java.util.logging.Logger;

public class S3Service {

    private static final Logger LOGGER = Logger.getLogger(S3Service.class.getName());

    private final S3Client s3Client;
    private final String bucketName;
    private final String endpoint;

    public S3Service() {
        this.endpoint = System.getenv("LOCALSTACK_ENDPOINT") != null
                ? System.getenv("LOCALSTACK_ENDPOINT")
                : "http://localhost:4566";

        this.bucketName = System.getenv("S3_BUCKET") != null
                ? System.getenv("S3_BUCKET")
                : "image-upload-bucket";

        this.s3Client = S3Client.builder()
                .endpointOverride(URI.create(this.endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("test", "test")))
                .region(Region.US_EAST_1)
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();

        LOGGER.info("S3Service initialized with endpoint: " + this.endpoint + ", bucket: " + this.bucketName);
    }

    /**
     * Uploads an image to S3 and returns the full S3 URL.
     *
     * @param s3Key       the S3 object key (e.g., uploads/{imageId}/{filename})
     * @param imageBytes  the raw image bytes
     * @param contentType the MIME content type (e.g., image/jpeg)
     * @return the full S3 URL for the uploaded object
     */
    public String uploadImage(String s3Key, byte[] imageBytes, String contentType) {
        LOGGER.info("Uploading image to S3: bucket=" + bucketName + ", key=" + s3Key
                + ", size=" + imageBytes.length + " bytes, contentType=" + contentType);

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType(contentType)
                .build();

        s3Client.putObject(putRequest, RequestBody.fromBytes(imageBytes));

        String s3Url = this.endpoint + "/" + bucketName + "/" + s3Key;
        LOGGER.info("Image uploaded successfully. S3 URL: " + s3Url);
        return s3Url;
    }

    /**
     * Downloads an image from S3 and returns the raw bytes.
     *
     * @param s3Key the S3 object key
     * @return the image bytes
     */
    public byte[] downloadImage(String s3Key) {
        LOGGER.info("Downloading image from S3: bucket=" + bucketName + ", key=" + s3Key);

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .build();

        try {
            byte[] bytes = s3Client.getObjectAsBytes(getRequest).asByteArray();
            LOGGER.info("Downloaded " + bytes.length + " bytes from S3");
            return bytes;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to download image from S3: " + s3Key, e);
            throw e;
        }
    }
}
