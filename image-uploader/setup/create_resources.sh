#!/bin/bash

# =============================================================================
# Image Uploader - LocalStack Resource Setup Script
# =============================================================================
# This script builds the Java project, creates all required AWS resources
# on LocalStack, and deploys Lambda functions with API Gateway integration.
#
# Uses 'awslocal' — the LocalStack CLI wrapper (no --endpoint-url needed).
# =============================================================================

set -e

ENDPOINT="http://localhost:4566"
REGION="us-east-1"
BUCKET_NAME="image-upload-bucket"
TABLE_NAME="ImageMetadata"
ROLE_ARN="arn:aws:iam::000000000000:role/lambda-role"
JAR_FILE="target/image-uploader-1.0.jar"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

print_step() {
    echo -e "\n${BLUE}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
    echo -e "${GREEN}▸ $1${NC}"
    echo -e "${BLUE}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
}

print_info() {
    echo -e "  ${YELLOW}→ $1${NC}"
}

print_error() {
    echo -e "  ${RED}✗ $1${NC}"
}

print_success() {
    echo -e "  ${GREEN}✓ $1${NC}"
}

# Change to project directory
cd "$PROJECT_DIR"

# =============================================================================
# Step 1: Build the fat JAR
# =============================================================================
print_step "Step 1: Building the fat JAR with Maven"

mvn clean package -q -DskipTests
if [ ! -f "$JAR_FILE" ]; then
    print_error "Build failed! JAR file not found at $JAR_FILE"
    exit 1
fi
JAR_SIZE=$(du -h "$JAR_FILE" | cut -f1)
print_success "JAR built successfully: $JAR_FILE ($JAR_SIZE)"

# =============================================================================
# Step 2: Create IAM Role (LocalStack accepts any ARN)
# =============================================================================
print_step "Step 2: Creating IAM Role"

awslocal iam create-role \
    --role-name lambda-role \
    --assume-role-policy-document '{"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"Service":"lambda.amazonaws.com"},"Action":"sts:AssumeRole"}]}' \
    --no-cli-pager 2>/dev/null || print_info "IAM role already exists (skipping)"

awslocal iam put-role-policy \
    --role-name lambda-role \
    --policy-name lambda-policy \
    --policy-document file://setup/iam_role_policy.json \
    --no-cli-pager 2>/dev/null || print_info "IAM policy already attached (skipping)"

print_success "IAM role created: $ROLE_ARN"

# =============================================================================
# Step 3: Create S3 Bucket
# =============================================================================
print_step "Step 3: Creating S3 Bucket"

awslocal s3 mb s3://$BUCKET_NAME \
    --no-cli-pager 2>/dev/null || print_info "S3 bucket already exists (skipping)"

print_success "S3 bucket created: $BUCKET_NAME"

# =============================================================================
# Step 4: Create DynamoDB Table
# =============================================================================
print_step "Step 4: Creating DynamoDB Table"

awslocal dynamodb create-table \
    --table-name $TABLE_NAME \
    --attribute-definitions AttributeName=imageId,AttributeType=S \
    --key-schema AttributeName=imageId,KeyType=HASH \
    --billing-mode PAY_PER_REQUEST \
    --no-cli-pager 2>/dev/null || print_info "DynamoDB table already exists (skipping)"

print_success "DynamoDB table created: $TABLE_NAME"

# =============================================================================
# Step 5: Create Lambda Functions
# =============================================================================
print_step "Step 5: Creating Lambda Functions"

LAMBDA_ENV="Variables={S3_BUCKET=$BUCKET_NAME,DYNAMODB_TABLE=$TABLE_NAME,DOWNLOAD_LIMIT=5,LOCALSTACK_ENDPOINT=$ENDPOINT}"

declare -A LAMBDAS
LAMBDAS["upload-image"]="com.imageuploader.handler.UploadImageHandler::handleRequest"
LAMBDAS["get-image"]="com.imageuploader.handler.GetImageHandler::handleRequest"
LAMBDAS["list-images"]="com.imageuploader.handler.ListImagesHandler::handleRequest"
LAMBDAS["download-image"]="com.imageuploader.handler.DownloadImageHandler::handleRequest"

for FUNC_NAME in "${!LAMBDAS[@]}"; do
    HANDLER="${LAMBDAS[$FUNC_NAME]}"
    print_info "Creating Lambda: $FUNC_NAME → $HANDLER"

    # Delete if exists (for idempotent re-runs)
    awslocal lambda delete-function \
        --function-name $FUNC_NAME \
        --no-cli-pager 2>/dev/null || true

    awslocal lambda create-function \
        --function-name $FUNC_NAME \
        --runtime java17 \
        --handler "$HANDLER" \
        --role $ROLE_ARN \
        --zip-file fileb://$JAR_FILE \
        --environment "$LAMBDA_ENV" \
        --memory-size 512 \
        --timeout 30 \
        --no-cli-pager

    print_success "Lambda created: $FUNC_NAME"
done

# =============================================================================
# Step 6: Create REST API Gateway
# =============================================================================
print_step "Step 6: Creating REST API Gateway"

# Create the REST API
API_ID=$(awslocal apigateway create-rest-api \
    --name "ImageUploaderAPI" \
    --description "Image Uploader REST API" \
    --no-cli-pager \
    --query 'id' --output text)

print_success "API Gateway created: $API_ID"

# Get root resource ID
ROOT_ID=$(awslocal apigateway get-resources \
    --rest-api-id $API_ID \
    --no-cli-pager \
    --query 'items[?path==`/`].id' --output text)

