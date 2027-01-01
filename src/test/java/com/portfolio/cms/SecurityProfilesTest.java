package com.portfolio.cms;

import com.portfolio.cms.config.DevSecurityConfig;
import com.portfolio.cms.config.SecurityConfig;
import jakarta.servlet.Filter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityProfilesTest {

    @Configuration
    @EnableWebMvc
    static class WebConfig {}

    @ParameterizedTest
    @ValueSource(strings = {"default", "docker", "dev", "store"})
    void onlyDevEnablesTheConsoleAndItsFramePolicy(String profile) throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            var environment = context.getEnvironment();
            environment.setActiveProfiles(profile);
            new ConfigDataApplicationContextInitializer().initialize(context);
            context.register(WebConfig.class, SecurityConfig.class, DevSecurityConfig.class);
            context.refresh();

            boolean dev = profile.equals("dev");
            assertThat(environment.getProperty("spring.h2.console.enabled", Boolean.class)).isEqualTo(dev);
            assertThat(environment.getProperty("spring.thymeleaf.cache", Boolean.class)).isEqualTo(!dev);
            assertThat(context.containsBean("h2ConsoleSecurityFilterChain")).isEqualTo(dev);

            var mvc = MockMvcBuilders.webAppContextSetup(context)
                    .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                    .build();
            mvc.perform(get("/h2-console/"))
                    .andExpect(header().string("X-Frame-Options", dev ? "SAMEORIGIN" : "DENY"));
            mvc.perform(get("/admin/pages"))
                    .andExpect(redirectedUrl("/login"))
                    .andExpect(header().string("X-Frame-Options", "DENY"));
            mvc.perform(get("/admin/pages/1/preview")).andExpect(redirectedUrl("/login"));
            mvc.perform(get("/admin/pages/1/review")).andExpect(redirectedUrl("/login"));
            mvc.perform(post("/admin/pages/1/publish")).andExpect(status().isForbidden());
            mvc.perform(post("/admin/pages")).andExpect(status().isForbidden());
        }
    }
}
