# Portfolio CMS

Build a small portfolio in a browser. Work on a private copy, preview the complete page and compare individual fields with the published version before replacing it. The sample site, artwork, templates and Bootstrap assets run from the packaged JAR.

## Tech Stack

- **Backend:** Java 21, Spring Boot 4.2.1
- **Templating:** Thymeleaf with Layout Dialect
- **Styling:** Bootstrap 5
- **Database:** H2 in memory or an opt-in file for local editing
- **Build:** Maven 3.10.3 via the wrapper
- **Container:** Docker

## Features

- **Page Management:** Create, edit, and delete pages with custom slugs
- **Content Blocks:** Modular content with Hero, Text, and Image block types
- **Template System:** Multiple page templates (Default, Full Width, Landing)
- **Admin Dashboard:** Full CRUD interface for managing content
- **Block Reordering:** Drag-free reordering with up/down controls

## Try an edit

1. Open **Pages** and choose **Start draft** on an existing page. Returning editors resume the same working copy. New pages start as drafts.
2. Open **Settings** to edit the title, address, template, menu label and description. A blank menu label keeps a published page reachable by URL. The site root points to `/home` or, when that address is missing, the first listed page.
3. Open **Edit blocks** to add, edit or move a section. Image fields accept site-relative paths like `/images/workbench.svg`. External image addresses still require network access.
4. Use **Preview** to see the actual page template. The draft and the comparison require an editor sign-in. The public page stays unchanged.
5. Choose **Review**. Compare the live and draft fields by block position. Publish or discard the working copy. If another tab made a change after the review, reopen the comparison first.

There is one shared working copy per published page. Editors can still use **Manage → Live settings** or **Live blocks** for immediate updates. Those actions affect visitors right away. Use **History → Save current version** before changing a live page directly.

## Recover a published page

1. On **Pages**, open **History** beside a live page. Each time you publish a replacement draft, the editor saves the previous live settings and ordered blocks in the same transaction. The first publication has no earlier copy.
2. To save the current page manually, choose **Save current version**. Saving the same revision twice keeps one copy. The list shows twelve entries at a time, newest first. Times use the server clock.
3. Choose **Compare** beside a saved version. Check changes to the address, title, layout, menu label, description and individual block fields. A matching version has no restore button.
4. Choose **Restore as draft**. The public page keeps its current contents. If a working copy already exists, review that draft first. A stale comparison cannot overwrite a newer edit. If another page uses the old address, change the proposed address in draft settings.
5. Edit or preview the restored draft. Review and publish it to replace the current page, or discard it. Publishing the restored version saves the outgoing page too.

History is private to the editor. Live block edits and settings edits are immediate and do not automatically save a copy of each change. History starts when you save a version or publish a replacement with this build. Older edits cannot be recovered retroactively.

Saved versions use the same database as the site. They remain until the page is deleted. Deleting the page removes its saved versions and blocks. The default sample loses all changes when stopped. Use the optional store profile to keep edits across restarts, and keep a separate database backup.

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
docker compose up --build

# Or manually
docker build -t portfolio-cms .
docker run -p 127.0.0.1:8080:8080 portfolio-cms
```

For an editable Docker demo, pass an existing environment variable with `docker run -e CMS_ADMIN_PASSWORD`. The Compose configuration also forwards it when set.

### Retain local edits

The optional `store` profile uses `./data/portfolio.mv.db` in the working directory. Run only one instance against each database. Choose an empty directory for your first local project. Keep the editor password setting private. Removing that setting later does not remove the existing account.

```bash
./mvnw clean package
java -jar target/portfolio-cms-1.0.0-SNAPSHOT.jar --spring.profiles.active=store --server.address=127.0.0.1

# Or retain the data in a named Docker volume.
docker compose -f docker-compose.yml -f docker-compose.store.yml up --build
```

Stop the process or Compose stack before copying the database for backup. Keep the named volume when stopping Compose. The file profile uses Hibernate schema updates for a single local editor. Back up before changing application versions. It has no managed production migration process.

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
- The included Maven wrapper and network access on the first build

### Database
The default is an in-memory database. Use the file profile above for edits you want to keep.

The default and Docker profiles keep the H2 console disabled and cache parsed
Thymeleaf templates. For local development only, run
`./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`. This profile reloads
templates and enables the H2 console at `/h2-console`.
- JDBC URL: `jdbc:h2:mem:portfolio`
- Username: `sa`
- Password: (empty)

### Tests and query costs

Run `./mvnw test` with JDK 21 (Windows `mvnw.cmd test`). The tests use synthetic
in-memory H2 records and MockMvc. The startup test also launches the embedded
server on a random loopback port.

- Public slug requests fetch a published page and its ordered blocks in one
  query, even when the block list is empty. A separate menu query runs on the
  first read and after committed changes to the public navigation.
- With 0, 1, 100 and 1,000 synthetic blocks the H2 integration tests used
  four statements to start a draft, two for comparison and nine to publish
  unchanged metadata including the archive. The last operation loads two page
  entities and copies the blocks in SQL.
- Listing history and comparing a saved version each use three statements.
  Restoring a version with 0, 1 or 1,000 blocks uses five statements and loads
  two entities. Independent block IDs keep old edit forms from changing a copy.
- Removing a page and its history uses four statements and loads one page.
  The original entity cascade prepared 1,004 statements for 1,000 live blocks.
  An active draft still prevents removal.
- Each saved block renders one matching fragment, including on the first visit.
- Moving a block uses the page and sort order index to find one neighbor across
  gaps. A swap loads two blocks even on a 100-block page.
- Profile tests check the console settings, frame headers and admin protection.

### Sample Data
A fresh installation without any pages or editors creates three samples.
Set `CMS_SAMPLES_ENABLED=false` to start empty.
- `/home` - Landing page with hero and intro
- `/about` - About page with skills
- `/portfolio` - Portfolio page with projects

## License

MIT
