package com.portfolio.cms.init;

import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageTemplate;
import com.portfolio.cms.domain.User;
import com.portfolio.cms.repository.PageRepository;
import com.portfolio.cms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements SmartInitializingSingleton {

    private final PageRepository pageRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    @Value("${cms.admin.password:}")
    private String initialPassword;

    @Value("${cms.samples.enabled:true}")
    private boolean seedSamples;

    // Finish seeding before the embedded server starts accepting requests.
    @Override
    public void afterSingletonsInstantiated() {
        // An existing editor may have deliberately removed all sample pages.
        boolean fresh = seedSamples && pageRepository.count() == 0 && userRepository.count() == 0;
        if (!initialPassword.isBlank()) {
            createDefaultUser();
        }

        if (fresh) {
            log.info("Initializing sample data...");
            createHomePage();
            createAboutPage();
            createPortfolioPage();
            log.info("Sample data created successfully");
        }
    }

    private void createDefaultUser() {
        if (userRepository.findByUsername("admin").isEmpty()) {
            User admin = User.builder()
                    .username("admin")
                    .password(passwordEncoder.encode(initialPassword))
                    .role("ADMIN")
                    .build();
            userRepository.save(admin);
        }
    }

    private void createHomePage() {
        Page home = Page.builder()
                .slug("home")
                .navigationLabel("Home")
                .title("Home")
                .template(PageTemplate.LANDING)
                .metaDescription("Welcome to my professional portfolio - Full-Stack Developer")
                .published(true)
                .build();

        // Hero block with background image
        ContentBlock hero = ContentBlock.builder()
                .page(home)
                .blockType(BlockType.HERO)
                .content(toJson(Map.of(
                        "title", "Hi, I'm Victor Ivanov",
                        "subtitle", "Full-Stack Developer crafting elegant solutions with Java, Spring Boot & modern web technologies",
                        "backgroundImage", "/images/grid.svg",
                        "ctaText", "View My Projects",
                        "ctaLink", "/portfolio"
                )))
                .sortOrder(1)
                .build();

        // Featured image
        ContentBlock featuredImage = ContentBlock.builder()
                .page(home)
                .blockType(BlockType.IMAGE)
                .content(toJson(Map.of(
                        "imageUrl", "/images/workbench.svg",
                        "altText", "Modern workspace with code on screen",
                        "caption", "From the data model to the page layout"
                )))
                .sortOrder(2)
                .build();

        // About intro text
        ContentBlock intro = ContentBlock.builder()
                .page(home)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="row align-items-center py-4">
                                <div class="col-lg-8 mx-auto text-center">
                                    <h2 class="display-6 mb-4">Building Digital Experiences</h2>
                                    <p class="lead text-muted">I'm a full-stack developer with 5+ years of experience building enterprise applications.
                                    I specialize in Java/Spring Boot backends and modern frontend technologies.</p>
                                    <p class="text-muted">Currently focused on content management systems, microservices architecture, and developer tooling.
                                    I believe in writing clean, maintainable code that solves real problems.</p>
                                    <a href="/about" class="btn btn-outline-primary btn-lg mt-3">Learn More About Me</a>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(3)
                .build();

        // Services/skills section
        ContentBlock services = ContentBlock.builder()
                .page(home)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-5 bg-light rounded-4 my-4">
                                <div class="container">
                                    <h2 class="text-center mb-5">What I Do</h2>
                                    <div class="row g-4">
                                        <div class="col-md-4">
                                            <div class="text-center p-4">
                                                <div class="display-4 text-primary mb-3">&#9881;</div>
                                                <h4>Backend Development</h4>
                                                <p class="text-muted">Java, Spring Boot, REST APIs, Microservices, SQL & NoSQL databases</p>
                                            </div>
                                        </div>
                                        <div class="col-md-4">
                                            <div class="text-center p-4">
                                                <div class="display-4 text-primary mb-3">&#9993;</div>
                                                <h4>Frontend Development</h4>
                                                <p class="text-muted">HTML5, CSS3, JavaScript, Thymeleaf, Bootstrap, Responsive Design</p>
                                            </div>
                                        </div>
                                        <div class="col-md-4">
                                            <div class="text-center p-4">
                                                <div class="display-4 text-primary mb-3">&#9729;</div>
                                                <h4>DevOps & Cloud</h4>
                                                <p class="text-muted">Docker, CI/CD, AWS, Azure, Kubernetes, Infrastructure as Code</p>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(4)
                .build();

        home.addBlock(hero);
        home.addBlock(featuredImage);
        home.addBlock(intro);
        home.addBlock(services);
        pageRepository.save(home);
    }

    private void createAboutPage() {
        Page about = Page.builder()
                .slug("about")
                .navigationLabel("About")
                .title("About Me")
                .template(PageTemplate.DEFAULT)
                .metaDescription("Learn more about my background, skills, and experience as a developer")
                .published(true)
                .build();

        // Hero section
        ContentBlock hero = ContentBlock.builder()
                .page(about)
                .blockType(BlockType.HERO)
                .content(toJson(Map.of(
                        "title", "About Me",
                        "subtitle", "The story behind the code",
                        "backgroundImage", "/images/grid.svg"
                )))
                .sortOrder(1)
                .build();

        // Profile image
        ContentBlock profileImage = ContentBlock.builder()
                .page(about)
                .blockType(BlockType.IMAGE)
                .content(toJson(Map.of(
                        "imageUrl", "/images/workbench.svg",
                        "altText", "Developer workspace",
                        "caption", "A workspace for building and testing interfaces"
                )))
                .sortOrder(2)
                .build();

        // Bio text
        ContentBlock bio = ContentBlock.builder()
                .page(about)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-4">
                                <h2 class="mb-4">My Journey</h2>
                                <p class="lead">I started coding in high school, fascinated by the ability to create something from nothing but logic and creativity.</p>
                                <p>After earning my Computer Science degree, I dove into enterprise software development. Over the years, I've worked on
                                everything from small business websites to large-scale distributed systems handling millions of transactions.</p>
                                <p>What drives me is the challenge of solving complex problems elegantly. I believe that great software is not just about
                                functionality - it's about maintainability, scalability, and the developer experience.</p>
                                <p>When I'm not coding, you'll find me hiking, reading sci-fi novels, or experimenting with new technologies.</p>
                            </div>
                            """
                )))
                .sortOrder(3)
                .build();

        // Skills section
        ContentBlock skills = ContentBlock.builder()
                .page(about)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-4">
                                <h2 class="mb-4">Technical Skills</h2>
                                <div class="row">
                                    <div class="col-md-6">
                                        <h5 class="text-primary">Backend</h5>
                                        <ul class="list-unstyled">
                                            <li class="mb-2"><span class="badge bg-dark me-2">Java 17+</span> Spring Boot, Spring Security, JPA</li>
                                            <li class="mb-2"><span class="badge bg-dark me-2">Node.js</span> Express, NestJS</li>
                                            <li class="mb-2"><span class="badge bg-dark me-2">Databases</span> PostgreSQL, MySQL, MongoDB, Redis</li>
                                            <li class="mb-2"><span class="badge bg-dark me-2">APIs</span> REST, GraphQL, gRPC</li>
                                        </ul>
                                    </div>
                                    <div class="col-md-6">
                                        <h5 class="text-primary">Frontend & Tools</h5>
                                        <ul class="list-unstyled">
                                            <li class="mb-2"><span class="badge bg-dark me-2">Web</span> HTML5, CSS3, JavaScript, TypeScript</li>
                                            <li class="mb-2"><span class="badge bg-dark me-2">Frameworks</span> Thymeleaf, React, Vue.js</li>
                                            <li class="mb-2"><span class="badge bg-dark me-2">DevOps</span> Docker, Kubernetes, Jenkins, GitHub Actions</li>
                                            <li class="mb-2"><span class="badge bg-dark me-2">Cloud</span> AWS, Azure, GCP</li>
                                        </ul>
                                    </div>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(4)
                .build();

        // Experience timeline
        ContentBlock experience = ContentBlock.builder()
                .page(about)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-4 bg-light rounded-4 p-4 my-4">
                                <h2 class="mb-4">Experience</h2>
                                <div class="border-start border-primary border-3 ps-4 mb-4">
                                    <h5 class="mb-1">Senior Software Engineer</h5>
                                    <p class="text-muted mb-2">TechCorp Inc. | 2021 - Present</p>
                                    <p>Leading backend development for enterprise CMS platform. Architecting microservices, mentoring junior developers, and driving best practices.</p>
                                </div>
                                <div class="border-start border-secondary border-3 ps-4 mb-4">
                                    <h5 class="mb-1">Full-Stack Developer</h5>
                                    <p class="text-muted mb-2">StartupXYZ | 2019 - 2021</p>
                                    <p>Built and maintained multiple web applications from scratch. Implemented CI/CD pipelines and improved deployment frequency by 300%.</p>
                                </div>
                                <div class="border-start border-secondary border-3 ps-4">
                                    <h5 class="mb-1">Junior Developer</h5>
                                    <p class="text-muted mb-2">WebAgency | 2017 - 2019</p>
                                    <p>Developed custom WordPress and Java-based solutions for clients across various industries.</p>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(5)
                .build();

        about.addBlock(hero);
        about.addBlock(profileImage);
        about.addBlock(bio);
        about.addBlock(skills);
        about.addBlock(experience);
        pageRepository.save(about);
    }

    private void createPortfolioPage() {
        Page portfolio = Page.builder()
                .slug("portfolio")
                .navigationLabel("Portfolio")
                .title("Portfolio")
                .template(PageTemplate.FULL_WIDTH)
                .metaDescription("Explore my portfolio of web development projects")
                .published(true)
                .build();

        // Hero block
        ContentBlock hero = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.HERO)
                .content(toJson(Map.of(
                        "title", "My Work",
                        "subtitle", "A selection of projects I've built and contributed to",
                        "backgroundImage", "/images/grid.svg"
                )))
                .sortOrder(1)
                .build();

        // Project 1 intro
        ContentBlock project1Intro = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-4">
                                <h2 class="text-primary">E-Commerce Platform</h2>
                                <p class="lead">A full-stack online marketplace built with Java Spring Boot and React</p>
                            </div>
                            """
                )))
                .sortOrder(2)
                .build();

        // Project 1 image
        ContentBlock project1 = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.IMAGE)
                .content(toJson(Map.of(
                        "imageUrl", "/images/store.svg",
                        "altText", "The checkout moves from a cart through payment to an order",
                        "caption", "Full-featured shopping cart, payment integration, and admin dashboard"
                )))
                .sortOrder(3)
                .build();

        // Project 1 details
        ContentBlock project1Details = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="row mb-5 pb-4 border-bottom">
                                <div class="col-md-8">
                                    <h4>Key Features</h4>
                                    <ul>
                                        <li>Product catalog with advanced filtering and search</li>
                                        <li>Secure payment processing with Stripe integration</li>
                                        <li>Real-time inventory management</li>
                                        <li>Admin dashboard with analytics</li>
                                    </ul>
                                </div>
                                <div class="col-md-4">
                                    <h4>Tech Stack</h4>
                                    <span class="badge bg-primary me-1">Java 17</span>
                                    <span class="badge bg-primary me-1">Spring Boot</span>
                                    <span class="badge bg-info me-1">React</span>
                                    <span class="badge bg-info me-1">PostgreSQL</span>
                                    <span class="badge bg-secondary me-1">Docker</span>
                                    <span class="badge bg-secondary me-1">AWS</span>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(4)
                .build();

        // Project 2 intro
        ContentBlock project2Intro = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-4">
                                <h2 class="text-primary">Content Management System</h2>
                                <p class="lead">A flexible CMS built with Spring Boot and Thymeleaf (like this one!)</p>
                            </div>
                            """
                )))
                .sortOrder(5)
                .build();

        // Project 2 image
        ContentBlock project2 = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.IMAGE)
                .content(toJson(Map.of(
                        "imageUrl", "/images/publishing.svg",
                        "altText", "A draft goes through review before publication",
                        "caption", "Check the draft against the current page before publishing"
                )))
                .sortOrder(6)
                .build();

        // Project 2 details
        ContentBlock project2Details = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="row mb-5 pb-4 border-bottom">
                                <div class="col-md-8">
                                    <h4>Key Features</h4>
                                    <ul>
                                        <li>Modular content blocks (Hero, Text, Image)</li>
                                        <li>Multiple page templates</li>
                                        <li>Drag-free block reordering</li>
                                        <li>SEO-friendly URLs and meta descriptions</li>
                                    </ul>
                                </div>
                                <div class="col-md-4">
                                    <h4>Tech Stack</h4>
                                    <span class="badge bg-primary me-1">Java 17</span>
                                    <span class="badge bg-primary me-1">Spring Boot</span>
                                    <span class="badge bg-success me-1">Thymeleaf</span>
                                    <span class="badge bg-info me-1">Bootstrap 5</span>
                                    <span class="badge bg-warning text-dark me-1">H2</span>
                                    <span class="badge bg-secondary me-1">Docker</span>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(7)
                .build();

        // Project 3 intro
        ContentBlock project3Intro = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="py-4">
                                <h2 class="text-primary">Task Management API</h2>
                                <p class="lead">RESTful microservice for team task tracking and collaboration</p>
                            </div>
                            """
                )))
                .sortOrder(8)
                .build();

        // Project 3 image
        ContentBlock project3 = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.IMAGE)
                .content(toJson(Map.of(
                        "imageUrl", "/images/tasks.svg",
                        "altText", "A task request is validated before the service responds",
                        "caption", "The task service checks each request before returning a result"
                )))
                .sortOrder(9)
                .build();

        // Project 3 details
        ContentBlock project3Details = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="row mb-5">
                                <div class="col-md-8">
                                    <h4>Key Features</h4>
                                    <ul>
                                        <li>RESTful API with comprehensive documentation</li>
                                        <li>JWT-based authentication and authorization</li>
                                        <li>Real-time notifications via WebSocket</li>
                                        <li>Integration tests with 95%+ coverage</li>
                                    </ul>
                                </div>
                                <div class="col-md-4">
                                    <h4>Tech Stack</h4>
                                    <span class="badge bg-primary me-1">Java 17</span>
                                    <span class="badge bg-primary me-1">Spring Boot</span>
                                    <span class="badge bg-info me-1">MongoDB</span>
                                    <span class="badge bg-success me-1">Redis</span>
                                    <span class="badge bg-secondary me-1">Kubernetes</span>
                                </div>
                            </div>
                            """
                )))
                .sortOrder(10)
                .build();

        // CTA
        ContentBlock cta = ContentBlock.builder()
                .page(portfolio)
                .blockType(BlockType.TEXT)
                .content(toJson(Map.of(
                        "htmlContent", """
                            <div class="text-center py-5 bg-dark text-white rounded-4 my-4">
                                <h2 class="mb-3">Interested in working together?</h2>
                                <p class="lead mb-4">I'm always open to discussing new projects and opportunities.</p>
                                <a href="mailto:alex@example.com" class="btn btn-light btn-lg">Get In Touch</a>
                            </div>
                            """
                )))
                .sortOrder(11)
                .build();

        portfolio.addBlock(hero);
        portfolio.addBlock(project1Intro);
        portfolio.addBlock(project1);
        portfolio.addBlock(project1Details);
        portfolio.addBlock(project2Intro);
        portfolio.addBlock(project2);
        portfolio.addBlock(project2Details);
        portfolio.addBlock(project3Intro);
        portfolio.addBlock(project3);
        portfolio.addBlock(project3Details);
        portfolio.addBlock(cta);
        pageRepository.save(portfolio);
    }

    private String toJson(Map<String, String> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JacksonException e) {
            return "{}";
        }
    }
}
