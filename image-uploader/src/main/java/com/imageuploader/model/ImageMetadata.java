package com.imageuploader.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ImageMetadata {

    @JsonProperty("imageId")
    private String imageId;

    @JsonProperty("filename")
    private String filename;

    @JsonProperty("s3Key")
    private String s3Key;

    @JsonProperty("s3Url")
    private String s3Url;

    @JsonProperty("uploadedAt")
    private String uploadedAt;

    @JsonProperty("contentType")
    private String contentType;

    @JsonProperty("sizeBytes")
    private long sizeBytes;

    @JsonProperty("downloadCount")
    private int downloadCount;

    @JsonProperty("downloadLimit")
    private int downloadLimit;

    @JsonProperty("downloadsRemaining")
    private Integer downloadsRemaining;

    public ImageMetadata() {
    }

    // Getters and Setters

    public String getImageId() {
        return imageId;
    }

    public void setImageId(String imageId) {
        this.imageId = imageId;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getS3Key() {
        return s3Key;
    }

    public void setS3Key(String s3Key) {
        this.s3Key = s3Key;
    }

    public String getS3Url() {
        return s3Url;
    }

    public void setS3Url(String s3Url) {
        this.s3Url = s3Url;
    }

    public String getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(String uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public int getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(int downloadCount) {
        this.downloadCount = downloadCount;
    }

    public int getDownloadLimit() {
        return downloadLimit;
    }

    public void setDownloadLimit(int downloadLimit) {
        this.downloadLimit = downloadLimit;
    }

    public Integer getDownloadsRemaining() {
        return downloadsRemaining;
    }

    public void setDownloadsRemaining(Integer downloadsRemaining) {
        this.downloadsRemaining = downloadsRemaining;
    }
}
