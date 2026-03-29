# 🖼️ Image Uploader — Serverless on LocalStack

A complete serverless image upload system built with **AWS Lambda (Java 17)**, **S3**, **DynamoDB**, and **API Gateway**, running entirely on **LocalStack**.

## 📋 Architecture

```
┌─────────────┐     ┌──────────────────┐     ┌─────────────┐
│   Client     │────▸│  API Gateway     │────▸│   Lambda     │
│  (curl/app)  │◂────│  (REST API)      │◂────│  (Java 17)   │
└─────────────┘     └──────────────────┘     └──────┬──────┘
                                                     │
                                          ┌──────────┼──────────┐
                                          │                     │
                                    ┌─────▾─────┐       ┌──────▾──────┐
                                    │    S3      │       │  DynamoDB   │
                                    │  (images)  │       │ (metadata)  │
                                    └───────────┘       └─────────────┘
```

## ✨ Features

- **Upload images** via Base64-encoded JSON payloads
- **List all uploaded images** with metadata
- **Get single image metadata** by ID
- **Download images** with a **hard limit of 5 downloads per image**
- **Atomic download counter** using DynamoDB conditional expressions (race-condition safe)

## 📁 Project Structure

```
image-uploader/
├── src/main/java/com/imageuploader/
│   ├── handler/
│   │   ├── UploadImageHandler.java      # POST /images/upload
│   │   ├── GetImageHandler.java         # GET  /images/{imageId}
│   │   ├── ListImagesHandler.java       # GET  /images
│   │   └── DownloadImageHandler.java    # GET  /images/{imageId}/download
│   ├── model/
│   │   ├── ImageMetadata.java           # DynamoDB entity POJO
│   │   └── ApiResponse.java             # Generic API response wrapper
│   ├── service/
│   │   ├── S3Service.java               # S3 upload/download operations
│   │   └── DynamoDBService.java         # DynamoDB CRUD + atomic counter
│   └── util/
│       └── ResponseBuilder.java         # HTTP response builder utility
├── setup/
│   ├── create_resources.sh              # Full setup & deployment script
│   └── iam_role_policy.json             # IAM role policy for Lambda
├── pom.xml                              # Maven build configuration
└── README.md                            # This file
```

## 🛠️ Prerequisites

1. **Java 17** installed
   ```bash
   java -version  # Should show 17.x
   ```

2. **Apache Maven** installed
   ```bash
   mvn -version   # Should show 3.x+
   ```

3. **LocalStack** running
   ```bash
   docker run --rm -it -p 4566:4566 localstack/localstack
   ```

4. **AWS CLI** configured with dummy credentials
   ```bash
   aws configure set aws_access_key_id test
   aws configure set aws_secret_access_key test
   aws configure set region us-east-1
   ```

## 🚀 Build & Deploy

```bash
# Make the setup script executable
chmod +x setup/create_resources.sh

# Run the full setup (builds JAR + creates all AWS resources)
./setup/create_resources.sh
```

The script will output the **API Base URL** upon completion. It looks like:
```
http://localhost:4566/restapis/{api-id}/dev/_user_request_
```

Save this URL — you'll need it for all API calls below.

## 📡 API Endpoints

| Method | Path                              | Description                      |
| ------ | --------------------------------- | -------------------------------- |
| POST   | `/images/upload`                  | Upload a new image               |
| GET    | `/images`                         | List all uploaded images         |
| GET    | `/images/{imageId}`               | Get metadata for a single image  |
| GET    | `/images/{imageId}/download`      | Download the image (max 5 times) |

## 🧪 Curl Examples

> Replace `{BASE_URL}` with the URL printed by the setup script.

### 1. Upload an Image

```bash
# Encode a local image to base64 and upload
curl -X POST {BASE_URL}/images/upload \
  -H "Content-Type: application/json" \
  -d '{
    "filename": "photo.jpg",
    "contentType": "image/jpeg",
    "imageBase64": "'$(base64 -w 0 photo.jpg)'"
  }'
```