print_info "Root resource ID: $ROOT_ID"

# --- Create /images resource ---
IMAGES_ID=$(awslocal apigateway create-resource \
    --rest-api-id $API_ID \
    --parent-id $ROOT_ID \
    --path-part "images" \
    --no-cli-pager \
    --query 'id' --output text)

print_info "Created /images resource: $IMAGES_ID"

# --- Create /images/upload resource ---
UPLOAD_ID=$(awslocal apigateway create-resource \
    --rest-api-id $API_ID \
    --parent-id $IMAGES_ID \
    --path-part "upload" \
    --no-cli-pager \
    --query 'id' --output text)

print_info "Created /images/upload resource: $UPLOAD_ID"

# --- Create /images/{imageId} resource ---
IMAGE_ID_RESOURCE=$(awslocal apigateway create-resource \
    --rest-api-id $API_ID \
    --parent-id $IMAGES_ID \
    --path-part "{imageId}" \
    --no-cli-pager \
    --query 'id' --output text)

print_info "Created /images/{imageId} resource: $IMAGE_ID_RESOURCE"

# --- Create /images/{imageId}/download resource ---
DOWNLOAD_ID=$(awslocal apigateway create-resource \
    --rest-api-id $API_ID \
    --parent-id $IMAGE_ID_RESOURCE \
    --path-part "download" \
    --no-cli-pager \
    --query 'id' --output text)

print_info "Created /images/{imageId}/download resource: $DOWNLOAD_ID"

# =============================================================================
# Step 7: Create Methods and Integrations
# =============================================================================
print_step "Step 7: Creating Methods and Lambda Integrations"

create_integration() {
    local RESOURCE_ID=$1
    local HTTP_METHOD=$2
    local LAMBDA_NAME=$3
    local LAMBDA_ARN="arn:aws:lambda:${REGION}:000000000000:function:${LAMBDA_NAME}"

    print_info "Integration: $HTTP_METHOD → $LAMBDA_NAME"

    # Create method
    awslocal apigateway put-method \
        --rest-api-id $API_ID \
        --resource-id $RESOURCE_ID \
        --http-method $HTTP_METHOD \
        --authorization-type "NONE" \
        --no-cli-pager

    # Create integration
    awslocal apigateway put-integration \
        --rest-api-id $API_ID \
        --resource-id $RESOURCE_ID \
        --http-method $HTTP_METHOD \
        --type AWS_PROXY \
        --integration-http-method POST \
        --uri "arn:aws:apigateway:${REGION}:lambda:path/2015-03-31/functions/${LAMBDA_ARN}/invocations" \
        --no-cli-pager

    print_success "  Integrated $HTTP_METHOD → $LAMBDA_NAME"
}

# POST /images/upload → upload-image
create_integration $UPLOAD_ID "POST" "upload-image"

# GET /images → list-images
create_integration $IMAGES_ID "GET" "list-images"

# GET /images/{imageId} → get-image
create_integration $IMAGE_ID_RESOURCE "GET" "get-image"

# GET /images/{imageId}/download → download-image
create_integration $DOWNLOAD_ID "GET" "download-image"

# =============================================================================
# Step 8: Deploy the API
# =============================================================================
print_step "Step 8: Deploying API to 'dev' stage"

awslocal apigateway create-deployment \
    --rest-api-id $API_ID \
    --stage-name dev \
    --no-cli-pager

print_success "API deployed to 'dev' stage"

# =============================================================================
# Step 9: Print Summary
# =============================================================================
BASE_URL="${ENDPOINT}/restapis/${API_ID}/dev/_user_request_"

echo ""
echo -e "${GREEN}╔══════════════════════════════════════════════════════════════════════════════╗${NC}"
echo -e "${GREEN}║                    🚀 IMAGE UPLOADER DEPLOYED SUCCESSFULLY! 🚀              ║${NC}"
echo -e "${GREEN}╠══════════════════════════════════════════════════════════════════════════════╣${NC}"
echo -e "${GREEN}║${NC}                                                                              ${GREEN}║${NC}"
echo -e "${GREEN}║${NC}  API Gateway ID: ${YELLOW}${API_ID}${NC}"
echo -e "${GREEN}║${NC}  Base URL:       ${YELLOW}${BASE_URL}${NC}"
echo -e "${GREEN}║${NC}                                                                              ${GREEN}║${NC}"
echo -e "${GREEN}║${NC}  ${BLUE}Endpoints:${NC}"
echo -e "${GREEN}║${NC}    POST   ${BASE_URL}/images/upload"
echo -e "${GREEN}║${NC}    GET    ${BASE_URL}/images"
echo -e "${GREEN}║${NC}    GET    ${BASE_URL}/images/{imageId}"
echo -e "${GREEN}║${NC}    GET    ${BASE_URL}/images/{imageId}/download"
echo -e "${GREEN}║${NC}                                                                              ${GREEN}║${NC}"
echo -e "${GREEN}╚══════════════════════════════════════════════════════════════════════════════╝${NC}"
echo ""
echo -e "${YELLOW}Quick Test:${NC}"
echo ""
echo "  # Upload an image:"
echo "  curl -X POST ${BASE_URL}/images/upload \\"
echo "    -H 'Content-Type: application/json' \\"
echo "    -d '{\"filename\":\"test.jpg\",\"contentType\":\"image/jpeg\",\"imageBase64\":\"'$(echo -n 'test-image-data' | base64)'\"}'"
echo ""
echo "  # List all images:"
echo "  curl ${BASE_URL}/images"
echo ""
