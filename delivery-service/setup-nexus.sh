#!/bin/bash

NEXUS_URL="http://localhost:8081"
NEXUS_USER="admin"
NEXUS_PASS="admin123"

echo "Waiting for Nexus to start..."
sleep 30

# Create raw repository for build artifacts
curl -X POST "$NEXUS_URL/service/rest/v1/repositories/raw/hosted" \
  -H "Content-Type: application/json" \
  -u "$NEXUS_USER:$NEXUS_PASS" \
  -d '{
    "name": "paas-artifacts",
    "online": true,
    "storage": {
      "blobStoreName": "default",
      "strictContentTypeValidation": true,
      "writePolicy": "ALLOW"
    }
  }'

# Create Docker hosted repository
curl -X POST "$NEXUS_URL/service/rest/v1/repositories/docker/hosted" \
  -H "Content-Type: application/json" \
  -u "$NEXUS_USER:$NEXUS_PASS" \
  -d '{
    "name": "docker-hosted",
    "online": true,
    "storage": {
      "blobStoreName": "default",
      "strictContentTypeValidation": true,
      "writePolicy": "ALLOW"
    },
    "docker": {
      "v1Enabled": false,
      "forceBasicAuth": true,
      "httpPort": 8082
    }
  }'

echo "Nexus repositories created successfully!"