**Response (201):**
```json
{
  "imageId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "filename": "photo.jpg",
  "s3Url": "http://localhost:4566/image-upload-bucket/uploads/a1b2.../photo.jpg",
  "uploadedAt": "2026-03-29T14:00:00.000Z",
  "message": "Image uploaded successfully"
}
```

### 2. List All Images

```bash
curl {BASE_URL}/images
```

**Response (200):**
```json
{
  "images": [
    {
      "imageId": "a1b2c3d4-...",
      "filename": "photo.jpg",
      "s3Key": "uploads/a1b2.../photo.jpg",
      "s3Url": "http://localhost:4566/image-upload-bucket/uploads/a1b2.../photo.jpg",
      "uploadedAt": "2026-03-29T14:00:00.000Z",
      "contentType": "image/jpeg",
      "sizeBytes": 45231,
      "downloadCount": 0,
      "downloadLimit": 5,
      "downloadsRemaining": 5
    }
  ],
  "count": 1
}
```

### 3. Get Image Metadata

```bash
curl {BASE_URL}/images/{imageId}
```

**Response (200):**
```json
{
  "imageId": "a1b2c3d4-...",
  "filename": "photo.jpg",
  "s3Key": "uploads/a1b2.../photo.jpg",
  "s3Url": "http://localhost:4566/image-upload-bucket/uploads/a1b2.../photo.jpg",
  "uploadedAt": "2026-03-29T14:00:00.000Z",
  "contentType": "image/jpeg",
  "sizeBytes": 45231,
  "downloadCount": 2,
  "downloadLimit": 5,
  "downloadsRemaining": 3
}
```

### 4. Download Image

```bash
# Download and save to file
curl {BASE_URL}/images/{imageId}/download -o downloaded_image.jpg
```

**Response Headers:**
```
Content-Type: image/jpeg
X-Download-Count: 3
X-Downloads-Remaining: 2
```

### 5. Download Limit Reached (after 5 downloads)

```bash
curl {BASE_URL}/images/{imageId}/download
```

**Response (403):**
```json
{
  "error": "Download limit reached",
  "message": "This image has reached its maximum download limit of 5 and can no longer be downloaded."
}
```

## 🔒 Download Limit — How It Works

Each image has a **hard limit of 5 lifetime downloads**. The counter is managed atomically using DynamoDB's `UpdateItem` with a conditional expression:

```
UpdateExpression:    SET downloadCount = downloadCount + :inc
ConditionExpression: downloadCount < :limit
```

This ensures:
- **Thread safety**: Two simultaneous requests cannot both bypass the limit
- **Atomic increment**: The read + write is a single DynamoDB operation
- **No race conditions**: If the limit is already reached, DynamoDB throws `ConditionalCheckFailedException`

## 🏗️ AWS Resources Created

| Service    | Resource Name       | Details                          |
| ---------- | ------------------- | -------------------------------- |
| S3         | `image-upload-bucket` | Stores uploaded image files      |
| DynamoDB   | `ImageMetadata`     | Stores image metadata + counters |
| Lambda     | `upload-image`      | Handles image uploads            |
| Lambda     | `get-image`         | Retrieves image metadata         |
| Lambda     | `list-images`       | Lists all images                 |
| Lambda     | `download-image`    | Downloads images with limit      |
| API Gateway| `ImageUploaderAPI`  | REST API with proxy integrations |
| IAM        | `lambda-role`       | Execution role for Lambdas       |

## 📝 DynamoDB Schema

**Table: ImageMetadata**

| Attribute      | Type   | Description                  |
| -------------- | ------ | ---------------------------- |
| `imageId` (PK) | String | UUID, partition key          |
| `filename`     | String | Original file name           |
| `s3Key`        | String | S3 object key path           |
| `s3Url`        | String | Full LocalStack S3 URL       |
| `uploadedAt`   | String | ISO 8601 timestamp           |
| `contentType`  | String | MIME type (e.g., image/jpeg) |
| `sizeBytes`    | Number | File size in bytes           |
| `downloadCount`| Number | Current download count       |
| `downloadLimit`| Number | Max downloads allowed (5)    |

---

**Built for learning AWS services with LocalStack** 🎓
