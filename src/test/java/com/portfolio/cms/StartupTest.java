package com.portfolio.cms;

import com.portfolio.cms.repository.PageRepository;
import com.portfolio.cms.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1", "cms.admin.password=",
        "spring.datasource.url=jdbc:h2:mem:startup;DB_CLOSE_DELAY=-1"
})
class StartupTest {
    @LocalServerPort
    int port;

    @Autowired
    PageRepository pages;

    @Autowired
    UserRepository users;

    @Test
    void emptyInstallationRendersPublicPagesWithoutCreatingAnAdministrator() throws Exception {
        assertThat(users.count()).isZero();
        assertThat(pages.count()).isEqualTo(3);
        Map<String, Long> sections = Map.of("home", 4L, "about", 5L, "portfolio", 11L);
        try (HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL).build()) {
            for (String slug : List.of("", "home", "about", "portfolio")) {
                HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/" + slug))
                        .timeout(Duration.ofSeconds(15)).build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode()).as(slug).isEqualTo(200);
                assertThat(response.uri().getPath()).isEqualTo("/" + (slug.isEmpty() ? "home" : slug));
                String document = response.body();
                assertThat(document).contains("<html", "</html>");
                String route = response.uri().getPath().substring(1);
                long count = java.util.regex.Pattern.compile("<section\\s").matcher(document).results().count();
                assertThat(count).as("one section for each block at /%s", route).isEqualTo(sections.get(route));
                assertThat(document).doesNotContain("cdn.jsdelivr.net", "picsum.photos", "placeholder.svg");
            }
        }
    }
}
