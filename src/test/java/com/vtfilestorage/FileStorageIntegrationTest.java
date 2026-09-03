package com.vtfilestorage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vtfilestorage.storage.ObjectStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FileStorageIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ObjectStorageService objectStorageService;

    private final Map<String, byte[]> objectStorage = new ConcurrentHashMap<>();

    @BeforeEach
    void setUpObjectStorageMock() {
        objectStorage.clear();

        doAnswer(invocation -> {
            String objectKey = invocation.getArgument(1);
            java.io.InputStream content = invocation.getArgument(2);
            objectStorage.put(objectKey, content.readAllBytes());
            return null;
        }).when(objectStorageService).put(anyString(), anyString(), any(), anyLong(), anyString());

        when(objectStorageService.get(eq("file-storage-test"), anyString())).thenAnswer(invocation -> {
            String objectKey = invocation.getArgument(1);
            byte[] bytes = objectStorage.get(objectKey);
            return new ByteArrayInputStream(bytes);
        });
    }

    @Test
    void rejectsFileRequestsWithoutJwt() throws Exception {
        mockMvc.perform(get("/api/v1/files"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required."));
    }

    @Test
    void registersLogsInUploadsListsAndDownloadsFile() throws Exception {
        String email = "student-%s@example.com".formatted(UUID.randomUUID());
        String password = "password123";
        byte[] content = "integration-test-file".getBytes(StandardCharsets.UTF_8);

        String registerResponse = register(email, password);
        String userId = value(registerResponse, "userId");

        String loginResponse = login(email, password);
        String accessToken = value(loginResponse, "accessToken");
        assertThat(value(loginResponse, "userId")).isEqualTo(userId);

        String uploadResponse = upload(accessToken, content)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalFilename").value("notes.txt"))
                .andExpect(jsonPath("$.sha256").value(sha256(content)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String fileId = value(uploadResponse, "id");

        mockMvc.perform(get("/api/v1/files")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(fileId));

        byte[] downloaded = mockMvc.perform(get("/api/v1/files/{fileId}/download", fileId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertThat(downloaded).isEqualTo(content);
    }

    @Test
    void preventsUserFromDownloadingAnotherUsersFile() throws Exception {
        String ownerToken = tokenForNewUser("owner");
        String otherUserToken = tokenForNewUser("other");

        String uploadResponse = upload(ownerToken, "private-file".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String fileId = value(uploadResponse, "id");

        mockMvc.perform(get("/api/v1/files/{fileId}/download", fileId)
                        .header("Authorization", "Bearer " + otherUserToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("File not found."));
    }

    @Test
    void createsShareLinkAndDownloadsFileWithoutJwt() throws Exception {
        String ownerToken = tokenForNewUser("share-owner");
        byte[] content = "shared-file".getBytes(StandardCharsets.UTF_8);
        String uploadResponse = upload(ownerToken, content)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String fileId = value(uploadResponse, "id");

        String shareResponse = mockMvc.perform(post("/api/v1/files/{fileId}/shares", fileId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"expiresInHours":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileId").value(fileId))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        byte[] downloaded = mockMvc.perform(get("/api/v1/shares/{token}/download", value(shareResponse, "token")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertThat(downloaded).isEqualTo(content);
    }

    @Test
    void indexesUploadedTextFileAndSearchesOnlyCurrentUsersFiles() throws Exception {
        String ownerToken = tokenForNewUser("ai-owner");
        String otherUserToken = tokenForNewUser("ai-other");

        byte[] ownerContent = """
                Spring Boot stores metadata in PostgreSQL and streams private file bytes into AWS S3.
                Redis rate limits protect upload and download endpoints from excessive traffic.
                """.getBytes(StandardCharsets.UTF_8);
        byte[] otherContent = """
                Travel planning notes about hotels, flights, and shopping.
                """.getBytes(StandardCharsets.UTF_8);

        String ownerUpload = upload(ownerToken, ownerContent)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String ownerFileId = value(ownerUpload, "id");

        String otherUpload = upload(otherUserToken, otherContent)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String otherFileId = value(otherUpload, "id");

        waitForAiIndex(ownerToken, ownerFileId);
        waitForAiIndex(otherUserToken, otherFileId);

        mockMvc.perform(get("/api/v1/files/{fileId}/insights", ownerFileId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INDEXED"))
                .andExpect(jsonPath("$.summary").isNotEmpty())
                .andExpect(jsonPath("$.tags").isArray());

        mockMvc.perform(get("/api/v1/files/search")
                        .param("q", "postgres redis private storage")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fileId").value(ownerFileId))
                .andExpect(jsonPath("$[0].score").isNumber());

        mockMvc.perform(get("/api/v1/files/search")
                        .param("q", "hotels flights shopping")
                        .header("Authorization", "Bearer " + otherUserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fileId").value(otherFileId));

        mockMvc.perform(get("/api/v1/files/{fileId}/insights", ownerFileId)
                        .header("Authorization", "Bearer " + otherUserToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void preventsUserFromCreatingShareLinkForAnotherUsersFile() throws Exception {
        String ownerToken = tokenForNewUser("share-owner");
        String otherUserToken = tokenForNewUser("share-other");
        String uploadResponse = upload(ownerToken, "private-file".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(post("/api/v1/files/{fileId}/shares", value(uploadResponse, "id"))
                        .header("Authorization", "Bearer " + otherUserToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"expiresInHours":1}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("File not found."));
    }

    private String tokenForNewUser(String prefix) throws Exception {
        String email = "%s-%s@example.com".formatted(prefix, UUID.randomUUID());
        return value(register(email, "password123"), "accessToken");
    }

    private String register(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private String login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private org.springframework.test.web.servlet.ResultActions upload(String accessToken, byte[] content) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", content);
        return mockMvc.perform(multipart("/api/v1/files")
                .file(file)
                .header("Authorization", "Bearer " + accessToken));
    }

    private void waitForAiIndex(String accessToken, String fileId) throws Exception {
        for (int attempt = 0; attempt < 20; attempt++) {
            String response = mockMvc.perform(get("/api/v1/files/{fileId}/insights", fileId)
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            if ("INDEXED".equals(value(response, "status"))) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("AI index did not complete for file " + fileId);
    }

    private String value(String json, String fieldName) {
        try {
            return objectMapper.readTree(json).path(fieldName).asText();
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read JSON field: " + fieldName, e);
        }
    }

    private String sha256(byte[] content) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
        return HexFormat.of().formatHex(digest);
    }
}
