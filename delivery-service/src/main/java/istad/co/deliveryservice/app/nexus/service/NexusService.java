package istad.co.deliveryservice.app.nexus.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.io.entity.FileEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
@Slf4j
public class NexusService {

    @Value("${nexus.url}")
    private String nexusUrl;

    @Value("${nexus.username}")
    private String username;

    @Value("${nexus.password}")
    private String password;

    @Value("${nexus.repository.raw}")
    private String rawRepository;

    private CloseableHttpClient createHttpClient() {
        BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();
        credentialsProvider.setCredentials(
                new AuthScope(null, -1),
                new UsernamePasswordCredentials(username, password.toCharArray())
        );

        return HttpClients.custom()
                .setDefaultCredentialsProvider(credentialsProvider)
                .build();
    }

    /**
     * Upload build artifact to Nexus
     */
    public String uploadArtifact(File file, String projectId, String deploymentId) throws IOException, ParseException {
        String artifactPath = String.format("project-%s/deployment-%s/%s",
                projectId, deploymentId, file.getName());

        String uploadUrl = String.format("%s/repository/%s/%s",
                nexusUrl, rawRepository, artifactPath);

        log.info("Uploading artifact to Nexus: {}", uploadUrl);

        try (CloseableHttpClient httpClient = createHttpClient()) {
            HttpPut putRequest = new HttpPut(uploadUrl);
            putRequest.setEntity(new FileEntity(file, ContentType.APPLICATION_OCTET_STREAM));

            try (CloseableHttpResponse response = httpClient.execute(putRequest)) {
                int statusCode = response.getCode();

                if (statusCode >= 200 && statusCode < 300) {
                    log.info("Artifact uploaded successfully: {}", artifactPath);
                    return uploadUrl;
                } else {
                    String responseBody = EntityUtils.toString(response.getEntity());
                    throw new IOException("Failed to upload artifact. Status: " + statusCode + ", Response: " + responseBody);
                }
            }
        }
    }

    /**
     * Upload build logs to Nexus
     */
    public String uploadBuildLogs(String logs, String projectId, String deploymentId) throws IOException {
        File tempFile = File.createTempFile("build-logs-", ".txt");
        try {
            Files.writeString(tempFile.toPath(), logs);
            String url = uploadArtifact(tempFile, projectId, deploymentId);
            return url;
        } catch (ParseException e) {
            throw new RuntimeException(e);
        } finally {
            tempFile.delete();
        }
    }

    /**
     * Download artifact from Nexus
     */
    public File downloadArtifact(String artifactPath, String localFileName) throws IOException {
        String downloadUrl = String.format("%s/repository/%s/%s",
                nexusUrl, rawRepository, artifactPath);

        log.info("Downloading artifact from Nexus: {}", downloadUrl);

        try (CloseableHttpClient httpClient = createHttpClient()) {
            HttpGet getRequest = new HttpGet(downloadUrl);

            try (CloseableHttpResponse response = httpClient.execute(getRequest)) {
                int statusCode = response.getCode();

                if (statusCode == 200) {
                    File outputFile = new File(localFileName);
                    try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                        response.getEntity().writeTo(fos);
                    }
                    log.info("Artifact downloaded successfully: {}", localFileName);
                    return outputFile;
                } else {
                    throw new IOException("Failed to download artifact. Status: " + statusCode);
                }
            }
        }
    }

    /**
     * Get artifact URL for external access
     */
    public String getArtifactUrl(String projectId, String deploymentId, String fileName) {
        return String.format("%s/repository/%s/project-%s/deployment-%s/%s",
                nexusUrl, rawRepository, projectId, deploymentId, fileName);
    }

    public String uploadArtifactWithPath(File file, String customPath, String fileName)
            throws IOException, ParseException {
        String uploadUrl = String.format("%s/repository/%s/%s/%s",
                nexusUrl, rawRepository, customPath, fileName);

        log.info("Uploading artifact to Nexus: {}", uploadUrl);

        try (CloseableHttpClient httpClient = createHttpClient()) {
            HttpPut putRequest = new HttpPut(uploadUrl);
            putRequest.setEntity(new FileEntity(file, ContentType.APPLICATION_OCTET_STREAM));

            try (CloseableHttpResponse response = httpClient.execute(putRequest)) {
                int statusCode = response.getCode();

                if (statusCode >= 200 && statusCode < 300) {
                    log.info("Artifact uploaded successfully: {}", uploadUrl);
                    return uploadUrl;
                } else {
                    String responseBody = EntityUtils.toString(response.getEntity());
                    throw new IOException("Failed to upload artifact. Status: " +
                            statusCode + ", Response: " + responseBody);
                }
            }
        }
    }

    /**
     * Delete artifact from Nexus
     */
    public void deleteArtifact(String artifactPath) throws IOException {
        String deleteUrl = String.format("%s/repository/%s/%s",
                nexusUrl, rawRepository, artifactPath);

        log.info("Deleting artifact from Nexus: {}", deleteUrl);

        try (CloseableHttpClient httpClient = createHttpClient()) {
            org.apache.hc.client5.http.classic.methods.HttpDelete deleteRequest =
                    new org.apache.hc.client5.http.classic.methods.HttpDelete(deleteUrl);

            try (CloseableHttpResponse response = httpClient.execute(deleteRequest)) {
                int statusCode = response.getCode();

                if (statusCode >= 200 && statusCode < 300) {
                    log.info("Artifact deleted successfully: {}", artifactPath);
                } else {
                    throw new IOException("Failed to delete artifact. Status: " + statusCode);
                }
            }
        }
    }
}
