# Portfolio CMS

A lightweight Content Management System built with Java Spring Boot and Thymeleaf, demonstrating CMS/templating skills.

## Tech Stack

- **Backend:** Java 17, Spring Boot 3.2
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

Visit http://localhost:8080

### Run with Docker

```bash
# Build and run
docker-compose up --build

# Or manually
docker build -t portfolio-cms .
docker run -p 8080:8080 portfolio-cms
```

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
- Java 17+
- Maven 3.9+ (or use included wrapper)

### Database
The application uses H2 in-memory database. Data is reset on restart.

Access H2 Console at `/h2-console`:
- JDBC URL: `jdbc:h2:mem:portfolio`
- Username: `sa`
- Password: (empty)

### Sample Data
On startup, the application creates sample pages:
- `/home` - Landing page with hero and intro
- `/about` - About page with skills
- `/portfolio` - Portfolio page with projects

## License

MIT
