package istad.co.deliveryservice.app.deploy.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GitWebhookPayload {
    private String ref;
    private String before;
    private String after;
    private Repository repository;
    private Pusher pusher;
    private HeadCommit headCommit;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Repository {
        private Long id;
        private String name;
        private String fullName;
        private String cloneUrl;
        private String defaultBranch;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Pusher {
        private String name;
        private String email;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HeadCommit {
        private String id;
        private String message;
        private String timestamp;
        private Author author;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Author {
        private String name;
        private String email;
    }
}

