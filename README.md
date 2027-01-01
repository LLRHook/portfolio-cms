# Portfolio CMS

A lightweight Content Management System built with Java Spring Boot and Thymeleaf, demonstrating CMS/templating skills.

## Tech Stack

- **Backend:** Java 21, Spring Boot 4.2.1
- **Templating:** Thymeleaf with Layout Dialect
- **Styling:** Bootstrap 5
- **Database:** H2 (in-memory)
- **Build:** Maven
- **Container:** Docker

## Features

- **Page Management:** Create, edit, and delete pages with custom slugs
- **Content Blocks:** Modular content with Hero, Text, and Image block types
- **Template System:** Multiple page templates (Default, Full Width, Landing)
- **Admin Dashboard:** Full CRUD interface for managing content
- **Block Reordering:** Drag-free reordering with up/down controls

## Quick Start

### Run Locally

```bash
# Clone and navigate to project
cd portfolio-cms

# Run with Maven
./mvnw spring-boot:run

# Or on Windows
mvnw.cmd spring-boot:run
```

Visit http://localhost:8080. The three sample pages are ready before the server accepts traffic.
The default in-memory H2 database loses edits when the process stops.

The public demo works without an account. To use the editor, supply a new random
password via the `CMS_ADMIN_PASSWORD` environment variable before starting
the app, then sign in at `/admin` as `admin`. Use a secret manager or a
private environment. Do not commit the value or put it on the command line.
No administrator is created when the variable is missing or blank. An existing
administrator keeps their password. The setting only initializes a missing account.

### Run with Docker

```bash
# Build and run
docker-compose up --build

# Or manually
docker build -t portfolio-cms .
docker run -p 127.0.0.1:8080:8080 portfolio-cms
```

For an editable Docker demo, pass an existing environment variable with `docker run -e CMS_ADMIN_PASSWORD`. The Compose configuration also forwards it when set.

## URLs

| URL | Description |
|-----|-------------|
| http://localhost:8080 | Home page (redirects to /home) |
| http://localhost:8080/admin | Admin dashboard |
| http://localhost:8080/admin/pages | Page management |
| http://localhost:8080/h2-console | Database console (dev only) |

## Project Structure

```
src/main/
├── java/com/portfolio/cms/
│   ├── controller/      # MVC controllers
│   ├── domain/          # JPA entities
│   ├── repository/      # Spring Data repositories
│   ├── service/         # Business logic
│   ├── exception/       # Custom exceptions
│   └── init/            # Data initializer
└── resources/
    ├── templates/       # Thymeleaf templates
    │   ├── layouts/     # Base layouts
    │   ├── fragments/   # Reusable components
    │   ├── pages/       # Public page templates
    │   └── admin/       # Admin panel templates
    └── static/css/      # Custom styles
```

## Content Block Types

### Hero Block
- Title and subtitle
- Background image URL
- Call-to-action button with link

### Text Block
- Rich HTML content
- Supports headings, paragraphs, lists

### Image Block
- Image URL
- Alt text
- Optional caption

## Development

### Prerequisites
- Java 21+
- Maven 3.9+ (or use included wrapper)

### Database
The application uses H2 in-memory database. Data is reset on restart.

The default and Docker profiles keep the H2 console disabled and cache parsed
Thymeleaf templates. For local development only, run
`./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`. This profile reloads
templates and enables the H2 console at `/h2-console`.
- JDBC URL: `jdbc:h2:mem:portfolio`
- Username: `sa`
- Password: (empty)

### Tests and query costs

Run `./mvnw test` with JDK 21 (Windows `mvnw.cmd test`). The tests use synthetic
in-memory H2 records and MockMvc. No listening server is required.

- Public slug requests fetch a published page and its ordered blocks in one
  query, even when the block list is empty. The view needs no live JPA session.
- Moving a block uses the page and sort order index to find one neighbor across
  gaps. A swap loads two blocks even on a 100-block page.
- Profile tests check the console settings, frame headers and admin protection.

### Sample Data
On startup, the application creates sample pages:
- `/home` - Landing page with hero and intro
- `/about` - About page with skills
- `/portfolio` - Portfolio page with projects

## License

MIT
