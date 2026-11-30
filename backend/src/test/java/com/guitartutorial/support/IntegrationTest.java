package com.guitartutorial.support;

import com.guitartutorial.service.ProcessRunner;
import com.guitartutorial.service.TutorialCatalogService;
import jakarta.servlet.http.Cookie;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full application (H2 + Flyway, real security, synchronous job executor) driven through
 * MockMvc. The Python scripts are replaced by a mocked {@link ProcessRunner} that writes
 * the files the scripts would have written.
 * <p>
 * All tests share one context, database and tutorials directory, so every test uses
 * fresh, random user names and tutorial ids.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final Path TUTORIALS_DIR;
    protected static final Path SCRIPTS_DIR;
    private static final AtomicInteger COUNTER = new AtomicInteger();

    static {
        try {
            TUTORIALS_DIR = Files.createTempDirectory("tutorials-it-");
            SCRIPTS_DIR = Files.createTempDirectory("scripts-it-");
            Files.writeString(SCRIPTS_DIR.resolve("generate_subtitles.py"), "# stub");
            Files.writeString(SCRIPTS_DIR.resolve("extract_metadata.py"), "# stub");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("tutorials.directory", TUTORIALS_DIR::toString);
        registry.add("scripts.directory", SCRIPTS_DIR::toString);
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    protected TutorialCatalogService catalog;

    @MockitoBean
    protected ProcessRunner processRunner;

    /** What the fake metadata script returns. */
    protected String llmJson = """
            {"title": "Test Song", "tuning": "Standard", "musicalKey": "E minor",
             "difficulty": "Intermediate", "techniques": "bends, slides", "genre": "Blues"}""";
    protected boolean scriptsFail = false;

    @BeforeEach
    void fakeScripts() throws Exception {
        when(processRunner.run(anyList(), any(), anyString())).thenAnswer(inv -> {
            if (scriptsFail) {
                throw new ProcessRunner.ProcessFailedException("script failed");
            }
            List<String> cmd = inv.getArgument(0);
            Path output = Path.of(cmd.get(3));
            if (cmd.get(1).endsWith("generate_subtitles.py")) {
                Files.writeString(output, "1\n00:00:01,000 --> 00:00:02,500\nHello\n");
            } else {
                Files.writeString(output, llmJson);
            }
            return "";
        });
    }

    // ---- users ---------------------------------------------------------------------------

    public record TestUser(long id, String username, String token) {
        public <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B request) {
            return request.header("Authorization", "Bearer " + token);
        }
    }

    protected static String unique(String prefix) {
        return prefix + "-" + COUNTER.incrementAndGet() + "-" + UUID.randomUUID().toString().substring(0, 6);
    }

    protected TestUser registerUser() throws Exception {
        String username = unique("user");
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "username", username,
                                "email", username + "@example.com",
                                "password", "correct-horse"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = body(result);
        return new TestUser(body.get("userId").asLong(), username, body.get("token").asText());
    }

    protected static Cookie authCookie(TestUser user) {
        return new Cookie("auth_token", user.token());
    }

    // ---- tutorials on disk ---------------------------------------------------------------

    /** Creates a tutorial directory with a video (and optionally a PDF) and syncs the catalogue. */
    protected String tutorialOnDisk(boolean withPdf) throws IOException {
        String id = unique("tut");
        Path dir = Files.createDirectories(TUTORIALS_DIR.resolve(id));
        Files.write(dir.resolve("lesson.mp4"), videoBytes());
        if (withPdf) {
            Files.write(dir.resolve("tab.pdf"), pdfBytes("Am C G riff"));
        }
        catalog.refresh(id);
        return id;
    }

    protected static byte[] videoBytes() {
        byte[] bytes = new byte[4096];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i % 251);
        }
        return bytes;
    }

    protected static byte[] pdfBytes(String text) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(72, 700);
                content.showText(text);
                content.endText();
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    protected JsonNode body(MvcResult result) throws IOException {
        return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    protected String toJson(Object value) {
        return json.writeValueAsString(value);
    }
}
